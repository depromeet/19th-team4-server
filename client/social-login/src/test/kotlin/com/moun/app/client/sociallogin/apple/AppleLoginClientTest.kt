package com.moun.app.client.sociallogin.apple

import com.moun.app.client.sociallogin.SocialCredential
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.SocialUser
import com.moun.app.client.sociallogin.config.SocialLoginProperties
import com.moun.app.client.sociallogin.error.InvalidSocialCredentialException
import com.moun.app.client.sociallogin.error.SocialProviderException
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.ECDSAVerifier
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.Arguments.argumentSet
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.http.client.ClientHttpRequest
import org.springframework.mock.http.client.MockClientHttpRequest
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.RequestMatcher
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import java.net.URLDecoder
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AppleLoginClientTest {
    private val builder = RestClient.builder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val idTokenDecoder = NimbusJwtDecoder.withPublicKey(APPLE_KEY.toRSAPublicKey()).build()
        .apply { setJwtValidator(AppleLoginClient.idTokenValidator(CLIENT_ID)) }
    private val client = AppleLoginClient(builder.build(), PROPERTIES, idTokenDecoder)

    @Test
    fun `인가 코드를 토큰으로 바꾸고 id_token의 sub를 가져온다`() {
        server.expect(requestTo(AppleLoginClient.TOKEN_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(
                content().formDataContains(
                    mapOf(
                        "grant_type" to "authorization_code",
                        "client_id" to CLIENT_ID,
                        "redirect_uri" to REDIRECT_URI,
                        "code" to CODE,
                    ),
                ),
            )
            .andRespond(tokenResponse(idToken()))

        val user = client.authenticate(CREDENTIAL)

        assertEquals(SocialUser(SocialProvider.APPLE, APPLE_MEMBER_ID), user)
        server.verify()
    }

    @Test
    fun `client secret은 ES256으로 서명하고 애플이 요구하는 클레임을 담는다`() {
        var clientSecret: String? = null
        server.expect(requestTo(AppleLoginClient.TOKEN_URL))
            .andExpect(RequestMatcher { clientSecret = formParam(it, "client_secret") })
            .andRespond(tokenResponse(idToken()))

        client.authenticate(CREDENTIAL)

        val jwt = SignedJWT.parse(clientSecret!!)
        assertEquals(JWSAlgorithm.ES256, jwt.header.algorithm)
        assertEquals(KEY_ID, jwt.header.keyID)
        assertTrue(jwt.verify(ECDSAVerifier(EC_KEY_PAIR.public as ECPublicKey)))
        val claims = jwt.jwtClaimsSet
        assertEquals(TEAM_ID, claims.issuer)
        assertEquals(CLIENT_ID, claims.subject)
        assertEquals(listOf(AppleLoginClient.ISSUER), claims.audience)
        assertEquals(Duration.ofMinutes(5), Duration.between(claims.issueTime.toInstant(), claims.expirationTime.toInstant()))
    }

    @Test
    fun `애플이 인가 코드를 거절하면 거절 예외를 던진다`() {
        server.expect(requestTo(AppleLoginClient.TOKEN_URL))
            .andRespond(withBadRequest().contentType(MediaType.APPLICATION_JSON).body("""{"error":"invalid_grant"}"""))

        val exception = assertFailsWith<InvalidSocialCredentialException> { client.authenticate(CREDENTIAL) }

        assertEquals(SocialProvider.APPLE, exception.provider)
    }

    @Test
    fun `client secret이 잘못되면 거절로 보지 않는다`() {
        server.expect(requestTo(AppleLoginClient.TOKEN_URL))
            .andRespond(withBadRequest().contentType(MediaType.APPLICATION_JSON).body("""{"error":"invalid_client"}"""))

        assertFailsWith<SocialProviderException> { client.authenticate(CREDENTIAL) }
    }

    @ParameterizedTest
    @MethodSource("invalidIdTokens")
    fun `id_token 검증에 실패하면 거절로 보지 않는다`(idToken: String) {
        server.expect(requestTo(AppleLoginClient.TOKEN_URL)).andRespond(tokenResponse(idToken))

        assertFailsWith<SocialProviderException> { client.authenticate(CREDENTIAL) }
    }

    private fun tokenResponse(idToken: String) = withSuccess(
        """{"access_token":"apple-access-token","token_type":"Bearer","expires_in":3600,"id_token":"$idToken"}""",
        MediaType.APPLICATION_JSON,
    )

    private fun formParam(request: ClientHttpRequest, name: String): String =
        (request as MockClientHttpRequest).bodyAsString.split("&")
            .map { it.split("=", limit = 2) }
            .first { it[0] == name }
            .let { URLDecoder.decode(it[1], Charsets.UTF_8) }

    companion object {
        private const val CLIENT_ID = "com.example.app"
        private const val TEAM_ID = "TEAM123456"
        private const val KEY_ID = "KEY1234567"
        private const val REDIRECT_URI = "https://app.example.com/oauth/apple"
        private const val CODE = "apple-authorization-code"
        private const val APPLE_MEMBER_ID = "001234.apple-member-id.0123"
        private val CREDENTIAL = SocialCredential.AuthorizationCode(CODE, REDIRECT_URI, "apple-state")

        private val EC_KEY_PAIR: KeyPair = KeyPairGenerator.getInstance("EC")
            .apply { initialize(ECGenParameterSpec("secp256r1")) }
            .generateKeyPair()
        private val PROPERTIES = SocialLoginProperties.Apple(CLIENT_ID, TEAM_ID, KEY_ID, pem(EC_KEY_PAIR))
        private val APPLE_KEY: RSAKey = RSAKeyGenerator(2048).keyID("apple-key").generate()
        private val OTHER_KEY: RSAKey = RSAKeyGenerator(2048).keyID("apple-key").generate()

        @JvmStatic
        fun invalidIdTokens(): List<Arguments> = listOf(
            argumentSet("발급자가 다르다", idToken(issuer = "https://other.example.com")),
            argumentSet("대상이 다르다", idToken(audience = "com.example.other")),
            argumentSet("만료됐다", idToken(expiresAt = Instant.now().minus(Duration.ofMinutes(5)))),
            argumentSet("다른 키로 서명했다", idToken(signingKey = OTHER_KEY)),
        )

        private fun idToken(
            issuer: String = AppleLoginClient.ISSUER,
            audience: String = CLIENT_ID,
            expiresAt: Instant = Instant.now().plus(Duration.ofMinutes(10)),
            signingKey: RSAKey = APPLE_KEY,
        ): String {
            val claims = JWTClaimsSet.Builder()
                .issuer(issuer)
                .audience(audience)
                .subject(APPLE_MEMBER_ID)
                .issueTime(Date())
                .expirationTime(Date.from(expiresAt))
                .build()
            val header = JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.keyID).build()
            return SignedJWT(header, claims).apply { sign(RSASSASigner(signingKey)) }.serialize()
        }

        private fun pem(keyPair: KeyPair): String =
            "-----BEGIN PRIVATE KEY-----\n" +
                Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(keyPair.private.encoded) +
                "\n-----END PRIVATE KEY-----\n"
    }
}
