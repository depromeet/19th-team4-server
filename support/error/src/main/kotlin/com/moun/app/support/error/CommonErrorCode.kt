package com.moun.app.support.error

enum class CommonErrorCode(
    override val message: String,
    override val type: ErrorType,
) : ErrorCode {
    INVALID_INPUT("요청 값이 올바르지 않습니다.", ErrorType.INVALID_INPUT),
    MISSING_ACCESS_TOKEN("인증이 필요합니다.", ErrorType.UNAUTHENTICATED),
    INVALID_ACCESS_TOKEN("Access Token이 유효하지 않습니다.", ErrorType.UNAUTHENTICATED),
    FORBIDDEN("권한이 없습니다.", ErrorType.FORBIDDEN),
    NOT_FOUND("요청한 대상을 찾을 수 없습니다.", ErrorType.NOT_FOUND),
    INTERNAL_ERROR("일시적인 오류가 발생했습니다.", ErrorType.INTERNAL),
    ;

    override val code: String get() = name
}
