package com.moun.app.domain.saju.error

import com.moun.app.support.error.ErrorCode
import com.moun.app.support.error.ErrorType

enum class SajuErrorCode(
    override val message: String,
    override val type: ErrorType,
) : ErrorCode {
    SAJU_ANALYSIS_NOT_FOUND("사주 분석을 찾을 수 없습니다.", ErrorType.NOT_FOUND),
    SAJU_ANALYSIS_NOT_COMPLETED("사주 분석이 완료되지 않았습니다.", ErrorType.CONFLICT),
    SAJU_ANALYSIS_ALREADY_CLAIMED("이미 가져간 사주 분석입니다.", ErrorType.CONFLICT),
    SAJU_PROFILE_ALREADY_EXISTS("이미 사주 정보가 있습니다.", ErrorType.CONFLICT),
    SAJU_PROFILE_NOT_FOUND("사주 정보를 찾을 수 없습니다.", ErrorType.NOT_FOUND),
    ;

    override val code: String get() = name
}
