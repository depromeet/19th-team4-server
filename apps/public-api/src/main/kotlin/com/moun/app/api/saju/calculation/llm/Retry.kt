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

private val log = LoggerFactory.getLogger("com.moun.app.api.saju.calculation.llm.Retry")

/**
 * LLM을 부르고, 답을 쓸 수 없으면 한 번 다시 부른다. 두 번 다 쓸 수 없으면 [SajuCalculationException].
 *
 * 다시 부르는 시간까지 [timeout] 안에 끝나야 한다. 남은 시간을 다음 호출의 제한 시간으로 넘긴다.
 * 응답 시간 초과와 호출 실패는 다시 불러도 나아지기 어려워 그대로 던진다.
 */
internal fun <T> withOneRetry(purpose: String, timeout: Duration, attempt: (remaining: Duration) -> Answer<T>): T =
    withRetries(purpose, timeout, MAX_ATTEMPTS, attempt)

/**
 * [withOneRetry]와 같되 LLM을 모두 [maxAttempts]번까지 부른다. 응답 형식이 틀린 답도 한 번으로 센다.
 * [attempt]는 앞 호출의 결과를 기억해 다음 호출의 요청을 바꿀 수 있다.
 */
internal fun <T> withRetries(purpose: String, timeout: Duration, maxAttempts: Int, attempt: (remaining: Duration) -> Answer<T>): T {
    require(maxAttempts >= 1) { "maxAttempts는 1 이상이어야 합니다." }
    val deadline = System.nanoTime() + timeout.toNanos()
    var reason = ""
    repeat(maxAttempts) { i ->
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
