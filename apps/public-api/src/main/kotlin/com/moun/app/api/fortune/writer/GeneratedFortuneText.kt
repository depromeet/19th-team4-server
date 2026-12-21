package com.moun.app.api.fortune.writer

/** LLM이 엔진 재료로 쓴 오늘의 운세 글 */
data class GeneratedFortuneText(
    val adviceTitle: String,
    val adviceBody: String,
    val goodPoint: String,
    val cautionPoint: String,
) {
    fun isValid(): Boolean =
        adviceBody.isNotBlank() && adviceBody.length <= MAX_ADVICE_LENGTH &&
            listOf(adviceTitle, goodPoint, cautionPoint).all { it.isNotBlank() && it.length <= MAX_SHORT_TEXT_LENGTH }

    private companion object {
        // 저장 칸(daily_fortune)의 길이와 같다
        const val MAX_ADVICE_LENGTH = 1000
        const val MAX_SHORT_TEXT_LENGTH = 255
    }
}
