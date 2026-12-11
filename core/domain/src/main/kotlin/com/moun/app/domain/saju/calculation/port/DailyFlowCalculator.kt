package com.moun.app.domain.saju.calculation.port

import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import java.time.Duration
import java.time.LocalDate

interface DailyFlowCalculator {
    /** 결과와 함께 저장하는 구현 버전 */
    val engineId: String

    /** 일진은 호출자가 달력으로 구한다. */
    fun calculate(pillars: FourPillars, date: LocalDate, dayPillar: Pillar, timeout: Duration): DailyFlowReading
}

data class DailyFlowReading(
    val timeScores: Map<String, Int>,
    val text: DailyFortuneText,
)
