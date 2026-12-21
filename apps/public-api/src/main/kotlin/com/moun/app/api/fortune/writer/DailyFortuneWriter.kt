package com.moun.app.api.fortune.writer

import com.moun.app.api.saju.calculation.llm.Answer
import com.moun.app.api.saju.calculation.llm.withOneRetry
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.infra.ai.generate
import org.springframework.stereotype.Component
import java.time.Duration

/** LLM에게 엔진 재료로 오늘의 운세 글을 받는다. 쓸 수 없는 답이면 한 번 다시 묻는다 */
@Component
class DailyFortuneWriter(
    private val llmClient: LlmClient,
) {
    /** @param timeout LLM을 부르는 데 쓸 수 있는 시간. 다시 묻는 시간까지 이 안에 끝낸다 */
    fun write(materials: List<EngineToday.Material>, timeout: Duration): GeneratedFortuneText {
        val user = DailyFortunePrompt.user(materials)
        return withOneRetry(DailyFortunePrompt.PURPOSE, timeout) { remaining ->
            val draft = llmClient.generate<DailyFortuneDraft>(
                LlmRequest(
                    purpose = DailyFortunePrompt.PURPOSE,
                    system = DailyFortunePrompt.SYSTEM,
                    user = user,
                    timeout = remaining,
                ),
            )
            val text = draft.trimmed()
            if (text.isValid()) Answer.Valid(text) else Answer.Invalid("조언 길이")
        }
    }
}
