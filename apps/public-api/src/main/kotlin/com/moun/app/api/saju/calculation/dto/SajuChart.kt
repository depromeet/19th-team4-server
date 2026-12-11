package com.moun.app.api.saju.calculation.dto

import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.calculation.port.DailyFlow
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import com.moun.app.domain.saju.calculation.port.YearFlow

/**
 * 사주 분석에 쓰는 계산 값. 풀이 문장은 이 값을 넣어 만든다.
 *
 * @property dayMaster 일간
 * @property fiveElements 오행마다 글자 수. 시주가 없으면 여섯 글자로 센다
 * @property pastYear 지난 한 해(대상 연도 - 1)의 흐름
 * @property targetYear 대상 연도의 흐름
 * @property engines 계산마다 쓴 구현. 키는 `pillars`, `flow`
 */
data class SajuChart(
    val pillars: FourPillars,
    val dayMaster: HeavenlyStem,
    val fiveElements: Map<FiveElement, Int>,
    val lackingElement: FiveElement,
    val pastYear: YearFlow,
    val targetYear: YearFlow,
    val engines: Map<String, String>,
)

/**
 * 오늘의 운세에 쓰는 계산 값.
 *
 * @property engine 하루의 흐름을 구한 구현
 */
data class DailyChart(
    val flow: DailyFlow,
    val text: DailyFortuneText,
    val engine: String,
)
