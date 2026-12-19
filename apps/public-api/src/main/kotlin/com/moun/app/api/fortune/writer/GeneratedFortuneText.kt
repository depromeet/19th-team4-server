package com.moun.app.api.fortune.writer

/** LLM이 엔진 재료로 쓴 오늘의 운세 글. 네 조각 모두 글 검사를 지났다 */
data class GeneratedFortuneText(
    val adviceTitle: String,
    val adviceBody: String,
    val goodPoint: String,
    val cautionPoint: String,
) {
    companion object {
        fun of(texts: Map<DailyFortunePiece, String>): GeneratedFortuneText = GeneratedFortuneText(
            adviceTitle = texts.getValue(DailyFortunePiece.ADVICE_TITLE),
            adviceBody = texts.getValue(DailyFortunePiece.ADVICE_BODY),
            goodPoint = texts.getValue(DailyFortunePiece.GOOD_POINT),
            cautionPoint = texts.getValue(DailyFortunePiece.CAUTION_POINT),
        )
    }
}
