package com.moun.app.api.saju.calculation.llm

import com.moun.app.api.saju.calculation.error.SajuCalculationException
import com.moun.app.api.saju.calculation.llm.prompt.DailyFlowAnswer
import com.moun.app.api.saju.calculation.llm.prompt.DailyFlowPrompt
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.DailyFlowCalculator
import com.moun.app.domain.saju.calculation.port.DailyFlowReading
import com.moun.app.domain.saju.calculation.port.YearFlow
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.infra.ai.LlmTimeoutException
import com.moun.app.infra.ai.generate
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalDate

@Component
@ConditionalOnProperty(prefix = "saju.engine", name = ["daily"], havingValue = "llm", matchIfMissing = true)
class LlmDailyFlowCalculator(
    private val llmClient: LlmClient,
) : DailyFlowCalculator {
    override val engineId = "llm:v3"

    override fun calculate(pillars: FourPillars, date: LocalDate, dayPillar: Pillar, timeout: Duration): DailyFlowReading {
        val started = System.nanoTime()
        val user = DailyFlowPrompt.user(pillars, date, dayPillar)
        val remaining = timeout.minusNanos(System.nanoTime() - started)
        if (remaining <= Duration.ZERO) throw LlmTimeoutException(DailyFlowPrompt.PURPOSE, timeout)

        val answer: DailyFlowAnswer = llmClient.generate(
            LlmRequest(DailyFlowPrompt.PURPOSE, DailyFlowPrompt.SYSTEM, user, remaining),
        )
        val reading = answer.toReading()
        if (reading == null || reading.timeScores.values.any { it !in YearFlow.SCORE_RANGE } || !reading.text.isValid()) {
            throw SajuCalculationException(DailyFlowPrompt.PURPOSE, "시간대별 점수 또는 운세 문장")
        }
        if (Duration.ofNanos(System.nanoTime() - started) >= timeout) {
            throw LlmTimeoutException(DailyFlowPrompt.PURPOSE, timeout)
        }
        return reading
    }
}
