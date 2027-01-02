package com.moun.app.client.sociallogin.kakao

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.moun.app.client.sociallogin.SocialCredential
import com.moun.app.client.sociallogin.SocialLoginClient
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.SocialUser
import com.moun.app.client.sociallogin.config.SocialLoginProperties
import com.moun.app.client.sociallogin.error.SocialAccountMismatchException
import com.moun.app.client.sociallogin.oauth.bodyOrNull
import com.moun.app.client.sociallogin.oauth.exchangeToken
import com.moun.app.client.sociallogin.oauth.exchangeUserInfo
import com.moun.app.client.sociallogin.oauth.unlinkError
import com.moun.app.client.sociallogin.oauth.wrapRestClientException
import org.springframework.http.MediaType
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient

internal class KakaoLoginClient(
    private val restClient: RestClient,
    private val properties: SocialLoginProperties.Kakao,
) : SocialLoginClient {
    override val provider = SocialProvider.KAKAO

    override fun authenticate(credential: SocialCredential): SocialUser = when (credential) {
        is SocialCredential.AuthorizationCode -> SocialUser(provider, fetchUserId(exchange(credential)).toString())
    }

    override fun unlink(credential: SocialCredential, providerUserId: String) = when (credential) {
        is SocialCredential.AuthorizationCode -> wrapRestClientException(provider) {
            val accessToken = exchange(credential)
            if (fetchUserId(accessToken).toString() != providerUserId) throw SocialAccountMismatchException(provider)
            requestUnlink(accessToken, providerUserId)
        }
    }

    private fun exchange(credential: SocialCredential.AuthorizationCode): String {
        val form = LinkedMultiValueMap<String, String>().apply {
            add("grant_type", "authorization_code")
            add("client_id", properties.clientId)
            add("client_secret", properties.clientSecret)
            add("redirect_uri", credential.redirectUri)
            add("code", credential.code)
        }
        return restClient.post()
            .uri(TOKEN_URL)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .exchangeToken(provider, KakaoTokenResponse::class.java, REJECTED_ERRORS)
            .accessToken
    }

    private fun fetchUserId(accessToken: String): Long =
        restClient.get()
            .uri(USER_URL)
            .headers { it.setBearerAuth(accessToken) }
            .exchangeUserInfo(provider, KakaoUserResponse::class.java)
            .id

    private fun requestUnlink(accessToken: String, providerUserId: String) {
        restClient.post()
            .uri(UNLINK_URL)
            .headers { it.setBearerAuth(accessToken) }
            .exchange { _, response ->
                if (response.statusCode.isError) {
                    val error = response.bodyOrNull(KakaoUnlinkResponse::class.java)
                    throw unlinkError(provider, response.statusCode, error?.code?.toString())
                }
                val body = response.bodyTo(KakaoUnlinkResponse::class.java)
                if (body?.id?.toString() != providerUserId) {
                    throw unlinkError(provider, response.statusCode, body?.code?.toString())
                }
            }
    }

    companion object {
        const val TOKEN_URL = "https://kauth.kakao.com/oauth/token"
        const val USER_URL = "https://kapi.kakao.com/v2/user/me"
        const val UNLINK_URL = "https://kapi.kakao.com/v1/user/unlink"
        private val REJECTED_ERRORS = setOf("invalid_grant")
    }
}

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class KakaoTokenResponse(
    @JsonProperty("access_token")
    val accessToken: String,
)

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class KakaoUserResponse(
    val id: Long,
)

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class KakaoUnlinkResponse(
    val id: Long? = null,
    val code: Int? = null,
)
