package com.moun.app.api.saju.calculation.llm

import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest

/** 넣어 둔 답을 차례로 돌려준다. 답 자리에 예외를 넣으면 그 예외를 던진다 */
class FakeLlmClient(vararg answers: Any) : LlmClient {
    private val answers = ArrayDeque(answers.toList())
    val requests = mutableListOf<LlmRequest>()

    override fun <T : Any> generate(request: LlmRequest, responseType: Class<T>): T {
        requests += request
        val answer = answers.removeFirstOrNull() ?: error("넣어 둔 답이 없습니다")
        if (answer is Throwable) throw answer
        return responseType.cast(answer)
    }
}
