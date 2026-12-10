package com.moun.app.client.sociallogin.naver

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.moun.app.client.sociallogin.SocialCredential
import com.moun.app.client.sociallogin.SocialLoginClient
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.SocialUser
import com.moun.app.client.sociallogin.config.SocialLoginProperties
import com.moun.app.client.sociallogin.error.SocialProviderException
import com.moun.app.client.sociallogin.oauth.OAuthError
import com.moun.app.client.sociallogin.oauth.exchangeToken
import com.moun.app.client.sociallogin.oauth.exchangeUserInfo
import com.moun.app.client.sociallogin.oauth.tokenError
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient

internal class NaverLoginClient(
    private val restClient: RestClient,
    private val properties: SocialLoginProperties.Naver,
) : SocialLoginClient {
    override val provider = SocialProvider.NAVER

    override fun authenticate(credential: SocialCredential): SocialUser = when (credential) {
        is SocialCredential.AuthorizationCode -> SocialUser(provider, fetchUserId(exchange(credential)))
    }

    private fun exchange(credential: SocialCredential.AuthorizationCode): String {
        val form = LinkedMultiValueMap<String, String>().apply {
            add("grant_type", "authorization_code")
            add("client_id", properties.clientId)
            add("client_secret", properties.clientSecret)
            add("code", credential.code)
            add("state", credential.state)
        }
        val response = restClient.post()
            .uri(TOKEN_URL)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .exchangeToken(provider, NaverTokenResponse::class.java, REJECTED_ERRORS)
        return response.accessToken
            ?: throw tokenError(provider, HttpStatus.OK, OAuthError(response.error), REJECTED_ERRORS)
    }

    private fun fetchUserId(accessToken: String): String {
        val response = restClient.get()
            .uri(PROFILE_URL)
            .headers { it.setBearerAuth(accessToken) }
            .exchangeUserInfo(provider, NaverProfileResponse::class.java)
        return response.response?.id
            ?: throw SocialProviderException("$provider 사용자 정보 조회 실패: resultcode=${response.resultcode}")
    }

    companion object {
        const val TOKEN_URL = "https://nid.naver.com/oauth2.0/token"
        const val PROFILE_URL = "https://openapi.naver.com/v1/nid/me"
        private val REJECTED_ERRORS = setOf("invalid_request", "unauthorized_client")
    }
}

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class NaverTokenResponse(
    @JsonProperty("access_token")
    val accessToken: String? = null,
    val error: String? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class NaverProfileResponse(
    val resultcode: String? = null,
    val response: Profile? = null,
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    data class Profile(
        val id: String,
    )
}
