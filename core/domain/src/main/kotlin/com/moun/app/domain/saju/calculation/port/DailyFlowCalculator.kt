package com.moun.app.domain.saju.calculation.port

import com.moun.app.domain.saju.calculation.ganji.FourPillars
import java.time.LocalDate

/** 사주팔자로 하루의 흐름을 구한다. */
interface DailyFlowCalculator {
    /** 어떤 구현과 버전으로 계산했는지. 결과와 함께 저장한다. 예: `llm:v1` */
    val engineId: String

    fun calculate(pillars: FourPillars, date: LocalDate): DailyFlow
}
