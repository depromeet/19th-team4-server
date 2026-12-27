package com.moun.app.api.fortune.writer

import com.moun.app.api.fortune.generatedtext.GeneratedTextRejection
import com.moun.app.api.fortune.generatedtext.GeneratedTextRule

/**
 * 오늘의 운세 글 조각. [key]는 LLM 출력 JSON의 키이고 선언 차례가 JSON 키의 차례다.
 * 제목과 두 점은 같은 이름의 응답 칸에 들어가고, 근거 문장과 설명 문장은 공백 하나로 이어 응답 칸 `adviceBody` 하나에 들어간다.
 * 길이는 공백을 포함한 글자 수이고 저장 칸(daily_fortune)의 길이 안이다.
 * 본문이 두세 문장이 되도록 근거 문장은 두 문장, 설명 문장은 한 문장까지 받는다.
 *
 * 근거 문장은 그날의 이름과 비유(정화의 「촛불」 등)를 써야 해서 금지어를 보지 않는다. 회원을 부르는
 * `{form_of_address}` 자리표도 근거 문장에만 쓸 수 있다.
 */
enum class DailyFortunePiece(val key: String, val rule: GeneratedTextRule) {
    ADVICE_TITLE("adviceTitle", GeneratedTextRule(8, 20)),
    ADVICE_BASIS("adviceBasis", GeneratedTextRule(25, 75, checksProhibitedTerms = false, maxSentences = 2)),
    ADVICE_EXPLANATION("adviceExplanation", GeneratedTextRule(15, 60, maxSentences = 1)),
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
