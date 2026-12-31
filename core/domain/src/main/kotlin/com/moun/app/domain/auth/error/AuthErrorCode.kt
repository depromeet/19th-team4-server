package com.moun.app.domain.auth.error

import com.moun.app.support.error.ErrorCode
import com.moun.app.support.error.ErrorType

enum class AuthErrorCode(
    override val message: String,
    override val type: ErrorType,
) : ErrorCode {
    AUTH_SOCIAL_LOGIN_FAILED("소셜 로그인에 실패했습니다.", ErrorType.UNAUTHENTICATED),
    AUTH_REFRESH_TOKEN_INVALID("Refresh Token이 유효하지 않습니다.", ErrorType.UNAUTHENTICATED),
    AUTH_SOCIAL_CODE_REJECTED("소셜 계정을 확인하지 못했습니다. 소셜 로그인을 다시 해 주세요.", ErrorType.INVALID_INPUT),
    AUTH_SOCIAL_ACCOUNT_MISMATCH("가입한 소셜 계정과 다른 계정입니다.", ErrorType.FORBIDDEN),
    AUTH_SOCIAL_UNLINK_FAILED("소셜 계정 연결을 해제하지 못했습니다. 잠시 뒤 다시 시도해 주세요.", ErrorType.UNAVAILABLE),
    ;

    override val code: String get() = name
}
