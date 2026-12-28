package com.moun.app.api.fortune.writer

/**
 * 글 검사를 지나는 근거 문장. 그날의 이름과 비유를 사용자 메시지의 [오늘 날] 절에서 읽어 넣는다.
 * 스텁 엔진이나 여러 계약 예시처럼 일진 천간이 하나로 정해지지 않은 시험의 가짜 LLM이 쓴다.
 */
internal fun adviceBasisFor(userMessage: String, goodFor: String): String {
    fun value(key: String) = userMessage.lines().first { it.startsWith("$key: ") }.removePrefix("$key: ")
    return "${value("비유")} 같은 ${value("이름")}의 날이에요. {form_of_address}에게 잘 맞아서 $goodFor"
}
