package com.moun.app.domain.saju.calculation.port

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

@Embeddable
data class DailyFortuneText(
    val headline: String,
    val adviceTitle: String,
    @Column(columnDefinition = "TEXT")
    val adviceBody: String,
    val goodPoint: String,
    val cautionPoint: String,
    val luckyItem: String,
    val luckyColor: String,
    val luckyDirection: String,
) {
    fun isValid(): Boolean =
        adviceBody.isNotBlank() && adviceBody.length <= MAX_ADVICE_LENGTH &&
            listOf(headline, adviceTitle, goodPoint, cautionPoint, luckyItem, luckyColor, luckyDirection)
                .all { it.isNotBlank() && it.length <= MAX_SHORT_TEXT_LENGTH }

    private companion object {
        const val MAX_ADVICE_LENGTH = 1000
        const val MAX_SHORT_TEXT_LENGTH = 255
    }
}
