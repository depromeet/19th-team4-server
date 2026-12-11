package com.moun.app.infra.ai

import java.time.Duration

/**
 * LLM 호출 실패. 메시지에는 [purpose]와 실패 종류만 담고 프롬프트와 응답 본문은 담지 않는다.
 */
sealed class LlmException(
    val purpose: String,
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

class LlmTimeoutException(purpose: String, timeout: Duration) :
    LlmException(purpose, "LLM 응답 시간 초과: purpose=$purpose, timeout=$timeout")

/**
 * 응답을 받았지만 쓸 수 없다. 응답 본문이 예외에 남지 않도록 원인 예외는 붙이지 않고 종류만 적는다.
 */
class LlmResponseException(purpose: String, reason: String) :
    LlmException(purpose, "LLM 응답을 읽을 수 없음: purpose=$purpose, reason=$reason")

/**
 * LLM 호출 자체가 실패했다. 제공사 SDK의 예외 메시지에는 요청이나 응답 본문이 들어갈 수 있어,
 * 원인 예외는 붙이지 않고 예외 종류(클래스 이름)만 적는다. 예: `RateLimitException`, `UnauthorizedException`
 */
class LlmCallException(purpose: String, error: Throwable) :
    LlmException(purpose, "LLM 호출 실패: purpose=$purpose, error=${error.javaClass.simpleName}")
