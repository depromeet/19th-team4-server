package com.moun.app.api.fortune.writer

/**
 * LLM이 엔진 재료로 쓴 오늘의 운세 글. 다섯 조각 모두 글 검사를 지났다.
 *
 * @property adviceBasis 근거 문장. `{form_of_address}` 자리표가 있을 수 있고 읽을 때 채운다
 */
data class GeneratedFortuneText(
    val adviceTitle: String,
    val adviceBasis: String,
    val adviceExplanation: String,
    val goodPoint: String,
    val cautionPoint: String,
) {
    /** 응답 칸 `adviceBody`에 저장하는 본문. 근거 문장과 설명 문장을 공백 하나로 잇는다 */
    val adviceBody: String get() = "$adviceBasis $adviceExplanation"

    companion object {
        fun of(texts: Map<DailyFortunePiece, String>): GeneratedFortuneText = GeneratedFortuneText(
            adviceTitle = texts.getValue(DailyFortunePiece.ADVICE_TITLE),
            adviceBasis = texts.getValue(DailyFortunePiece.ADVICE_BASIS),
            adviceExplanation = texts.getValue(DailyFortunePiece.ADVICE_EXPLANATION),
            goodPoint = texts.getValue(DailyFortunePiece.GOOD_POINT),
            cautionPoint = texts.getValue(DailyFortunePiece.CAUTION_POINT),
        )
    }
}
