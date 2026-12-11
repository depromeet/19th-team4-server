package com.moun.app.domain.stone.error

import com.moun.app.support.error.ErrorCode
import com.moun.app.support.error.ErrorType

enum class StoneErrorCode(
    override val message: String,
    override val type: ErrorType,
) : ErrorCode {
    STONE_NOT_FOUND("돌을 찾을 수 없습니다.", ErrorType.NOT_FOUND),
    ;

    override val code: String get() = name
}
