package com.moun.app.api.mission.service

import com.moun.app.domain.mission.entity.DailyMissionStatus
import java.time.LocalDate

data class DailyMissionSummary(
    val id: Long,
    val name: String,
    val missionDate: LocalDate,
    val status: DailyMissionStatus,
)
