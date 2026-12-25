package com.moun.app.api.mission.service

import com.moun.app.domain.mission.entity.DailyMissionStatus
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import java.time.LocalDate

data class DailyMissionSummary(
    val id: Long,
    val name: String,
    val missionDate: LocalDate,
    val status: DailyMissionStatus,
    val element: FiveElement,
)
