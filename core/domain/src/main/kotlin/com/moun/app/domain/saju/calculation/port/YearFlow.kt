package com.moun.app.domain.saju.calculation.port

/**
 * 한 해의 흐름. 대상 연도와 지난 한 해 결과 카드에 쓴다.
 *
 * 가장 좋은 달과 가장 낮은 달은 따로 받지 않고 월별 점수에서 구한다. 따로 받으면 그래프와 어긋날 수 있다.
 *
 * @property flowScore 그해 흐름 점수(0~100)
 * @property monthlyScores 1월부터 12월까지의 흐름 점수(0~100). 12개다. 마음 날씨 그래프에 쓴다.
 */
data class YearFlow(
    val year: Int,
    val flowScore: Int,
    val monthlyScores: List<Int>,
) {
    init {
        require(flowScore in SCORE_RANGE) { "흐름 점수는 0~100입니다: $flowScore" }
        require(monthlyScores.size == 12) { "월별 점수는 12개월이어야 합니다: ${monthlyScores.size}" }
        require(monthlyScores.all { it in SCORE_RANGE }) { "월별 점수는 0~100입니다: $monthlyScores" }
    }

    /** 점수가 가장 높은 달(1~12). 같으면 앞 달 */
    val bestMonth: Int get() = monthlyScores.indexOf(monthlyScores.max()) + 1

    /** 점수가 가장 낮은 달(1~12). 같으면 앞 달 */
    val lowestMonth: Int get() = monthlyScores.indexOf(monthlyScores.min()) + 1

    companion object {
        val SCORE_RANGE = 0..100
    }
}
