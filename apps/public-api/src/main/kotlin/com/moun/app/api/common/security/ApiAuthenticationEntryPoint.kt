package com.moun.app.api.common.security

import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.web.error.ApiErrorResponseWriter
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.security.core.AuthenticationException
import org.springframework.security.oauth2.core.OAuth2AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint

/** 토큰이 없으면 Spring Security가 `InsufficientAuthenticationException`을, 무효면 `OAuth2AuthenticationException`을 넘긴다. */
class ApiAuthenticationEntryPoint(
    private val writer: ApiErrorResponseWriter,
) : AuthenticationEntryPoint {
    override fun commence(request: HttpServletRequest, response: HttpServletResponse, authException: AuthenticationException) {
        val errorCode = if (authException is OAuth2AuthenticationException) {
            CommonErrorCode.INVALID_ACCESS_TOKEN
        } else {
            CommonErrorCode.MISSING_ACCESS_TOKEN
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
        writer.write(response, errorCode)
    }
}
