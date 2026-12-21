package com.moun.app.api.fortune.writer

/** LLM이 쓴 초고. 아직 검사하지 않았다 */
data class DailyFortuneDraft(
    val adviceTitle: String,
    val adviceBody: String,
    val goodPoint: String,
    val cautionPoint: String,
) {
    fun trimmed(): GeneratedFortuneText = GeneratedFortuneText(adviceTitle.trim(), adviceBody.trim(), goodPoint.trim(), cautionPoint.trim())
}
