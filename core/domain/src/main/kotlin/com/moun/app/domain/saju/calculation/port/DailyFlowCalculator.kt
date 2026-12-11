package com.moun.app.domain.saju.calculation.port

import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import java.time.LocalDate

/**
 * 사주팔자로 하루의 시간대별 흐름 점수를 구한다.
 *
 * 일진은 달력으로 정해지는 값이라 구현이 정하지 않는다. 받아서 계산에만 쓰고 돌려주지 않으므로,
 * 어떤 구현이 와도 [DailyFlow.dayPillar]에 틀린 일진이 들어갈 수 없다.
 */
interface DailyFlowCalculator {
    /** 어떤 구현과 버전으로 계산했는지. 결과와 함께 저장한다. 예: `llm:v1` */
    val engineId: String

    /**
     * @param dayPillar 그날의 일진. 달력으로 구한 값(`SajuTables.dayPillar`)을 넘긴다.
     * @return 시간대 이름 → 흐름 점수(0~100)
     */
    fun calculate(pillars: FourPillars, date: LocalDate, dayPillar: Pillar): Map<String, Int>
}
