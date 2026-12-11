package com.moun.app.api.common.security

import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.web.error.ApiErrorResponseWriter
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.web.access.AccessDeniedHandler

class ApiAccessDeniedHandler(
    private val writer: ApiErrorResponseWriter,
) : AccessDeniedHandler {
    override fun handle(request: HttpServletRequest, response: HttpServletResponse, accessDeniedException: AccessDeniedException) {
        writer.write(response, CommonErrorCode.FORBIDDEN)
    }
}
