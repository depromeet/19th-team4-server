package com.moun.app.api.fortune.dto

import com.moun.app.api.fortune.service.DailyFortuneView
import java.time.LocalDate

data class DailyFortuneResponse(
    val fortuneDate: LocalDate,
    val dayPillar: String,
    val timeScores: Map<String, Int>,
    val headline: String,
    val adviceTitle: String,
    val adviceBody: String,
    val goodPoint: String,
    val cautionPoint: String,
    val luckyItem: String,
    val luckyColor: String,
    val luckyDirection: String,
) {
    companion object {
        fun from(fortune: DailyFortuneView): DailyFortuneResponse = DailyFortuneResponse(
            fortuneDate = fortune.fortuneDate,
            dayPillar = fortune.dayPillar.toString(),
            timeScores = fortune.timeScores,
            headline = fortune.summary,
            adviceTitle = fortune.text.adviceTitle,
            adviceBody = fortune.text.adviceBody,
            goodPoint = fortune.text.goodPoint,
            cautionPoint = fortune.text.cautionPoint,
            luckyItem = fortune.text.luckyItem,
            luckyColor = fortune.text.luckyColor,
            luckyDirection = fortune.text.luckyDirection,
        )
    }
}
