package com.moun.app.api.saju.calculation.llm

import com.moun.app.api.saju.calculation.error.SajuCalculationException
import com.moun.app.infra.ai.LlmResponseException
import com.moun.app.infra.ai.LlmTimeoutException
import org.slf4j.LoggerFactory
import java.time.Duration

/** LLM 답 하나를 검사한 결과 */
internal sealed interface Answer<out T> {
    data class Valid<T>(val value: T) : Answer<T>

    /** @property reason 로그와 예외에 남는다. 생년월일이나 답 내용을 넣지 않는다 */
    data class Invalid(val reason: String) : Answer<Nothing>
}

private val log = LoggerFactory.getLogger("com.moun.app.api.saju.calculation.llm.OneRetry")

/**
 * LLM을 부르고, 답을 쓸 수 없으면 한 번 다시 부른다. 두 번 다 쓸 수 없으면 [SajuCalculationException].
 *
 * 다시 부르는 시간까지 [timeout] 안에 끝나야 한다. 남은 시간을 다음 호출의 제한 시간으로 넘긴다.
 * 응답 시간 초과와 호출 실패는 다시 불러도 나아지기 어려워 그대로 던진다.
 */
internal fun <T> withOneRetry(purpose: String, timeout: Duration, attempt: (remaining: Duration) -> Answer<T>): T {
    val deadline = System.nanoTime() + timeout.toNanos()
    var reason = ""
    repeat(MAX_ATTEMPTS) { i ->
        val remaining = Duration.ofNanos(deadline - System.nanoTime())
        if (remaining <= Duration.ZERO) throw LlmTimeoutException(purpose, timeout)

        val answer = try {
            attempt(remaining)
        } catch (e: LlmResponseException) {
            Answer.Invalid("응답 형식")
        }
        when (answer) {
            is Answer.Valid -> return answer.value
            is Answer.Invalid -> {
                reason = answer.reason
                log.warn("LLM 답을 쓸 수 없음: purpose={}, attempt={}, reason={}", purpose, i + 1, reason)
            }
        }
    }
    throw SajuCalculationException(purpose, reason)
}

private const val MAX_ATTEMPTS = 2
