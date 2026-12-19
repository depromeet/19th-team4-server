package com.moun.app.api.saju.analysis.dto

import com.moun.app.api.saju.calculation.dto.SajuChart
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.YearFlow
import com.moun.app.domain.saju.calculation.rule.SajuTables
import io.swagger.v3.oas.annotations.media.Schema

/**
 * 결과 화면의 분석 결과. 저장한 원문(엔진 응답이나 예전 LLM 결과)에서 조회할 때마다 다시 조립한다.
 *
 * @property calculation 계산 값
 * @property gem 원석. 엔진이 보류했으면 null이다
 * @property notices 결과 화면 알림. 서버만 내는 칸이다
 */
data class SajuAnalysisResult(
    val calculation: CalculationResult,
    @field:Schema(description = "원석. 정하지 못했으면 null이고 프론트는 고정 제목을 그린다", nullable = true)
    val gem: GemResult? = null,
    val cards: InterpretationCards? = null,
    val wishSuggestions: WishSuggestions? = null,
    @field:Schema(description = "결과 화면 알림. 보류 까닭, 시각 모름, 없음 알림이 대상 칸과 함께 실린다")
    val notices: List<ScreenNotice> = emptyList(),
)

/**
 * @property target 알림이 걸린 칸(예: `hero`, `calculation.fiveElements`, `on_hold`)
 * @property text 화면 글
 */
data class ScreenNotice(
    val target: String,
    val text: String,
)

/**
 * @property engines 계산마다 쓴 구현. 키는 `pillars`, `flow`
 * @property fiveElements 오행마다 글자 수. 시주가 없으면 여섯 글자로 센다
 * @property pastYear 지난 한 해(대상 연도 - 1)의 흐름
 * @property targetYear 대상 연도의 흐름
 */
data class CalculationResult(
    val engines: Map<String, String>,
    val pillars: PillarsResult,
    val dayMaster: HeavenlyStem,
    val fiveElements: Map<FiveElement, Int>,
    val lackingElement: FiveElement,
    val pastYear: YearFlowResult,
    val targetYear: YearFlowResult,
) {
    companion object {
        fun of(chart: SajuChart): CalculationResult = CalculationResult(
            engines = chart.engines,
            pillars = PillarsResult(
                year = PillarResult.of(chart.pillars.year),
                month = PillarResult.of(chart.pillars.month),
                day = PillarResult.of(chart.pillars.day),
                hour = chart.pillars.hour?.let(PillarResult::of),
            ),
            dayMaster = chart.dayMaster,
            fiveElements = chart.fiveElements,
            lackingElement = chart.lackingElement,
            pastYear = YearFlowResult.of(chart.pastYear),
            targetYear = YearFlowResult.of(chart.targetYear),
        )
    }
}

/** @property hour 출생 시각을 모르면 null */
data class PillarsResult(
    val year: PillarResult,
    val month: PillarResult,
    val day: PillarResult,
    val hour: PillarResult?,
)

data class PillarResult(
    val stem: HeavenlyStem,
    val branch: EarthlyBranch,
) {
    companion object {
        fun of(pillar: Pillar): PillarResult = PillarResult(pillar.stem, pillar.branch)
    }
}

/**
 * 한 해의 흐름.
 *
 * @property flowScore 지난해는 화면이 읽지 않아 엔진 결과에서 늘 null이다
 * @property monthlyScores 1월부터 12월까지의 흐름 점수(엔진 결과는 0–100 막대 높이)
 */
data class YearFlowResult(
    val year: Int,
    @field:Schema(nullable = true)
    val flowScore: Int?,
    val monthlyScores: List<Int>,
    val bestMonth: Int,
    val lowestMonth: Int,
    val ganji: PillarResult = PillarResult.of(SajuTables.yearPillar(year)),
    val quarterScores: List<Int> = monthlyScores.chunked(3).map { (it.average() + 0.5).toInt() },
    val bestPeriod: MonthPeriod = MonthPeriod.quarter(quarterScores.indexOf(quarterScores.max())),
    val lowestPeriod: MonthPeriod = MonthPeriod.quarter(quarterScores.indexOf(quarterScores.min())),
) {
    companion object {
        fun of(flow: YearFlow): YearFlowResult =
            YearFlowResult(flow.year, flow.flowScore, flow.monthlyScores, flow.bestMonth, flow.lowestMonth)
    }
}


data class MonthPeriod(val startMonth: Int, val endMonth: Int) {
    companion object {
        fun quarter(index: Int): MonthPeriod = MonthPeriod(index * 3 + 1, index * 3 + 3)
    }
}
