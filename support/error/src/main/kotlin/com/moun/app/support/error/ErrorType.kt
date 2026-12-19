package com.moun.app.support.error

enum class ErrorType {
    INVALID_INPUT,
    UNAUTHENTICATED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    INTERNAL,

    /** 기댈 외부 시스템이 잠시 응답하지 못한다. 잠시 뒤 다시 요청하면 될 수 있다 */
    UNAVAILABLE,
}
