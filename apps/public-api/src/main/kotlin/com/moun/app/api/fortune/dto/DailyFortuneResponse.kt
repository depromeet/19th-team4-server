package com.moun.app.api.fortune.dto

import com.moun.app.api.fortune.service.DailyFortuneView
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate

data class DailyFortuneResponse(
    val fortuneDate: LocalDate,
    val dayPillar: String,
    @field:Schema(
        description = "서울 기준 새벽 00–06시, 아침 06–09시, 오전 09–12시, 낮 12–17시, 저녁 17–21시, 밤 21–24시. 이전에 저장된 운세는 당시 구간으로 반환한다.",
    )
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
