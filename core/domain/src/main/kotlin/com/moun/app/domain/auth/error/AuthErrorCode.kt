package com.moun.app.domain.auth.error

import com.moun.app.support.error.ErrorCode
import com.moun.app.support.error.ErrorType

enum class AuthErrorCode(
    override val message: String,
    override val type: ErrorType,
) : ErrorCode {
    AUTH_SOCIAL_LOGIN_FAILED("소셜 로그인에 실패했습니다.", ErrorType.UNAUTHENTICATED),
    AUTH_REFRESH_TOKEN_INVALID("Refresh Token이 유효하지 않습니다.", ErrorType.UNAUTHENTICATED),
    ;

    override val code: String get() = name
}
