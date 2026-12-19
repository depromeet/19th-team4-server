package com.moun.app.client.sajuontology.error

/**
 * 사주 엔진 호출 실패. 메시지에는 요청 ID, 상태, 오류 코드만 넣고 출생값과 엔진 오류 문장은 넣지 않는다.
 */
sealed class EngineException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/** 한 번 다시 부른 뒤에도 엔진이 준비 중(503)이거나, 시간을 넘겼거나, 닿지 않았다 */
class EngineUnavailableException(message: String, cause: Throwable? = null) : EngineException(message, cause)

/**
 * 엔진이 요청을 거절했다(400). 요청을 잘못 만든 것이라 다시 부르지 않는다.
 *
 * @property code 엔진 오류 코드(예: `input.date_invalid`). 본문이 없으면 null
 */
class EngineRejectedException(val code: String?, message: String) : EngineException(message)

/** 엔진 결함(500), 판 불일치(409), 없는 경로(404), 너무 큰 본문(413), 읽을 수 없거나 계약과 다른 응답 */
class EngineFailureException(message: String, cause: Throwable? = null) : EngineException(message, cause)
