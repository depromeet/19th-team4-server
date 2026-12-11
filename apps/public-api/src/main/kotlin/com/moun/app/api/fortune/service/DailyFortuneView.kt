package com.moun.app.api.fortune.service

import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import java.time.LocalDate

data class DailyFortuneView(
    val fortuneDate: LocalDate,
    val dayPillar: Pillar,
    val timeScores: Map<String, Int>,
    val text: DailyFortuneText,
) {
    val summary: String get() = text.headline
}
