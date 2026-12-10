package com.moun.app.domain.saju.calculation.port

/**
 * 한 해의 흐름. 대상 연도와 지난 한 해 결과 카드에 쓴다.
 *
 * @property flowScore 그해 흐름 점수(0~100)
 * @property bestMonth 그해 가장 좋은 달(1~12)
 * @property monthlyWeather 1월부터 12월까지의 마음 날씨. 12개다.
 */
data class YearFlow(
    val year: Int,
    val flowScore: Int,
    val bestMonth: Int,
    val monthlyWeather: List<String>,
) {
    init {
        require(flowScore in SCORE_RANGE) { "흐름 점수는 0~100입니다: $flowScore" }
        require(bestMonth in 1..12) { "가장 좋은 달은 1~12입니다: $bestMonth" }
        require(monthlyWeather.size == 12) { "마음 날씨는 12개월이어야 합니다: ${monthlyWeather.size}" }
    }

    companion object {
        val SCORE_RANGE = 0..100
    }
}
