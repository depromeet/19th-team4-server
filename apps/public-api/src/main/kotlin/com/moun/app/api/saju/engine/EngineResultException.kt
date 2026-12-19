package com.moun.app.api.saju.engine

/**
 * 엔진이 답했지만 서버가 꼭 써야 하는 값이 없거나 읽을 수 없다. 분석은 실패로, 운세는 500으로 끝난다.
 * 메시지에는 질문 유형, 칸 경로, 이유만 담고 생년월일이나 값은 담지 않는다.
 */
class EngineResultException(question: String, field: String, reason: String) :
    RuntimeException("사주 엔진 결과를 쓸 수 없음: question=$question, field=$field, reason=$reason")
