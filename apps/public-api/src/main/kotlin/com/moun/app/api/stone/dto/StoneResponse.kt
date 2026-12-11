package com.moun.app.api.stone.dto

import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.entity.StoneType
import java.time.LocalDate

data class StoneResponse(
    val id: Long,
    val wishId: Long,
    val type: StoneType,
    val status: StoneStatus,
    val stackOrder: Int?,
    val element: String,
    val stoneDate: LocalDate,
    val dailyMissionId: Long?,
)
