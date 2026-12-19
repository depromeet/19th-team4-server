package com.moun.app.domain.saju.calculation.port

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

/**
 * 오늘의 운세 문장.
 *
 * 한 줄 운세와 행운 문장은 엔진 경로에서 엔진 문장을 그대로 쓰고, 엔진 문장이 초고면 null이다.
 * LLM 경로는 모든 칸을 채워야 한다([isValid]).
 */
@Embeddable
data class DailyFortuneText(
    val headline: String?,
    val adviceTitle: String,
    @Column(columnDefinition = "TEXT")
    val adviceBody: String,
    val goodPoint: String,
    val cautionPoint: String,
    val luckyItem: String?,
    val luckyColor: String?,
    val luckyDirection: String?,
) {
    fun isValid(): Boolean =
        adviceBody.isNotBlank() && adviceBody.length <= MAX_ADVICE_LENGTH &&
            listOf(headline, adviceTitle, goodPoint, cautionPoint, luckyItem, luckyColor, luckyDirection)
                .all { it != null && it.isNotBlank() && it.length <= MAX_SHORT_TEXT_LENGTH }

    private companion object {
        const val MAX_ADVICE_LENGTH = 1000
        const val MAX_SHORT_TEXT_LENGTH = 255
    }
}
