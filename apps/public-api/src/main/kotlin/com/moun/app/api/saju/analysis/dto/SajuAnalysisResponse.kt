package com.moun.app.api.saju.analysis.dto

import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.domain.saju.entity.ResultFormat
import io.swagger.v3.oas.annotations.media.Schema

/**
 * 천간, 지지, 오행, 고민 분야는 코드(enum 이름)로 준다. 화면에 보일 한글 문구는 프론트가 가진다.
 */
data class SajuAnalysisResponse(
    val requestKey: String,
    @field:Schema(description = "PENDING이면 1~2초 뒤 다시 조회한다. FAILED면 같은 requestKey로 다시 요청한다")
    val status: AnalysisStatus,
    @field:Schema(
        description = "결과를 만든 경로(LLM_V1, ENGINE_V2). COMPLETED일 때만 있다. 서버만 내는 칸이고 result의 모양은 같다",
        nullable = true,
    )
    val resultFormat: ResultFormat?,
    @field:Schema(description = "COMPLETED일 때만 있다", nullable = true)
    val result: SajuAnalysisResult?,
) {
    companion object {
        fun of(view: SajuAnalysisView): SajuAnalysisResponse =
            SajuAnalysisResponse(view.requestKey, view.status, view.resultFormat, view.result)
    }
}
