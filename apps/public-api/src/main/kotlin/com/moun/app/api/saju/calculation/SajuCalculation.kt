package com.moun.app.api.saju.calculation

import com.moun.app.api.saju.calculation.dto.DailyChart
import com.moun.app.api.saju.calculation.dto.SajuChart
import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.port.DailyFlow
import com.moun.app.domain.saju.calculation.port.DailyFlowCalculator
import com.moun.app.domain.saju.calculation.port.FlowScoreCalculator
import com.moun.app.domain.saju.calculation.port.PillarCalculator
import com.moun.app.domain.saju.calculation.rule.SajuTables
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalDate
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * 계산 포트를 불러 사주 분석과 오늘의 운세에 쓸 계산 값을 만든다.
 *
 * 포트 구현(LLM, 온톨로지)이 무엇이든 표로 정해지는 값(일간, 오행 개수, 부족한 기운)은 같은 코드로 구한다.
 * 음력 생일은 부르기 전에 양력으로 바꾼다.
 */
@Component
class SajuCalculation(
    private val pillarCalculator: PillarCalculator,
    private val flowScoreCalculator: FlowScoreCalculator,
    private val dailyFlowCalculator: DailyFlowCalculator,
) {

    fun chart(input: BirthInput, targetYear: Int): SajuChart {
        val pillars = pillarCalculator.calculate(input)

        // 두 해의 흐름은 서로 상관없어 동시에 구한다
        val (pastYear, thisYear) = Executors.newVirtualThreadPerTaskExecutor().use { executor ->
            val past = executor.submit(Callable { flowScoreCalculator.calculate(pillars, targetYear - 1) })
            val target = executor.submit(Callable { flowScoreCalculator.calculate(pillars, targetYear) })
            past.await() to target.await()
        }

        return SajuChart(
            pillars = pillars,
            dayMaster = pillars.dayMaster,
            fiveElements = SajuTables.fiveElements(pillars),
            lackingElement = SajuTables.lackingElement(pillars),
            pastYear = pastYear,
            targetYear = thisYear,
            engines = mapOf(
                "pillars" to pillarCalculator.engineId,
                "flow" to flowScoreCalculator.engineId,
            ),
        )
    }

    /** 일진은 달력으로 구하고, 시간대별 점수와 풀이를 구현에게 받아 합친다 */
    fun daily(pillars: FourPillars, date: LocalDate, timeout: Duration): DailyChart {
        val dayPillar = SajuTables.dayPillar(date)
        val reading = dailyFlowCalculator.calculate(pillars, date, dayPillar, timeout)
        return DailyChart(DailyFlow(date, dayPillar, reading.timeScores), reading.text, dailyFlowCalculator.engineId)
    }

    private fun <T> Future<T>.await(): T =
        try {
            get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
}
