package com.moun.app.domain.fortune.error

import com.moun.app.support.error.ErrorCode
import com.moun.app.support.error.ErrorType

enum class FortuneErrorCode(
    override val message: String,
    override val type: ErrorType,
) : ErrorCode {
    FORTUNE_NOT_READY("오늘의 운세를 아직 준비하지 못했습니다. 잠시 뒤 다시 시도해 주세요.", ErrorType.UNAVAILABLE),
    ;

    override val code: String get() = name
}
