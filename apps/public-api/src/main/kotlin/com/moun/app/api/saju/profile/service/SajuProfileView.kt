package com.moun.app.api.saju.profile.service

import com.moun.app.api.saju.analysis.dto.CalculationResult
import com.moun.app.api.saju.analysis.dto.SajuAnalysisResult
import com.moun.app.api.saju.analysis.service.StoredAnalysisResult
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.entity.ResultFormat
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInputSnapshot

/**
 * 회원의 지금 사주 정보(현재 분석의 입력과 결과). 응답으로 그대로 내지 않는다.
 *
 * @property stored 저장한 결과. 형식은 현재 분석이 만들어진 경로를 따른다
 */
data class SajuProfileView(
    val memberId: Long,
    val requestKey: String,
    val input: SajuInputSnapshot,
    val concernCategory: ConcernCategory?,
    val stored: StoredAnalysisResult,
) {
    val name: String get() = input.name
    val gender: Gender get() = input.gender
    val birthDate: String get() = input.birthDate
    val calendarType: CalendarType get() = input.calendarType
    val leapMonth: Boolean get() = input.leapMonth
    val birthTime: String? get() = input.birthTime
    val resultFormat: ResultFormat get() = stored.format

    /** 소원과 돌의 기운. LLM_V1은 부족한 기운, ENGINE_V2는 엔진 주춧돌 기운이고 엔진이 보류했으면 null이다 */
    val foundationElement: FiveElement? get() = stored.foundationElement

    /** 결과 화면. 호칭을 채워 한 번만 짠다 */
    val result: SajuAnalysisResult by lazy { stored.screen(input.name) }

    val calculation: CalculationResult get() = result.calculation
    val gemstoneName: String? get() = result.gem?.title
    val gemstoneSummary: String? get() = result.gem?.summary

    override fun toString(): String = "SajuProfileView(memberId=$memberId, resultFormat=$resultFormat)"
}
