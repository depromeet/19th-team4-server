package com.moun.app.api.common.security

import com.moun.app.api.auth.service.AccessTokenIssuer
import com.moun.apitest.security.AuthMemberTestController
import com.moun.app.domain.ReferenceTables
import com.moun.app.domain.auth.entity.SocialAccount
import com.moun.app.domain.auth.repository.SocialAccountRepository
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.support.testsupport.db.DatabaseCleaner
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.context.annotation.Import
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.time.LocalDateTime
import javax.crypto.spec.SecretKeySpec
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ImportTestcontainers(MySqlTestContainer::class)
@Import(AuthMemberTestController::class)
class RequestAuthenticationTest {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jsonMapper: JsonMapper

    @Autowired
    private lateinit var accessTokenIssuer: AccessTokenIssuer

    @Autowired
    private lateinit var jwtEncoder: JwtEncoder

    @Autowired
    private lateinit var memberRepository: MemberRepository

    @Autowired
    private lateinit var socialAccountRepository: SocialAccountRepository

    @Autowired
    private lateinit var dataSource: DataSource

    private val api by lazy { SecurityTestApi(port, jsonMapper) }

    @AfterEach
    fun tearDown() = DatabaseCleaner(dataSource, ReferenceTables.NAMES).clean()

    @Test
    fun `Access Token이 없으면 401 MISSING_ACCESS_TOKEN이다`() {
        val result = api.get(AuthMemberTestController.PATH)

        result.assertError(401, "MISSING_ACCESS_TOKEN")
        assertEquals("인증이 필요합니다.", result.body["message"].asString())
        assertEquals("Bearer", result.headers.firstValue("WWW-Authenticate").orElse(null))
    }

    @Test
    fun `Bearer로 시작하지 않는 Authorization 헤더는 토큰이 없는 것으로 본다`() {
        api.get(AuthMemberTestController.PATH, "Basic dXNlcjpwYXNz").assertError(401, "MISSING_ACCESS_TOKEN")
    }

    @Test
    fun `형식이 틀렸거나 서명이 다르거나 만료됐거나 sub가 회원 ID가 아닌 토큰은 401 INVALID_ACCESS_TOKEN이다`() {
        val memberId = memberRepository.save(Member()).id.toString()
        val now = Instant.now()
        val otherKeyEncoder = NimbusJwtEncoder.withSecretKey(SecretKeySpec(ByteArray(32) { 1 }, "HmacSHA256")).build()

        listOf(
            "not-a-jwt",
            otherKeyEncoder.encodeToken(memberId, now, now.plusSeconds(600)),
            jwtEncoder.encodeToken(memberId, now.minusSeconds(7200), now.minusSeconds(3600)),
            jwtEncoder.encodeToken("not-a-member-id", now, now.plusSeconds(600)),
        ).forEach { token ->
            api.get(AuthMemberTestController.PATH, "Bearer $token").assertError(401, "INVALID_ACCESS_TOKEN")
        }
    }

    @Test
    fun `유효한 토큰이면 Controller가 AuthMember로 회원 ID를 받는다`() {
        val memberId = memberRepository.save(Member()).id

        val result = api.get(AuthMemberTestController.PATH, "Bearer ${accessTokenIssuer.issue(memberId)}")

        assertEquals(200, result.status, result.raw)
        assertEquals(memberId, result.body["data"].asLong())
    }

    @Test
    fun `없거나 탈퇴한 회원의 토큰은 만료 전이라도 401 INVALID_ACCESS_TOKEN이다`() {
        val withdrawn = memberRepository.save(Member().apply { withdraw(LocalDateTime.now()) })

        for (memberId in listOf(withdrawn.id, Long.MAX_VALUE)) {
            api.get(AuthMemberTestController.PATH, "Bearer ${accessTokenIssuer.issue(memberId)}")
                .assertError(401, "INVALID_ACCESS_TOKEN")
        }
    }

