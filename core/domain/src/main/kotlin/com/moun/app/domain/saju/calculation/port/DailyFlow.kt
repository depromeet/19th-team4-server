package com.moun.app.domain.saju.calculation.port

import com.moun.app.domain.saju.calculation.ganji.Pillar
import java.time.LocalDate

/**
 * 하루의 흐름. 오늘의 운세에 쓴다.
 *
 * @property dayPillar 그날의 일진. 구현과 상관없이 `SajuTables.dayPillar`(달력으로 구한 일주)와 같아야 한다.
 * @property timeScores 시간대 이름 → 흐름 점수(0~100)
 */
data class DailyFlow(
    val date: LocalDate,
    val dayPillar: Pillar,
    val timeScores: Map<String, Int>,
) {
    init {
        require(timeScores.values.all { it in YearFlow.SCORE_RANGE }) { "시간대별 점수는 0~100입니다: $timeScores" }
    }
}
