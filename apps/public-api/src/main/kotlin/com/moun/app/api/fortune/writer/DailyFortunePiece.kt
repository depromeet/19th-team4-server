package com.moun.app.api.fortune.writer

import com.moun.app.api.fortune.generatedtext.GeneratedTextRejection
import com.moun.app.api.fortune.generatedtext.GeneratedTextRule

/**
 * 오늘의 운세 글 조각. [key]는 LLM 출력 JSON의 키이고 응답 칸의 이름과 같다.
 * 길이는 공백을 포함한 글자 수이고 저장 칸(daily_fortune)의 길이 안이다.
 */
enum class DailyFortunePiece(val key: String, val rule: GeneratedTextRule) {
    ADVICE_TITLE("adviceTitle", GeneratedTextRule(8, 20)),
    ADVICE_BODY("adviceBody", GeneratedTextRule(40, 100)),
    GOOD_POINT("goodPoint", GeneratedTextRule(6, 20)),
    CAUTION_POINT("cautionPoint", GeneratedTextRule(6, 20)),
}

/**
 * 검사에서 떨어진 조각 하나. 다시 물을 때 사용자 메시지에 까닭과 앞의 글을 싣는 데만 쓰고 메모리에만 둔다.
 *
 * @property rejection 떨어진 까닭과 잰 값
 * @property text 떨어진 글. 로그에 남기지 않는다
 */
class RejectedPiece(
    val piece: DailyFortunePiece,
    val rejection: GeneratedTextRejection,
    val text: String,
) {
    // 떨어진 글이 로그에 남지 않게 한다
    override fun toString(): String = "RejectedPiece(piece=$piece, reason=${rejection.reason}, countedLength=${rejection.countedLength})"
}
