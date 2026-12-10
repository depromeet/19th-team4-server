package com.moun.app.support.web.error

import com.fasterxml.jackson.annotation.JsonInclude
import com.moun.app.support.error.ErrorCode

/**
 * 에러 응답 body.
 *
 * - [status]는 HTTP status와 같은 값이다.
 * - [message]는 항상 [ErrorCode.message]다. 예외에 넣은 메시지는 로그에만 남는다.
 * - [errors]는 `INVALID_INPUT`일 때만 있다. 비어 있으면 필드를 빼고 보낸다.
 */
data class ApiErrorResponse(
    val status: Int,
    val code: String,
    val message: String,
    @field:JsonInclude(JsonInclude.Include.NON_EMPTY)
    val errors: List<FieldErrorResponse> = emptyList(),
) {
    companion object {
        fun of(
            errorCode: ErrorCode,
            status: Int = ErrorTypeStatus.of(errorCode.type).value(),
            errors: List<FieldErrorResponse> = emptyList(),
        ): ApiErrorResponse = ApiErrorResponse(status, errorCode.code, errorCode.message, errors)
    }
}
