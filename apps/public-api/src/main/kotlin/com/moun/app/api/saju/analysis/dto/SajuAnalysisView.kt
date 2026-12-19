package com.moun.app.api.saju.analysis.dto

import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.domain.saju.entity.ResultFormat

/**
 * 사주 분석 하나의 지금 상태.
 *
 * @property resultFormat 끝났을 때만 있다. [result]의 모양이다
 * @property result 끝났을 때만 있다. 형식과 상관없이 결과 화면 모양이다
 */
data class SajuAnalysisView(
    val requestKey: String,
    val status: AnalysisStatus,
    val resultFormat: ResultFormat?,
    val result: SajuAnalysisResult?,
)
