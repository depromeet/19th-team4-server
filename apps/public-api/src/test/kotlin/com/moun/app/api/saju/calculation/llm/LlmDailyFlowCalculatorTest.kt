package com.moun.app.api.saju.calculation.llm

import com.moun.app.api.saju.calculation.error.SajuCalculationException
import com.moun.app.api.saju.calculation.llm.prompt.DailyFlowAnswer
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.rule.SajuTables
import com.moun.app.infra.ai.LlmTimeoutException
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.time.LocalDate
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LlmDailyFlowCalculatorTest {
    private val pillars = FourPillars(Pillar.parse("임신"), Pillar.parse("정미"), Pillar.parse("정유"), null)
    private val date = LocalDate.of(2027, 3, 1)
    private val dayPillar = SajuTables.dayPillar(date)
    private val timeout = Duration.ofSeconds(15)

    @Test
    fun `일진과 사주를 넣고 한 번의 호출로 점수와 풀이를 받는다`() {
        val llm = FakeLlmClient(dailyFlowAnswer())
        val reading = LlmDailyFlowCalculator(llm).calculate(pillars, date, dayPillar, timeout)

        assertEquals(mapOf("새벽" to 45, "아침" to 70, "오전" to 65, "낮" to 55, "저녁" to 80, "밤" to 40), reading.timeScores)
        assertEquals("차분한 하루", reading.text.headline)
        val request = llm.requests.single()
        assertContains(request.user, "일진 $dayPillar")
        assertContains(request.user, "일주 정유")
        assertTrue(request.timeout > Duration.ZERO && request.timeout <= timeout)
    }

    @Test
    fun `누락된 점수나 범위를 넘는 점수와 빈 운세는 실패한다`() {
        val valid = dailyFlowAnswer()
        for (answer in listOf(valid.copy(dawn = null), valid.copy(lateMorning = null), valid.copy(night = 101), valid.copy(headline = " "))) {
            val llm = FakeLlmClient(answer)
            assertThrows<SajuCalculationException> {
                LlmDailyFlowCalculator(llm).calculate(pillars, date, dayPillar, timeout)
            }
            assertEquals(1, llm.requests.size)
        }
    }

    @Test
    fun `생성 제한 시간이 없으면 LLM을 호출하지 않는다`() {
        val llm = FakeLlmClient()
        assertThrows<LlmTimeoutException> {
            LlmDailyFlowCalculator(llm).calculate(pillars, date, dayPillar, Duration.ZERO)
        }
        assertTrue(llm.requests.isEmpty())
    }
}

internal fun dailyFlowAnswer(headline: String = "차분한 하루") = DailyFlowAnswer(
    dawn = 45,
    earlyMorning = 70,
    lateMorning = 65,
    daytime = 55,
    evening = 80,
    night = 40,
    headline = headline,
    adviceTitle = "정리하기",
    adviceBody = "천천히 정리해 보세요.",
    goodPoint = "정리",
    cautionPoint = "서두르기",
    luckyItem = "책",
    luckyColor = "초록",
    luckyDirection = "동쪽",
)
