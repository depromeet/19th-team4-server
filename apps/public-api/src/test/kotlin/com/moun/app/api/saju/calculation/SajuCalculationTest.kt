package com.moun.app.api.saju.calculation

import com.moun.app.api.saju.calculation.error.SajuCalculationException
import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.DailyFlowCalculator
import com.moun.app.domain.saju.calculation.port.DailyFlowReading
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import com.moun.app.domain.saju.calculation.port.FlowScoreCalculator
import com.moun.app.domain.saju.calculation.port.PillarCalculator
import com.moun.app.domain.saju.calculation.port.YearFlow
import com.moun.app.domain.saju.calculation.rule.SajuTables
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.time.LocalDate
import kotlin.test.assertEquals

class SajuCalculationTest {

    private val pillars = FourPillars(Pillar.parse("임신"), Pillar.parse("정미"), Pillar.parse("정유"), Pillar.parse("경자"))
    private val input = BirthInput(LocalDate.of(1992, 7, 20), null)

    private val pillarCalculator = object : PillarCalculator {
        override val engineId = "fake-pillars:v1"
        override fun calculate(input: BirthInput) = pillars
    }

    private val flowCalculator = object : FlowScoreCalculator {
        override val engineId = "fake-flow:v1"
        override fun calculate(pillars: FourPillars, year: Int) = YearFlow(year, year % 100, List(12) { it * 5 })
    }

    private val timeout = Duration.ofSeconds(15)
    private val reading = DailyFlowReading(
        mapOf("아침" to 50),
        DailyFortuneText("차분한 하루", "정리하기", "천천히 정리해 보세요.", "정리", "서두르기", "책", "초록", "동쪽"),
    )

    private val dailyCalculator = object : DailyFlowCalculator {
        override val engineId = "fake-daily:v1"
        override fun calculate(pillars: FourPillars, date: LocalDate, dayPillar: Pillar, timeout: Duration) = reading
    }

    private val calculation = SajuCalculation(pillarCalculator, flowCalculator, dailyCalculator)

    @Test
    fun `기둥, 표로 구한 값, 두 해의 흐름, 쓴 구현을 묶는다`() {
        val chart = calculation.chart(input, targetYear = 2027)

        assertEquals(pillars, chart.pillars)
        assertEquals(HeavenlyStem.JEONG, chart.dayMaster)
        assertEquals(SajuTables.fiveElements(pillars), chart.fiveElements)
        assertEquals(FiveElement.WOOD, chart.lackingElement)
        assertEquals(2026, chart.pastYear.year)
        assertEquals(2027, chart.targetYear.year)
        assertEquals(mapOf("pillars" to "fake-pillars:v1", "flow" to "fake-flow:v1"), chart.engines)
    }

    @Test
    fun `흐름 계산이 실패하면 원래 예외를 그대로 던진다`() {
        val failing = object : FlowScoreCalculator {
            override val engineId = "fake-flow:v1"
            override fun calculate(pillars: FourPillars, year: Int): YearFlow = throw SajuCalculationException("saju.flow", "점수 범위")
        }

        assertThrows<SajuCalculationException> { SajuCalculation(pillarCalculator, failing, dailyCalculator).chart(input, 2027) }
    }

    @Test
    fun `하루의 흐름과 쓴 구현을 묶는다`() {
        val date = LocalDate.of(2027, 3, 1)

        val daily = calculation.daily(pillars, date, timeout)

        assertEquals(SajuTables.dayPillar(date), daily.flow.dayPillar)
        assertEquals(mapOf("아침" to 50), daily.flow.timeScores)
        assertEquals(reading.text, daily.text)
        assertEquals("fake-daily:v1", daily.engine)
    }

    @Test
    fun `하루 흐름 구현에 달력으로 구한 일진을 넘긴다`() {
        val date = LocalDate.of(2027, 3, 1)
        var received: Pillar? = null
        val recording = object : DailyFlowCalculator {
            override val engineId = "fake-daily:v1"
            override fun calculate(pillars: FourPillars, date: LocalDate, dayPillar: Pillar, timeout: Duration): DailyFlowReading {
                received = dayPillar
                return reading
            }
        }

        SajuCalculation(pillarCalculator, flowCalculator, recording).daily(pillars, date, timeout)

        assertEquals(SajuTables.dayPillar(date), received)
    }
}
