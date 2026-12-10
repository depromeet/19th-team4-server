package com.moun.app.support.web.error

import com.moun.app.support.error.ErrorCode
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.MediaType
import tools.jackson.databind.json.JsonMapper

/**
 * `HttpServletResponse`에 [ApiErrorResponse]를 쓴다.
 *
 * Controller 밖(필터)에서 직접 응답해야 할 때 쓴다. 예를 들어 앱의 `AuthenticationEntryPoint`가
 * 인증 실패 코드를 골라 이 클래스로 401 응답을 쓴다. 이 모듈은 인증을 모른다.
 */
class ApiErrorResponseWriter(
    private val jsonMapper: JsonMapper,
) {
    fun write(response: HttpServletResponse, errorCode: ErrorCode) {
        val body = ApiErrorResponse.of(errorCode)
        response.status = body.status
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        jsonMapper.writeValue(response.outputStream, body)
    }
}
