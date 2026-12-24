package com.moun.app.api.mission.dto

import com.moun.app.domain.mission.entity.DailyMissionStatus
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import java.time.LocalDate

data class DailyMissionResponse(
    val id: Long,
    val missionDate: LocalDate,
    val status: DailyMissionStatus,
    val drawNo: Int,
    val remainingRedraws: Int,
    val mission: MissionDetail,
    val sajuReason: WrittenReason,
    val wishReason: WishReason,
)

data class WrittenReason(val text: String, val source: String = "WRITTEN")
data class WishReason(val text: String?, val source: String?, val status: String)

data class MissionDetail(
    val code: String?,
    val name: String,
    val element: FiveElement,
    val description: String,
    val durationMinutes: Int?,
    val recommendedTime: String?,
    val illustrationUrl: String?,
)
