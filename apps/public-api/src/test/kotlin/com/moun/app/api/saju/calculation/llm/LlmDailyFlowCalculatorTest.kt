package com.moun.app.api.saju.calculation.llm

import com.moun.app.api.saju.calculation.error.SajuCalculationException
import com.moun.app.api.saju.calculation.config.SajuCalculationProperties
import com.moun.app.api.saju.calculation.llm.prompt.DailyFlowPrompt
import com.moun.app.api.saju.calculation.llm.prompt.TimeScoresAnswer
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.rule.SajuTables
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate
import kotlin.test.assertContains
import kotlin.test.assertEquals

class LlmDailyFlowCalculatorTest {

    private val pillars = FourPillars(Pillar.parse("임신"), Pillar.parse("정미"), Pillar.parse("정유"), Pillar.parse("경자"))
    private val date = LocalDate.of(2027, 3, 1)
    private val dayPillar = SajuTables.dayPillar(date)

    private fun calculator(llm: FakeLlmClient) = LlmDailyFlowCalculator(llm, SajuCalculationProperties())

    @Test
    fun `받은 일진을 프롬프트에 넣고 시간대별 점수는 LLM 답을 쓴다`() {
        val llm = FakeLlmClient(TimeScoresAnswer(70, 55, 80, 40))

        val scores = calculator(llm).calculate(pillars, date, dayPillar)

        assertEquals(mapOf("아침" to 70, "낮" to 55, "저녁" to 80, "밤" to 40), scores)
        assertEquals(DailyFlowPrompt.TIME_SLOTS, scores.keys.toList())
        assertContains(llm.requests.single().user, "일진 $dayPillar")
    }

    @Test
    fun `점수가 범위를 넘으면 한 번 다시 부르고, 또 넘으면 실패한다`() {
        assertEquals(70, calculator(FakeLlmClient(TimeScoresAnswer(170, 55, 80, 40), TimeScoresAnswer(70, 55, 80, 40))).calculate(pillars, date, dayPillar)["아침"])

        assertThrows<SajuCalculationException> {
            calculator(FakeLlmClient(TimeScoresAnswer(-1, 55, 80, 40), TimeScoresAnswer(70, 55, 80, 101))).calculate(pillars, date, dayPillar)
        }
    }
}
