package com.moun.app.infra.ai

import java.time.Duration

/**
 * LLM을 부르는 창구. 앱은 이 인터페이스만 쓰고 LLM 제공사나 Spring AI 타입을 모른다.
 * 제공사를 바꾸면 구현과 설정만 바꾼다.
 */
interface LlmClient {
    /**
     * [request]를 보내고 응답 JSON을 [responseType]으로 읽어 돌려준다.
     *
     * [responseType]은 제네릭이 아닌 클래스여야 한다(예: `List<Answer>`는 원소 타입을 잃는다).
     * 필드의 제네릭 타입(예: `val scores: List<Int>`)은 클래스 선언에서 읽으므로 괜찮다.
     *
     * @throws LlmTimeoutException [LlmRequest.timeout] 안에 응답이 오지 않음
     * @throws LlmResponseException 응답이 비었거나 [responseType]으로 읽을 수 없음
     * @throws LlmCallException LLM 호출 자체가 실패함 (인증, 요청 한도, 서버 오류 등)
     */
    fun <T : Any> generate(request: LlmRequest, responseType: Class<T>): T
}

inline fun <reified T : Any> LlmClient.generate(request: LlmRequest): T = generate(request, T::class.java)

/**
 * @property purpose 무엇을 위한 호출인지(예: `saju.flow`). 로그와 예외 메시지에 남는다. 개인정보를 넣지 않는다.
 * @property system 역할과 규칙. 호출마다 바뀌지 않는 내용을 둔다.
 * @property user 이번 호출의 입력. 생년월일이나 고민 같은 개인정보가 들어갈 수 있어 로그에 남기지 않는다.
 * @property timeout 응답을 기다리는 최대 시간. 넘으면 [LlmTimeoutException]
 */
data class LlmRequest(
    val purpose: String,
    val system: String,
    val user: String,
    val timeout: Duration,
) {
    // 실수로 로그에 찍혀도 프롬프트가 남지 않게 한다
    override fun toString(): String = "LlmRequest(purpose=$purpose, timeout=$timeout)"
}
