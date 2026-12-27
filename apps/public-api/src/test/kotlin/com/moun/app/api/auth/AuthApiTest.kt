package com.moun.app.api.auth

import com.moun.app.api.common.security.SecurityTestApi
import com.moun.app.client.sociallogin.SocialLoginClient
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.error.InvalidSocialCredentialException
import com.moun.app.domain.ReferenceTables
import com.moun.app.support.testsupport.db.DatabaseCleaner
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.test.context.bean.override.convention.TestBean
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.MessageDigest
import java.time.LocalDateTime
import java.util.HexFormat
import java.util.concurrent.TimeUnit
import javax.crypto.SecretKey
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ImportTestcontainers(MySqlTestContainer::class)
class AuthApiTest {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jsonMapper: JsonMapper

    @Autowired
    private lateinit var dataSource: DataSource

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    @Autowired
    private lateinit var accessTokenKey: SecretKey

    @TestBean(name = "kakaoLoginClient", methodName = "fakeKakaoLoginClient")
    private lateinit var kakaoLoginClient: SocialLoginClient

    private val kakao get() = kakaoLoginClient as FakeSocialLoginClient

    private val client = HttpClient.newHttpClient()
    private val api by lazy { SecurityTestApi(port, jsonMapper) }

    @AfterEach
    fun tearDown() {
        DatabaseCleaner(dataSource, ReferenceTables.NAMES).clean()
        kakao.reset()
    }

    @Test
    fun `처음 로그인하면 회원과 소셜 계정을 만들고 그 회원의 Access Token을 준다`() {
        kakao.providerUserId = "kakao-1"

        val result = login()

        assertEquals(200, result.status, result.raw)
        val memberId = memberIdOf(result.body["data"]["accessToken"].asString())
        assertEquals(1, count("member"))
        assertEquals(memberId, socialAccountMemberId("KAKAO", "kakao-1"))
    }

    @Test
    fun `같은 계정으로 다시 로그인하면 같은 회원이다`() {
        val first = memberIdOf(login().body["data"]["accessToken"].asString())
        val second = memberIdOf(login().body["data"]["accessToken"].asString())

        assertEquals(first, second)
        assertEquals(1, count("member"))
        assertEquals(2, count("refresh_token"))
    }

    @Test
    fun `다른 계정으로 로그인하면 다른 회원이다`() {
        val first = memberIdOf(login().body["data"]["accessToken"].asString())
        kakao.providerUserId = "kakao-2"
        val second = memberIdOf(login().body["data"]["accessToken"].asString())

        assertNotEquals(first, second)
    }

    @Test
    fun `벤더가 인가 코드를 거절하면 401 AUTH_SOCIAL_LOGIN_FAILED다`() {
        kakao.failure = InvalidSocialCredentialException(SocialProvider.KAKAO, "인가 코드 거절")

        assertError(login(), 401, "AUTH_SOCIAL_LOGIN_FAILED")
        assertEquals(0, count("member"))
    }

    @Test
    fun `벤더 장애는 500 INTERNAL_ERROR다`() {
        kakao.failure = IllegalStateException("벤더 응답 없음")

        assertError(login(), 500, "INTERNAL_ERROR")
    }

    @Test
    fun `허용한 origin에서만 브라우저가 인증 API를 부를 수 있다`() {
        val allowed = preflight("http://localhost:3000")

        assertEquals(200, allowed.statusCode())
        assertEquals("http://localhost:3000", allowed.headers().firstValue("Access-Control-Allow-Origin").orElse(null))
        assertEquals(403, preflight("https://not-allowed.example").statusCode())
    }

    @Test
    fun `지원하지 않는 provider나 빠진 필드는 400 INVALID_INPUT이다`() {
        assertError(call("/auth/login", """{"provider":"GOOGLE","code":"c","redirectUri":"r","state":"s"}"""), 400, "INVALID_INPUT")
        assertError(call("/auth/login", """{"provider":"KAKAO","redirectUri":"r","state":"s"}"""), 400, "INVALID_INPUT")
        assertError(call("/auth/login", """{"provider":"KAKAO","code":" ","redirectUri":"r","state":"s"}"""), 400, "INVALID_INPUT")
    }

