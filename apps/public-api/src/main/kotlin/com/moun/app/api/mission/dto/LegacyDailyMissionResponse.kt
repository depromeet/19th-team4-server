package com.moun.app.api.mission.dto

import com.moun.app.domain.mission.entity.DailyMissionStatus
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import java.time.LocalDate

data class LegacyDailyMissionResponse(
    val id: Long,
    val name: String,
    val missionDate: LocalDate,
    val status: DailyMissionStatus,
    val drawNo: Int,
    val remainingRedraws: Int,
    val element: FiveElement,
    val description: String,
    val durationMinutes: Int?,
    val recommendedTime: String?,
    val illustrationUrl: String?,
    val sajuReason: String,
    val wishReason: String?,
)
