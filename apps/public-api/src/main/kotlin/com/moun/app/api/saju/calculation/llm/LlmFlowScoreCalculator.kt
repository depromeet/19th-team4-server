package com.moun.app.api.saju.calculation.llm

import com.moun.app.api.saju.calculation.config.SajuCalculationProperties
import com.moun.app.api.saju.calculation.llm.prompt.FlowAnswer
import com.moun.app.api.saju.calculation.llm.prompt.FlowPrompt
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.port.FlowScoreCalculator
import com.moun.app.domain.saju.calculation.port.YearFlow
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.infra.ai.generate
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

/**
 * LLM으로 한 해의 흐름 점수와 월별 점수를 구한다. 가장 좋은 달과 가장 낮은 달은 [YearFlow]가 월별 점수에서 구한다.
 */
@Component
@ConditionalOnProperty(prefix = "saju.engine", name = ["flow"], havingValue = "llm", matchIfMissing = true)
class LlmFlowScoreCalculator(
    private val llmClient: LlmClient,
    private val properties: SajuCalculationProperties,
) : FlowScoreCalculator {

    override val engineId = "llm:v1"

    override fun calculate(pillars: FourPillars, year: Int): YearFlow {
        val user = FlowPrompt.user(pillars, year)
        return withOneRetry(FlowPrompt.PURPOSE, properties.timeout) { remaining ->
            val answer: FlowAnswer = llmClient.generate(LlmRequest(FlowPrompt.PURPOSE, FlowPrompt.SYSTEM, user, remaining))
            runCatching { YearFlow(year, answer.flowScore, answer.monthlyScores) }
                .fold({ Answer.Valid(it) }, { Answer.Invalid("점수 범위") })
        }
    }
}
