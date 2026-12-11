package com.moun.app.api.saju.analysis.dto

import com.moun.app.domain.saju.entity.AnalysisStatus

/**
 * 사주 분석 하나의 지금 상태.
 *
 * @property result 끝났을 때만 있다
 */
data class SajuAnalysisView(
    val requestKey: String,
    val status: AnalysisStatus,
    val result: SajuAnalysisResult?,
)
