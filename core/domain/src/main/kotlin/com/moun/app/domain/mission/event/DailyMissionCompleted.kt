package com.moun.app.domain.mission.event

import java.time.LocalDate

data class DailyMissionCompleted(
    val dailyMissionId: Long,
    val wishId: Long,
    val memberId: Long,
    val element: String,
    val date: LocalDate,
)
