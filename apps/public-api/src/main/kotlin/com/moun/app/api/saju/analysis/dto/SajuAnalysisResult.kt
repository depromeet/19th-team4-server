package com.moun.app.api.saju.analysis.dto

import com.moun.app.api.saju.calculation.dto.SajuChart
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.YearFlow
import com.moun.app.domain.saju.calculation.rule.SajuTables

/**
 * `saju_analysis.result`에 저장하는 분석 결과. 한 번 저장하면 다시 계산하지 않는다.
 *
 * @property calculation 계산 값. 풀이 문장은 이 값을 넣어 만든다
 */
data class SajuAnalysisResult(
    val calculation: CalculationResult,
    val gem: GemResult? = null,
    val cards: InterpretationCards? = null,
    val wishSuggestions: WishSuggestions? = null,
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
 * 가장 좋은 달과 낮은 달도 함께 저장한다. 고르는 규칙이 나중에 바뀌어도 이미 보여 준 결과는 그대로여야 한다.
 *
 * @property monthlyScores 1월부터 12월까지의 흐름 점수
 */
data class YearFlowResult(
    val year: Int,
    val flowScore: Int,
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