    @Test
    fun `홈과 마이페이지는 Bearer 인증을 요구한다`() {
        for (path in listOf("/home", "/me")) {
            api.get(path).assertError(401, "MISSING_ACCESS_TOKEN")
        }
    }

    @Test
    fun `소원과 사주가 없는 회원에게 홈 오류와 빈 마이페이지를 반환한다`() {
        val memberId = memberRepository.save(Member()).id
        socialAccountRepository.save(SocialAccount(memberId, "KAKAO", "user-1"))
        val authorization = "Bearer ${accessTokenIssuer.issue(memberId)}"
        api.get("/home", authorization).assertError(404, "WISH_NOT_FOUND")

        val page = api.get("/me", authorization)
        assertEquals(200, page.status, page.raw)
        val data = page.body["data"]
        assertEquals("KAKAO", data["provider"].asString())
        assertTrue(data["saju"].isNull)
        assertEquals(0, data["stackedStoneCount"].asLong())
        assertEquals(0, data["fulfilledWishCount"].asLong())
        assertEquals(0, data["longestStreakDays"].asInt())
    }

    @Test
    fun `마이페이지를 조회하는 사이에 탈퇴해 소셜 계정이 없으면 401 INVALID_ACCESS_TOKEN이다`() {
        val memberId = memberRepository.save(Member()).id

        api.get("/me", "Bearer ${accessTokenIssuer.issue(memberId)}").assertError(401, "INVALID_ACCESS_TOKEN")
    }

    @Test
    fun `인증 API는 Authorization 헤더를 읽지 않는다`() {
        api.post("/auth/refresh", """{"refreshToken":"unknown-refresh-token"}""", "Bearer not-a-jwt")
            .assertError(401, "AUTH_REFRESH_TOKEN_INVALID")
    }

    @Test
    fun `헬스 체크와 Swagger 문서는 토큰 없이 열린다`() {
        assertEquals(200, api.get("/actuator/health").status)
        assertEquals(200, api.get("/v3/api-docs").status)
        assertEquals(200, api.get("/v3/api-docs/swagger-config").status)
        assertEquals(200, api.get("/swagger-ui/index.html").status)
    }

    @Test
    fun `공개 경로는 만료되거나 틀린 토큰이 붙어 와도 열린다`() {
        val now = Instant.now()
        val expired = jwtEncoder.encodeToken("7", now.minusSeconds(7200), now.minusSeconds(3600))

        listOf("Bearer $expired", "Bearer not-a-jwt").forEach { authorization ->
            assertEquals(200, api.get("/actuator/health", authorization).status)
            assertEquals(200, api.get("/v3/api-docs", authorization).status)
        }
    }

    @Test
    fun `Nginx가 HTTPS로 받아 넘긴 요청에도 앱은 HSTS 헤더를 붙이지 않는다`() {
        val result = api.get("/actuator/health", headers = mapOf("X-Forwarded-Proto" to "https"))

        assertEquals(200, result.status, result.raw)
        assertEquals(null, result.headers.firstValue("Strict-Transport-Security").orElse(null))
    }

    @Test
    fun `Swagger 문서에 AuthMember 파라미터는 나오지 않는다`() {
        val operation = api.get("/v3/api-docs").body["paths"][AuthMemberTestController.PATH]["get"]

        assertTrue(operation["parameters"]?.isEmpty ?: true, operation.toString())
    }

    @Test
    fun `토큰이 필요한 경로도 허용한 origin의 preflight에는 토큰 없이 CORS로 응답한다`() {
        val allowed = api.preflight(AuthMemberTestController.PATH, "http://localhost:3000")

        assertEquals(200, allowed.status, allowed.raw)
        assertEquals("http://localhost:3000", allowed.headers.firstValue("Access-Control-Allow-Origin").orElse(null))
        assertEquals(403, api.preflight(AuthMemberTestController.PATH, "https://not-allowed.example").status)
    }
}
