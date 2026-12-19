package com.moun.app.support.web.error

import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.ErrorType
import org.springframework.http.HttpStatus

/** [ErrorType]을 HTTP status로 바꾼다. */
object ErrorTypeStatus {

    fun of(type: ErrorType): HttpStatus = when (type) {
        ErrorType.INVALID_INPUT -> HttpStatus.BAD_REQUEST
        ErrorType.UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED
        ErrorType.FORBIDDEN -> HttpStatus.FORBIDDEN
        ErrorType.NOT_FOUND -> HttpStatus.NOT_FOUND
        ErrorType.CONFLICT -> HttpStatus.CONFLICT
        ErrorType.INTERNAL -> HttpStatus.INTERNAL_SERVER_ERROR
        ErrorType.UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE
    }

    /**
     * 프레임워크가 정한 status에 맞는 공통 코드를 고른다.
     * 404는 `NOT_FOUND`, 5xx는 `INTERNAL_ERROR`, 그 밖의 4xx는 `INVALID_INPUT`이다.
     */
    fun commonCodeOf(status: Int): CommonErrorCode = when {
        status == HttpStatus.NOT_FOUND.value() -> CommonErrorCode.NOT_FOUND
        status >= 500 -> CommonErrorCode.INTERNAL_ERROR
        else -> CommonErrorCode.INVALID_INPUT
    }
}
