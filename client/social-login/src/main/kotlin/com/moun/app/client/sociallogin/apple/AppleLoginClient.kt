package com.moun.app.client.sociallogin.apple

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.moun.app.client.sociallogin.SocialCredential
import com.moun.app.client.sociallogin.SocialLoginClient
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.SocialUser
import com.moun.app.client.sociallogin.config.SocialLoginProperties
import com.moun.app.client.sociallogin.error.SocialProviderException
import com.moun.app.client.sociallogin.oauth.exchangeToken
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.ECDSASigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import org.springframework.http.MediaType
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtAudienceValidator
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestOperations
import java.security.KeyFactory
import java.security.interfaces.ECPrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.Date

internal class AppleLoginClient(
    private val restClient: RestClient,
    private val properties: SocialLoginProperties.Apple,
    private val idTokenDecoder: JwtDecoder,
) : SocialLoginClient {
    override val provider = SocialProvider.APPLE

    private val privateKey: ECPrivateKey by lazy { readPrivateKey(properties.privateKey) }

    override fun authenticate(credential: SocialCredential): SocialUser = when (credential) {
        is SocialCredential.AuthorizationCode -> SocialUser(provider, verify(exchange(credential)))
    }

    private fun exchange(credential: SocialCredential.AuthorizationCode): String {
        val form = LinkedMultiValueMap<String, String>().apply {
            add("grant_type", "authorization_code")
            add("client_id", properties.clientId)
            add("client_secret", createClientSecret())
            add("redirect_uri", credential.redirectUri)
            add("code", credential.code)
        }
        return restClient.post()
            .uri(TOKEN_URL)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .exchangeToken(provider, AppleTokenResponse::class.java, REJECTED_ERRORS)
            .idToken
    }

    private fun verify(idToken: String): String {
        val jwt = try {
            idTokenDecoder.decode(idToken)
        } catch (e: JwtException) {
            throw SocialProviderException("$provider id_token 검증 실패", e)
        }
        return jwt.subject ?: throw SocialProviderException("$provider id_token에 sub 없음")
    }

    private fun createClientSecret(): String {
        val now = Instant.now()
        val header = JWSHeader.Builder(JWSAlgorithm.ES256).keyID(properties.keyId).build()
        val claims = JWTClaimsSet.Builder()
            .issuer(properties.teamId)
            .subject(properties.clientId)
            .audience(ISSUER)
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(CLIENT_SECRET_TTL)))
            .build()
        return SignedJWT(header, claims).apply { sign(ECDSASigner(privateKey)) }.serialize()
    }

    companion object {
        const val ISSUER = "https://appleid.apple.com"
        const val TOKEN_URL = "https://appleid.apple.com/auth/token"
        private const val KEYS_URL = "https://appleid.apple.com/auth/keys"
        private val CLIENT_SECRET_TTL = Duration.ofMinutes(5)
        private val REJECTED_ERRORS = setOf("invalid_grant")

        fun idTokenDecoder(clientId: String, restOperations: RestOperations): JwtDecoder =
            NimbusJwtDecoder.withJwkSetUri(KEYS_URL).restOperations(restOperations).build()
                .apply { setJwtValidator(idTokenValidator(clientId)) }

        fun idTokenValidator(clientId: String): OAuth2TokenValidator<Jwt> =
            DelegatingOAuth2TokenValidator(
                JwtValidators.createDefaultWithIssuer(ISSUER),
                JwtAudienceValidator(clientId),
            )

        private fun readPrivateKey(pem: String): ECPrivateKey {
            val encoded = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .filterNot { it.isWhitespace() }
            val spec = PKCS8EncodedKeySpec(Base64.getDecoder().decode(encoded))
            return KeyFactory.getInstance("EC").generatePrivate(spec) as ECPrivateKey
        }
    }
}

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class AppleTokenResponse(
    @JsonProperty("id_token")
    val idToken: String,
)
