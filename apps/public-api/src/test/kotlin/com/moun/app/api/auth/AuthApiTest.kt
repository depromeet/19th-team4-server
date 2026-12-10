package com.moun.app.api.auth

import com.moun.app.client.sociallogin.SocialLoginClient
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.error.InvalidSocialCredentialException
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

    @AfterEach
    fun tearDown() {
        DatabaseCleaner(dataSource).clean()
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
    fun `인증 API는 Swagger 문서에 토큰 없이 부르는 API로 나온다`() {
        val response = client.send(
            HttpRequest.newBuilder(URI.create("http://localhost:$port/v3/api-docs")).build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        val operation = jsonMapper.readTree(response.body())["paths"]["/auth/login"]["post"]

        assertTrue(operation["security"].isEmpty, operation.toString())
        assertTrue(operation["responses"]["200"].has("content"), operation.toString())
        assertTrue(operation["responses"].has("401"), operation.toString())
    }

    private data class Result(val status: Int, val body: JsonNode, val raw: String)

    private fun login() = call("/auth/login", """{"provider":"KAKAO","code":"c","redirectUri":"r","state":"s"}""")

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
