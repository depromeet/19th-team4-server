package com.moun.app.client.sociallogin.kakao

import com.moun.app.client.sociallogin.SocialCredential
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.SocialUser
import com.moun.app.client.sociallogin.config.SocialLoginProperties
import com.moun.app.client.sociallogin.error.InvalidSocialCredentialException
import com.moun.app.client.sociallogin.error.SocialProviderException
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withException
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import java.net.SocketTimeoutException
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class KakaoLoginClientTest {
    private val builder = RestClient.builder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val client = KakaoLoginClient(builder.build(), SocialLoginProperties.Kakao(CLIENT_ID, CLIENT_SECRET, "test-admin-key"))

    @Test
    fun `앱 어드민 키와 카카오 회원 번호로 연결을 해제한다`() {
        val form = LinkedMultiValueMap<String, String>().apply {
            add("target_id_type", "user_id")
            add("target_id", "123")
        }
        server.expect(requestTo(KakaoLoginClient.UNLINK_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "KakaoAK test-admin-key"))
            .andExpect(content().formData(form))
            .andRespond(withSuccess("""{"id":123}""", MediaType.APPLICATION_JSON))

        client.unlink("123")
        server.verify()
    }

    @Test
    fun `이미 연결이 끊긴 계정이면 탈퇴를 계속할 수 있다`() {
        server.expect(requestTo(KakaoLoginClient.UNLINK_URL))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body("""{"code":-101}"""))

        client.unlink("123")
        server.verify()
    }

    @ParameterizedTest
    @CsvSource(
        """OK, '{"id":456}'""",
        """BAD_REQUEST, '{"code":-2}'""",
        "BAD_GATEWAY, ''",
    )
    fun `다른 회원 번호나 미연결 이외의 오류는 연결 해제 성공으로 보지 않는다`(status: HttpStatus, body: String) {
        server.expect(requestTo(KakaoLoginClient.UNLINK_URL))
            .andRespond(withStatus(status).contentType(MediaType.APPLICATION_JSON).body(body))

        val error = assertFailsWith<SocialProviderException> { client.unlink("123") }
        assertContains(error.message!!, "status=${status.value()}")
        server.verify()
    }

    @Test
    fun `인가 코드를 토큰으로 바꾸고 회원 번호를 가져온다`() {
        val form = LinkedMultiValueMap<String, String>().apply {
            add("grant_type", "authorization_code")
            add("client_id", CLIENT_ID)
            add("client_secret", CLIENT_SECRET)
            add("redirect_uri", REDIRECT_URI)
            add("code", CODE)
        }
        server.expect(requestTo(KakaoLoginClient.TOKEN_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().formData(form))
            .andRespond(withSuccess("""{"access_token":"kakao-access-token","token_type":"bearer"}""", MediaType.APPLICATION_JSON))
        server.expect(requestTo(KakaoLoginClient.USER_URL))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer kakao-access-token"))
            .andRespond(withSuccess("""{"id":1234567890,"connected_at":"2026-12-09T00:00:00Z"}""", MediaType.APPLICATION_JSON))

        val user = client.authenticate(CREDENTIAL)

        assertEquals(SocialUser(SocialProvider.KAKAO, "1234567890"), user)
        server.verify()
    }

    @Test
    fun `카카오가 인가 코드를 거절하면 거절 예외를 던지고 응답 본문은 담지 않는다`() {
        respondToken(
            HttpStatus.BAD_REQUEST,
            """{"error":"invalid_grant","error_description":"authorization code not found for code=$CODE","error_code":"KOE320"}""",
        )

        val exception = assertFailsWith<InvalidSocialCredentialException> { client.authenticate(CREDENTIAL) }

        assertEquals(SocialProvider.KAKAO, exception.provider)
        assertContains(exception.message!!, "error_code=KOE320")
        assertFalse(CODE in exception.message!!)
        assertNull(exception.cause)
    }

    @Test
    fun `앱 키 설정 오류는 거절로 보지 않는다`() {
        respondToken(
            HttpStatus.UNAUTHORIZED,
            """{"error":"invalid_client","error_description":"Bad client credentials","error_code":"KOE010"}""",
        )

        assertFailsWith<SocialProviderException> { client.authenticate(CREDENTIAL) }
    }

    @Test
    fun `카카오 서버 오류는 본문을 읽지 못해도 거절로 보지 않는다`() {
        server.expect(requestTo(KakaoLoginClient.TOKEN_URL))
            .andRespond(withStatus(HttpStatus.BAD_GATEWAY).contentType(MediaType.TEXT_HTML).body("<html>Bad Gateway</html>"))

        val exception = assertFailsWith<SocialProviderException> { client.authenticate(CREDENTIAL) }

        assertContains(exception.message!!, "status=502")
    }

    @Test
    fun `사용자 정보를 가져오지 못하면 거절로 보지 않는다`() {
        respondToken(HttpStatus.OK, """{"access_token":"kakao-access-token"}""")
        server.expect(requestTo(KakaoLoginClient.USER_URL))
            .andRespond(
                withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
                    .body("""{"msg":"this access token does not exist","code":-401}"""),
            )

        assertFailsWith<SocialProviderException> { client.authenticate(CREDENTIAL) }
    }

    @Test
    fun `응답이 제때 오지 않으면 연결 예외가 그대로 나간다`() {
        server.expect(requestTo(KakaoLoginClient.TOKEN_URL))
            .andRespond(withException(SocketTimeoutException("Read timed out")))

        assertFailsWith<ResourceAccessException> { client.authenticate(CREDENTIAL) }
    }

    private fun respondToken(status: HttpStatus, body: String) {
        server.expect(requestTo(KakaoLoginClient.TOKEN_URL))
            .andRespond(withStatus(status).contentType(MediaType.APPLICATION_JSON).body(body))
    }

    companion object {
        private const val CLIENT_ID = "kakao-client-id"
        private const val CLIENT_SECRET = "kakao-client-secret"
        private const val REDIRECT_URI = "https://app.example.com/oauth/kakao"
        private const val CODE = "kakao-authorization-code"
        private val CREDENTIAL = SocialCredential.AuthorizationCode(CODE, REDIRECT_URI, "kakao-state")
    }
}
