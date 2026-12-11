package com.moun.app.api.saju.profile.service

import com.moun.app.api.saju.analysis.dto.CalculationResult
import com.moun.app.api.saju.analysis.dto.SajuAnalysisResult
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender

data class SajuProfileView(
    val memberId: Long,
    val requestKey: String,
    val name: String,
    val gender: Gender,
    val birthDate: String,
    val calendarType: CalendarType,
    val leapMonth: Boolean,
    val birthTime: String?,
    val concernCategory: ConcernCategory?,
    val result: SajuAnalysisResult,
) {
    val calculation: CalculationResult get() = result.calculation
    val gemstoneName: String? get() = result.gem?.title
    val gemstoneSummary: String? get() = result.gem?.summary

    override fun toString(): String = "SajuProfileView(memberId=$memberId)"
}
