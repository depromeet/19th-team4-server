package com.moun.app.api.fortune.writer

/** LLM이 쓴 초고. 아직 검사하지 않았다. 다시 물을 때는 다시 쓸 조각만 채워지고 나머지 키는 빈 문자열이다 */
data class DailyFortuneDraft(
    val adviceTitle: String,
    val adviceBody: String,
    val goodPoint: String,
    val cautionPoint: String,
) {
    fun text(piece: DailyFortunePiece): String = when (piece) {
        DailyFortunePiece.ADVICE_TITLE -> adviceTitle
        DailyFortunePiece.ADVICE_BODY -> adviceBody
        DailyFortunePiece.GOOD_POINT -> goodPoint
        DailyFortunePiece.CAUTION_POINT -> cautionPoint
    }
}
