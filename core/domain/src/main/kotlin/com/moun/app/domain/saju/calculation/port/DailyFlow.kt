package com.moun.app.domain.saju.calculation.port

import com.moun.app.domain.saju.calculation.ganji.Pillar
import java.time.LocalDate

/**
 * 하루의 흐름. 오늘의 운세에 쓴다.
 *
 * 일진은 달력으로 구하고 시간대별 점수를 [DailyFlowCalculator]로 구해 합친다.
 *
 * @property dayPillar 그날의 일진. `SajuTables.dayPillar`(달력으로 구한 일주)로 채운다.
 * @property timeScores 시간대 이름 → 흐름 점수(0~100). [DailyFlowCalculator]가 구한다.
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
