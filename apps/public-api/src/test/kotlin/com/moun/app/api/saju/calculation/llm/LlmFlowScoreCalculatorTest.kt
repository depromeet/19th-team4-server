package com.moun.app.api.saju.calculation.llm

import com.moun.app.api.saju.calculation.error.SajuCalculationException
import com.moun.app.api.saju.calculation.config.SajuCalculationProperties
import com.moun.app.api.saju.calculation.llm.prompt.FlowAnswer
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertContains
import kotlin.test.assertEquals

class LlmFlowScoreCalculatorTest {

    private val pillars = FourPillars(Pillar.parse("임신"), Pillar.parse("정미"), Pillar.parse("정유"), null)
    private val scores = listOf(40, 45, 50, 55, 65, 90, 60, 55, 50, 30, 45, 50)

    private fun calculator(llm: FakeLlmClient) = LlmFlowScoreCalculator(llm, SajuCalculationProperties())

    @Test
    fun `흐름 점수와 월별 점수를 받아 한 해의 흐름을 만든다`() {
        val llm = FakeLlmClient(FlowAnswer(82, scores))

        val flow = calculator(llm).calculate(pillars, 2027)

        assertEquals(2027, flow.year)
        assertEquals(82, flow.flowScore)
        assertEquals(6, flow.bestMonth)
        assertEquals(10, flow.lowestMonth)
    }

    @Test
    fun `프롬프트에 사주팔자와 그해 세운을 넣는다`() {
        val llm = FakeLlmClient(FlowAnswer(82, scores))
        calculator(llm).calculate(pillars, 2027)

        val user = llm.requests.single().user
        assertContains(user, "연주 임신, 월주 정미, 일주 정유, 시주 모름")
        assertContains(user, "오행 개수: 목 0, 화 2, 토 1, 금 2, 수 1")
        assertContains(user, "2027년 (세운 정미)")
    }

    @Test
    fun `월별 점수가 12개가 아니거나 범위를 넘으면 한 번 다시 부르고, 또 틀리면 실패한다`() {
        assertEquals(82, calculator(FakeLlmClient(FlowAnswer(82, scores.take(11)), FlowAnswer(82, scores))).calculate(pillars, 2027).flowScore)

        assertThrows<SajuCalculationException> {
            calculator(FakeLlmClient(FlowAnswer(120, scores), FlowAnswer(82, scores + 50))).calculate(pillars, 2027)
        }
    }
}
