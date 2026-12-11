package com.moun.app.api.saju.calculation.llm

import com.moun.app.api.saju.calculation.config.SajuCalculationProperties
import com.moun.app.api.saju.calculation.llm.prompt.DailyFlowPrompt
import com.moun.app.api.saju.calculation.llm.prompt.TimeScoresAnswer
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.port.DailyFlowCalculator
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.YearFlow
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.infra.ai.generate
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component
import java.time.LocalDate

/**
 * 하루의 시간대별 흐름 점수를 LLM으로 구한다. 일진은 받은 값을 프롬프트에만 쓴다.
 */
@Component
@ConditionalOnProperty(prefix = "saju.engine", name = ["daily"], havingValue = "llm", matchIfMissing = true)
class LlmDailyFlowCalculator(
    private val llmClient: LlmClient,
    private val properties: SajuCalculationProperties,
) : DailyFlowCalculator {

    override val engineId = "llm:v1"

    override fun calculate(pillars: FourPillars, date: LocalDate, dayPillar: Pillar): Map<String, Int> {
        val user = DailyFlowPrompt.user(pillars, date, dayPillar)
        return withOneRetry(DailyFlowPrompt.PURPOSE, properties.timeout) { remaining ->
            val answer: TimeScoresAnswer = llmClient.generate(LlmRequest(DailyFlowPrompt.PURPOSE, DailyFlowPrompt.SYSTEM, user, remaining))
            val scores = answer.toTimeScores()
            if (scores.values.all { it in YearFlow.SCORE_RANGE }) Answer.Valid(scores) else Answer.Invalid("점수 범위")
        }
    }
}
