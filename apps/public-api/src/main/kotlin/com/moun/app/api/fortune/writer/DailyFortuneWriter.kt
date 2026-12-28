package com.moun.app.api.fortune.writer

import com.moun.app.api.fortune.generatedtext.GeneratedTextChecker
import com.moun.app.api.fortune.generatedtext.GeneratedTextRejection
import com.moun.app.api.fortune.generatedtext.GeneratedTextRejection.Reason
import com.moun.app.api.saju.analysis.service.FormOfAddress
import com.moun.app.api.saju.calculation.llm.Answer
import com.moun.app.api.saju.calculation.llm.withRetries
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.infra.ai.generate
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * LLM에게 엔진 재료로 오늘의 운세 글을 받는다.
 *
 * 다섯 조각은 하나씩 글 검사([GeneratedTextChecker])를 거친다. 떨어진 조각이 있으면 그 조각만 까닭과 함께 다시 묻고,
 * 지난 조각과 합친다. 대신 넣는 글은 없다. LLM은 한 번 쓸 때 모두 [MAX_CALLS]번까지 부르고, 그 안에 다섯 조각이
 * 모두 지나지 않으면 실패한다. 떨어진 글은 로그에 남기지 않고 조각 이름, 까닭, 글자 수만 남긴다.
 *
 * LLM 글은 고쳐 쓰지 않는다. 다만 근거 문장의 `{form_of_address}님`은 받자마자 `{form_of_address}`로 고친다(「하늘님님」을 막는다).
 * 근거 문장의 `{form_of_address}` 자리표는 「당신」으로 바꾼 글로 검사하고, 지난 글은 자리표를 그대로 둔다(읽을 때 호칭으로 채운다).
 * 근거 문장에는 그날의 이름과 비유가 들어 있어야 한다([DailyFortunePrompt.requiredBasisTerms]).
 */
@Component
class DailyFortuneWriter(
    private val llmClient: LlmClient,
    private val prompt: DailyFortunePrompt,
    private val checker: GeneratedTextChecker,
) {
    /**
     * 다섯 조각을 받는다. 첫 호출은 다섯 조각을 모두 묻고, 다음 호출부터는 아직 지나지 않은 조각만 다시 쓸 조각 블록과 함께 묻는다.
     * 응답 형식이 틀려 읽지 못한 호출도 한 번으로 세고, 그때는 앞 호출과 같은 조각을 다시 묻는다.
     * 다시 쓴 답이 비어 있으면 블록에는 앞의 까닭과 글을 그대로 싣는다(「비어 있었다」만으로는 무엇을 고칠지 알 수 없다).
     *
     * @param dayStem 일진 천간. 그날의 이름과 비유를 여기서 정한다
     * @param timeout LLM을 부르는 데 쓸 수 있는 시간. 다시 묻는 시간까지 이 안에 끝낸다
     */
    fun write(
        materials: List<EngineToday.Material>,
        concern: ConcernCategory,
        dayStem: HeavenlyStem,
        timeout: Duration,
    ): GeneratedFortuneText {
        val user = prompt.user(materials, concern, dayStem)
        val basisTerms = prompt.requiredBasisTerms(dayStem)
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
            val received = pending.associateWith { receivedText(it, draft) }
            val rejected = received.mapNotNull { (piece, text) ->
                checkPiece(piece, text, basisTerms)?.let { RejectedPiece(piece, it, text) }
            }
            passed += received - rejected.map { it.piece }.toSet()
            toRewrite = rejected.map { now ->
                val before = toRewrite.find { it.piece == now.piece }
                if (now.rejection.reason == Reason.EMPTY && before != null) before else now
            }
            if (rejected.isEmpty()) Answer.Valid(GeneratedFortuneText.of(passed)) else Answer.Invalid(rejectionSummary(rejected))
        }
    }

    /** 받은 글. 앞뒤 공백을 걷어 내고, 근거 문장에서는 자리표에 겹쳐 붙은 「님」을 뗀다. 자리표를 채운 호칭에 이미 「님」이 있다 */
    private fun receivedText(piece: DailyFortunePiece, draft: DailyFortuneDraft): String {
        val text = draft.text(piece).trim()
        return if (piece == DailyFortunePiece.ADVICE_BASIS) text.replace(FormOfAddress.PLACEHOLDER + "님", FormOfAddress.PLACEHOLDER) else text
    }

    /**
     * 조각 하나를 검사한다. 지나면 null이다.
     *
     * 근거 문장은 호칭 자리표를 「당신」으로 바꿔, 길이는 호칭 하나로 세고 글자 검사는 중괄호에 걸리지 않게 한다. [basisTerms]도 찾는다.
     * 다른 조각은 그대로 검사해 자리표가 있으면 글자 검사에서 떨어진다.
     */
    private fun checkPiece(piece: DailyFortunePiece, text: String, basisTerms: List<String>): GeneratedTextRejection? =
        if (piece == DailyFortunePiece.ADVICE_BASIS) {
            checker.check(text.replace(FormOfAddress.PLACEHOLDER, CHECKED_ADDRESS), piece.rule, basisTerms)
        } else {
            checker.check(text, piece.rule)
        }

    /** 로그와 예외에 남기는 까닭. 글은 넣지 않고 조각 이름, 까닭, 센 글자 수, 걸린 금지어 수, 빠진 낱말 수만 넣는다 */
    private fun rejectionSummary(rejected: List<RejectedPiece>): String = rejected.joinToString(", ", prefix = "글 검사: ") {
        "${it.piece.key}=${it.rejection.reason}(length=${it.rejection.countedLength}, " +
            "prohibitedTerms=${it.rejection.prohibitedTerms.size}, missingTerms=${it.rejection.missingTerms.size})"
    }

    private companion object {
        /** 근거 문장을 검사할 때 자리표 대신 넣는 호칭. 이름으로 호칭을 만들 수 없을 때의 호칭과 같다 */
        const val CHECKED_ADDRESS = "당신"

        /** 글 한 벌을 쓸 때 LLM을 부르는 최대 횟수. 첫 호출 하나와 다시 묻는 호출 둘이다 */
        const val MAX_CALLS = 3
    }
}
