package com.moun.app.client.sociallogin.oauth

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.error.InvalidSocialCredentialException
import com.moun.app.client.sociallogin.error.SocialProviderException
import org.springframework.http.HttpStatusCode
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class OAuthError(
    val error: String? = null,
    @JsonProperty("error_code")
    val errorCode: String? = null,
)

internal fun tokenError(
    provider: SocialProvider,
    status: HttpStatusCode,
    error: OAuthError?,
    rejectedErrors: Set<String>,
): RuntimeException {
    val detail = listOfNotNull(
        "status=${status.value()}",
        error?.error?.let { "error=$it" },
        error?.errorCode?.let { "error_code=$it" },
    ).joinToString(", ")
    return if (!status.is5xxServerError && error?.error in rejectedErrors) {
        InvalidSocialCredentialException(provider, "$provider 인가 코드 거절: $detail")
    } else {
        SocialProviderException("$provider 토큰 요청 실패: $detail")
    }
}

internal fun <T : Any> RestClient.RequestHeadersSpec<*>.exchangeToken(
    provider: SocialProvider,
    type: Class<T>,
    rejectedErrors: Set<String>,
): T = exchangeForRequiredValue { _, response ->
    if (response.statusCode.isError) {
        val error = try {
            response.bodyTo(OAuthError::class.java)
        } catch (e: RestClientException) {
            null
        }
        throw tokenError(provider, response.statusCode, error, rejectedErrors)
    }
    response.bodyTo(type) ?: throw SocialProviderException("$provider 토큰 응답 없음")
}

internal fun <T : Any> RestClient.RequestHeadersSpec<*>.exchangeUserInfo(
    provider: SocialProvider,
    type: Class<T>,
): T = exchangeForRequiredValue { _, response ->
    if (response.statusCode.isError) {
        throw SocialProviderException("$provider 사용자 정보 조회 실패: status=${response.statusCode.value()}")
    }
    response.bodyTo(type) ?: throw SocialProviderException("$provider 사용자 정보 응답 없음")
}
