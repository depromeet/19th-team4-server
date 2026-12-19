package com.moun.app.api.fortune.writer

import com.moun.app.api.fortune.generatedtext.GeneratedTextChecker
import com.moun.app.api.fortune.generatedtext.GeneratedTextRejection.Reason
import com.moun.app.api.saju.calculation.llm.Answer
import com.moun.app.api.saju.calculation.llm.withRetries
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.infra.ai.generate
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * LLM에게 엔진 재료로 오늘의 운세 글을 받는다.
 *
 * 네 조각은 하나씩 글 검사([GeneratedTextChecker])를 거친다. 떨어진 조각이 있으면 그 조각만 까닭과 함께 다시 묻고,
 * 지난 조각과 합친다. 대신 넣는 글은 없다. LLM은 한 번 쓸 때 모두 [MAX_CALLS]번까지 부르고, 그 안에 네 조각이
 * 모두 지나지 않으면 실패한다. 떨어진 글은 로그에 남기지 않고 조각 이름, 까닭, 글자 수만 남긴다.
 */
@Component
class DailyFortuneWriter(
    private val llmClient: LlmClient,
    private val prompt: DailyFortunePrompt,
    private val checker: GeneratedTextChecker,
) {
    /**
     * 네 조각을 받는다. 첫 호출은 네 조각을 모두 묻고, 다음 호출부터는 아직 지나지 않은 조각만 다시 쓸 조각 블록과 함께 묻는다.
     * 응답 형식이 틀려 읽지 못한 호출도 한 번으로 세고, 그때는 앞 호출과 같은 조각을 다시 묻는다.
     * 다시 쓴 답이 비어 있으면 블록에는 앞의 까닭과 글을 그대로 싣는다(「비어 있었다」만으로는 무엇을 고칠지 알 수 없다).
     *
     * @param timeout LLM을 부르는 데 쓸 수 있는 시간. 다시 묻는 시간까지 이 안에 끝낸다
     */
    fun write(materials: List<EngineToday.Material>, concern: ConcernCategory, timeout: Duration): GeneratedFortuneText {
        val user = prompt.user(materials, concern)
        var passed = emptyMap<DailyFortunePiece, String>()
        var toRewrite = emptyList<RejectedPiece>()
        return withRetries(DailyFortunePrompt.PURPOSE, timeout, MAX_CALLS) { remaining ->
            val pending = DailyFortunePiece.entries.filterNot { it in passed }
            val message = if (toRewrite.isEmpty()) user else user + "\n\n" + prompt.retryNote(toRewrite)
            val draft = llmClient.generate<DailyFortuneDraft>(
                LlmRequest(
                    purpose = DailyFortunePrompt.PURPOSE,
                    system = prompt.system(),
                    user = message,
                    timeout = remaining,
                ),
            )
            val received = pending.associateWith { draft.text(it).trim() }
            val rejected = received.mapNotNull { (piece, text) ->
                checker.check(text, piece.rule)?.let { RejectedPiece(piece, it, text) }
            }
            passed += received - rejected.map { it.piece }.toSet()
            toRewrite = rejected.map { now ->
                val before = toRewrite.find { it.piece == now.piece }
                if (now.rejection.reason == Reason.EMPTY && before != null) before else now
            }
            if (rejected.isEmpty()) Answer.Valid(GeneratedFortuneText.of(passed)) else Answer.Invalid(rejectionSummary(rejected))
        }
    }

    /** 로그와 예외에 남기는 까닭. 글은 넣지 않고 조각 이름, 까닭, 센 글자 수, 걸린 금지어 수만 넣는다 */
    private fun rejectionSummary(rejected: List<RejectedPiece>): String = rejected.joinToString(", ", prefix = "글 검사: ") {
        "${it.piece.key}=${it.rejection.reason}(length=${it.rejection.countedLength}, prohibitedTerms=${it.rejection.prohibitedTerms.size})"
    }

    private companion object {
        /** 글 한 벌을 쓸 때 LLM을 부르는 최대 횟수. 첫 호출 하나와 다시 묻는 호출 둘이다 */
        const val MAX_CALLS = 3
    }
}