    @Test
    fun `로그인하면 Refresh Token도 주고 서버에는 해시만 남긴다`() {
        val refreshToken = login().body["data"]["refreshToken"].asString()

        val storedHash = jdbcTemplate.queryForObject("SELECT token_hash FROM refresh_token", String::class.java)
        assertEquals(sha256Hex(refreshToken), storedHash)
    }

    @Test
    fun `Refresh Token으로 두 토큰을 새로 받고 보낸 Refresh Token은 더 쓸 수 없다`() {
        val first = login().body["data"]

        val result = refresh(first["refreshToken"].asString())

        assertEquals(200, result.status, result.raw)
        val second = result.body["data"]
        assertEquals(memberIdOf(first["accessToken"].asString()), memberIdOf(second["accessToken"].asString()))
        assertError(refresh(first["refreshToken"].asString()), 401, "AUTH_REFRESH_TOKEN_INVALID")
        assertEquals(200, refresh(second["refreshToken"].asString()).status)
    }

    @Test
    fun `재발급하면 Refresh Token 만료 시각을 다시 14일 뒤로 잡는다`() {
        val refreshToken = login().body["data"]["refreshToken"].asString()
        jdbcTemplate.update("UPDATE refresh_token SET expires_at = ?", LocalDateTime.now().plusMinutes(1))

        refresh(refreshToken)

        val expiresAt = jdbcTemplate.queryForObject("SELECT expires_at FROM refresh_token", LocalDateTime::class.java)!!
        assertTrue(expiresAt.isAfter(LocalDateTime.now().plusDays(14).minusMinutes(1)), expiresAt.toString())
    }

    @Test
    fun `없거나 만료된 Refresh Token은 401 AUTH_REFRESH_TOKEN_INVALID다`() {
        assertError(refresh("unknown-refresh-token"), 401, "AUTH_REFRESH_TOKEN_INVALID")

        val refreshToken = login().body["data"]["refreshToken"].asString()
        jdbcTemplate.update("UPDATE refresh_token SET expires_at = ?", LocalDateTime.now().minusSeconds(1))

        assertError(refresh(refreshToken), 401, "AUTH_REFRESH_TOKEN_INVALID")
    }

    @Test
    fun `탈퇴하면 본인 계정과 모든 세션이 사라지고 재가입해도 기존 토큰을 쓸 수 없다`() {
        val first = login().body["data"]
        val second = login().body["data"]
        val bearer = "Bearer " + first["accessToken"].asString()
        val memberId = memberIdOf(first["accessToken"].asString())
        kakao.providerUserId = "other"
        val other = login().body["data"]

        val deleted = api.delete("/me", bearer)

        assertEquals(204, deleted.status, deleted.raw)
        assertEquals("", deleted.raw)
        assertEquals(listOf("user-1"), kakao.unlinked)
        assertEquals(1, count("member"))
        assertEquals(1, count("social_account"))
        assertEquals(1, count("refresh_token"))
        assertEquals(200, api.get("/me", "Bearer " + other["accessToken"].asString()).status)
        for (tokens in listOf(first, second)) {
            assertError(refresh(tokens["refreshToken"].asString()), 401, "AUTH_REFRESH_TOKEN_INVALID")
        }
        api.delete("/me", bearer).assertError(401, "INVALID_ACCESS_TOKEN")
        assertEquals(1, kakao.unlinked.size)

        kakao.providerUserId = "user-1"
        assertNotEquals(memberId, memberIdOf(login().body["data"]["accessToken"].asString()))
        api.get("/me", bearer).assertError(401, "INVALID_ACCESS_TOKEN")
    }

    @Test
    fun `동시에 탈퇴해도 한 요청만 연결을 해제한다`() {
        val token = login().body["data"]["accessToken"].asString()
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port/me"))
            .header("Authorization", "Bearer $token")
            .DELETE()
            .build()

        val requests = List(2) { client.sendAsync(request, HttpResponse.BodyHandlers.ofString()) }

        assertEquals(listOf(204, 401), requests.map { it.get(10, TimeUnit.SECONDS).statusCode() }.sorted())
        assertEquals(listOf("user-1"), kakao.unlinked)
    }

