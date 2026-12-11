package com.moun.app.api.mission.service

import com.moun.app.domain.saju.calculation.ganji.FiveElement
import java.time.LocalDate

fun interface MissionWishReader {
    fun findActive(memberId: Long): MissionWish
}

data class MissionWish(val id: Long, val content: String, val foundationElement: FiveElement)

fun interface MissionSajuReader {
    fun lackingElement(memberId: Long): FiveElement
}

fun interface MissionFortuneReader {
    fun getOrCreate(memberId: Long, fortuneDate: LocalDate): MissionFortune
}

data class MissionFortune(
    val dayPillar: String,
    val timeScores: Map<String, Int>,
    val summary: String,
)
