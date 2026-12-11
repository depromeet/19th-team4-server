package com.moun.app.domain.saju.error

import com.moun.app.support.error.ErrorCode
import com.moun.app.support.error.ErrorType

enum class SajuErrorCode(
    override val message: String,
    override val type: ErrorType,
) : ErrorCode {
    SAJU_ANALYSIS_NOT_FOUND("사주 분석을 찾을 수 없습니다.", ErrorType.NOT_FOUND),
    ;

    override val code: String get() = name
}