    @Test
    fun `연결 해제에 실패하면 계정과 세션을 유지하고 다시 탈퇴할 수 있다`() {
        val tokens = login().body["data"]
        val bearer = "Bearer " + tokens["accessToken"].asString()
        kakao.failure = IllegalStateException("벤더 응답 없음")

        api.delete("/me", bearer).assertError(500, "INTERNAL_ERROR")
        assertEquals(1, count("social_account"))
        assertEquals(200, refresh(tokens["refreshToken"].asString()).status)

        kakao.failure = null
        assertEquals(204, api.delete("/me", bearer).status)
        assertEquals(0, count("member"))
    }

    @Test
    fun `로그아웃하면 그 Refresh Token은 더 쓸 수 없다`() {
        val refreshToken = login().body["data"]["refreshToken"].asString()

        val result = logout(refreshToken)

        assertEquals(200, result.status, result.raw)
        assertTrue(result.body["data"].isNull, result.raw)
        assertError(refresh(refreshToken), 401, "AUTH_REFRESH_TOKEN_INVALID")
    }

    @Test
    fun `없는 Refresh Token으로 로그아웃해도 200이다`() {
        assertEquals(200, logout("unknown-refresh-token").status)
    }

    @Test
    fun `재발급과 로그아웃에 Refresh Token이 없으면 400 INVALID_INPUT이다`() {
        assertError(call("/auth/refresh", "{}"), 400, "INVALID_INPUT")
        assertError(call("/auth/logout", """{"refreshToken":" "}"""), 400, "INVALID_INPUT")
    }

    @Test
    fun `인증 API는 Swagger 문서에 토큰 없이 부르는 API로 나온다`() {
        val response = client.send(
            HttpRequest.newBuilder(URI.create("http://localhost:$port/v3/api-docs")).build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        val paths = jsonMapper.readTree(response.body())["paths"]

        listOf("/auth/login", "/auth/refresh", "/auth/logout").forEach { path ->
            val operation = paths[path]["post"]
            assertTrue(operation["security"].isEmpty, "$path: $operation")
            assertTrue(operation["responses"]["200"].has("content"), "$path: $operation")
        }
    }

    private data class Result(val status: Int, val body: JsonNode, val raw: String)

    private fun login() = call("/auth/login", """{"provider":"KAKAO","code":"c","redirectUri":"r","state":"s"}""")

    private fun refresh(refreshToken: String) = call("/auth/refresh", """{"refreshToken":"$refreshToken"}""")

    private fun logout(refreshToken: String) = call("/auth/logout", """{"refreshToken":"$refreshToken"}""")

    private fun call(path: String, json: String): Result {
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port$path"))
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .header("Content-Type", "application/json")
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        return Result(response.statusCode(), jsonMapper.readTree(response.body()), response.body())
    }

    private fun preflight(origin: String): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port/auth/login"))
            .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
            .header("Origin", origin)
            .header("Access-Control-Request-Method", "POST")
            .header("Access-Control-Request-Headers", "content-type")
            .build()
        return client.send(request, HttpResponse.BodyHandlers.ofString())
    }

    private fun assertError(result: Result, status: Int, code: String) {
        assertEquals(status, result.status, result.raw)
        assertEquals(code, result.body["code"].asString(), result.raw)
    }

    private fun memberIdOf(accessToken: String): Long =
        NimbusJwtDecoder.withSecretKey(accessTokenKey).build().decode(accessToken).subject!!.toLong()

    private fun sha256Hex(value: String): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.toByteArray()))

    private fun count(table: String): Int =
        jdbcTemplate.queryForObject("SELECT COUNT(*) FROM $table", Int::class.java)!!

    private fun socialAccountMemberId(provider: String, providerUserId: String): Long =
        jdbcTemplate.queryForObject(
            "SELECT member_id FROM social_account WHERE provider = ? AND provider_user_id = ?",
            Long::class.java,
            provider,
            providerUserId,
        )!!

    companion object {
        @JvmStatic
        fun fakeKakaoLoginClient(): SocialLoginClient = FakeSocialLoginClient(SocialProvider.KAKAO)
    }
}
