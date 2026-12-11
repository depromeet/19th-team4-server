package com.moun.app.domain.wish.error

import com.moun.app.support.error.ErrorCode
import com.moun.app.support.error.ErrorType

enum class WishErrorCode(
    override val message: String,
    override val type: ErrorType,
) : ErrorCode {
    WISH_ALREADY_EXISTS("이미 빌고 있는 소원이 있습니다.", ErrorType.CONFLICT),
    WISH_NOT_FOUND("빌고 있는 소원을 찾을 수 없습니다.", ErrorType.NOT_FOUND),
    ;

    override val code: String get() = name
}
