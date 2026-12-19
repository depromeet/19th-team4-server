package com.moun.app.api.saju.profile.dto

import com.moun.app.api.saju.analysis.dto.CalculationResult
import com.moun.app.api.saju.analysis.dto.SajuAnalysisResult
import com.moun.app.api.saju.profile.service.SajuProfileView
import com.moun.app.domain.saju.entity.ResultFormat
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import io.swagger.v3.oas.annotations.media.Schema

data class SajuProfileResponse(
    val memberId: Long,
    val requestKey: String,
    val name: String,
    val gender: Gender,
    val birthDate: String,
    val calendarType: CalendarType,
    val leapMonth: Boolean,
    val birthTime: String?,
    @field:Schema(nullable = true)
    val concernCategory: ConcernCategory?,
    @field:Schema(description = "원석 이름. result.gem.title과 같다", nullable = true)
    val gemstoneName: String?,
    @field:Schema(description = "원석 한 줄 요약. result.gem.summary와 같다", nullable = true)
    val gemstoneSummary: String?,
    @field:Schema(description = "result.calculation과 같은 값")
    val calculation: CalculationResult,
    @field:Schema(description = "결과를 만든 경로(LLM_V1, ENGINE_V2). 서버만 내는 칸이고 result의 모양은 같다")
    val resultFormat: ResultFormat,
    val result: SajuAnalysisResult,
) {
    companion object {
        fun of(profile: SajuProfileView): SajuProfileResponse = SajuProfileResponse(
            memberId = profile.memberId,
            requestKey = profile.requestKey,
            name = profile.name,
            gender = profile.gender,
            birthDate = profile.birthDate,
            calendarType = profile.calendarType,
            leapMonth = profile.leapMonth,
            birthTime = profile.birthTime,
            concernCategory = profile.concernCategory,
            gemstoneName = profile.gemstoneName,
            gemstoneSummary = profile.gemstoneSummary,
            calculation = profile.calculation,
            resultFormat = profile.resultFormat,
            result = profile.result,
        )
    }
}
