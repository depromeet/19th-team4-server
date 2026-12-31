package com.moun.app.client.sociallogin.naver

import com.moun.app.client.sociallogin.SocialCredential
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.SocialUser
import com.moun.app.client.sociallogin.config.SocialLoginProperties
import com.moun.app.client.sociallogin.error.InvalidSocialCredentialException
import com.moun.app.client.sociallogin.error.SocialAccountMismatchException
import com.moun.app.client.sociallogin.error.SocialProviderException
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class NaverLoginClientTest {
    private val builder = RestClient.builder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val client = NaverLoginClient(builder.build(), SocialLoginProperties.Naver(CLIENT_ID, CLIENT_SECRET))

    @Test
    fun `인가 코드를 토큰으로 바꾸고 회원 식별자를 가져온다`() {
        val form = LinkedMultiValueMap<String, String>().apply {
            add("grant_type", "authorization_code")
            add("client_id", CLIENT_ID)
            add("client_secret", CLIENT_SECRET)
            add("code", CODE)
            add("state", STATE)
        }
        server.expect(requestTo(NaverLoginClient.TOKEN_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().formData(form))
            .andRespond(
                withSuccess(
                    """{"access_token":"naver-access-token","token_type":"bearer","expires_in":"3600"}""",
                    MediaType.APPLICATION_JSON,
                ),
            )
        server.expect(requestTo(NaverLoginClient.PROFILE_URL))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer naver-access-token"))
            .andRespond(
                withSuccess(
                    """{"resultcode":"00","message":"success","response":{"id":"naver-member-id","nickname":"n"}}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        val user = client.authenticate(CREDENTIAL)

        assertEquals(SocialUser(SocialProvider.NAVER, "naver-member-id"), user)
        server.verify()
    }

    @ParameterizedTest
    @ValueSource(strings = ["invalid_request", "unauthorized_client"])
    fun `네이버가 200 응답 본문으로 인가 코드를 거절하면 거절 예외를 던진다`(error: String) {
        respondToken("""{"error":"$error","error_description":"no valid data in session"}""")

        val exception = assertFailsWith<InvalidSocialCredentialException> { client.authenticate(CREDENTIAL) }

        assertEquals(SocialProvider.NAVER, exception.provider)
        assertContains(exception.message!!, "error=$error")
        assertFalse("no valid data" in exception.message!!)
    }

    @Test
    fun `거절이 아닌 오류 코드는 거절로 보지 않는다`() {
        respondToken("""{"error":"server_error","error_description":"internal error"}""")

        assertFailsWith<SocialProviderException> { client.authenticate(CREDENTIAL) }
    }

    @Test
    fun `프로필을 가져오지 못하면 거절로 보지 않는다`() {
        respondToken("""{"access_token":"naver-access-token","token_type":"bearer","expires_in":"3600"}""")
        server.expect(requestTo(NaverLoginClient.PROFILE_URL))
            .andRespond(
                withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
                    .body("""{"resultcode":"024","message":"Authentication failed"}"""),
            )

        assertFailsWith<SocialProviderException> { client.authenticate(CREDENTIAL) }
    }

    @Test
    fun `인가 코드의 계정이 연결을 해제할 계정이면 그 계정의 토큰으로 연결을 해제한다`() {
        val form = LinkedMultiValueMap<String, String>().apply {
            add("client_id", CLIENT_ID)
            add("client_secret", CLIENT_SECRET)
            add("token", ACCESS_TOKEN)
            add("token_type_hint", "access_token")
        }
        respondToken("""{"access_token":"$ACCESS_TOKEN"}""")
        respondProfile()
        server.expect(requestTo(NaverLoginClient.REVOKE_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().formData(form))
            .andRespond(withSuccess())

        client.unlink(CREDENTIAL, "naver-member-id")

        server.verify()
    }

    @Test
    fun `인가 코드의 계정이 연결을 해제할 계정과 다르면 연결 해제를 요청하지 않는다`() {
        respondToken("""{"access_token":"$ACCESS_TOKEN"}""")
        respondProfile()

        assertFailsWith<SocialAccountMismatchException> { client.unlink(CREDENTIAL, "other-member-id") }

        server.verify()
    }

    @ParameterizedTest
    @CsvSource("400, invalid_request", "401, unauthorized_client", "503, temporarily_unavailable")
    fun `연결 해제에 실패하면 HTTP 상태와 네이버 에러 코드를 남기고 토큰은 담지 않는다`(status: Int, error: String) {
        respondToken("""{"access_token":"$ACCESS_TOKEN"}""")
        respondProfile()
        server.expect(requestTo(NaverLoginClient.REVOKE_URL))
            .andRespond(
                withStatus(HttpStatus.valueOf(status)).contentType(MediaType.APPLICATION_JSON)
                    .body("""{"error":"$error","error_description":"invalid token: $ACCESS_TOKEN"}"""),
            )

        val exception = assertFailsWith<SocialProviderException> { client.unlink(CREDENTIAL, "naver-member-id") }

        assertEquals("NAVER 연결 해제 실패: status=$status, error=$error", exception.message)
    }

    @ParameterizedTest
    @ValueSource(ints = [200, 401])
    fun `연결 해제 응답으로 오류 페이지가 오면 200이어도 성공으로 보지 않는다`(status: Int) {
        respondToken("""{"access_token":"$ACCESS_TOKEN"}""")
        respondProfile()
        server.expect(requestTo(NaverLoginClient.REVOKE_URL))
            .andRespond(
                withStatus(HttpStatus.valueOf(status)).contentType(MediaType.TEXT_HTML).body("<html>접속 불가</html>"),
            )

        val exception = assertFailsWith<SocialProviderException> { client.unlink(CREDENTIAL, "naver-member-id") }

        assertEquals("NAVER 연결 해제 실패: status=$status", exception.message)
    }

    private fun respondProfile() {
        server.expect(requestTo(NaverLoginClient.PROFILE_URL))
            .andRespond(withSuccess("""{"resultcode":"00","response":{"id":"naver-member-id"}}""", MediaType.APPLICATION_JSON))
    }

    private fun respondToken(body: String) {
        server.expect(requestTo(NaverLoginClient.TOKEN_URL))
            .andRespond(withSuccess(body, MediaType.APPLICATION_JSON))
    }

    companion object {
        private const val CLIENT_ID = "naver-client-id"
        private const val CLIENT_SECRET = "naver-client-secret"
        private const val CODE = "naver-authorization-code"
        private const val ACCESS_TOKEN = "naver-access-token"
        private const val STATE = "naver-state"
        private val CREDENTIAL = SocialCredential.AuthorizationCode(CODE, "https://app.example.com/oauth/naver", STATE)
    }
}
