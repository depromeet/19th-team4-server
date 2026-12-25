package com.moun.app.api.composition.dto

import com.moun.app.api.stone.dto.StoneResponse
import com.moun.app.domain.mission.entity.DailyMissionStatus
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import java.time.LocalDate

data class HomeResponse(
    val wish: HomeWishResponse,
    val stackedStones: List<StoneResponse>,
    val receivedStones: List<StoneResponse>,
    val dailyMission: HomeMissionResponse,
) {
    val stackedStoneCount: Int get() = stackedStones.size
}

data class HomeWishResponse(
    val id: Long,
    val content: String,
    val startedOn: LocalDate,
    val dayCount: Long,
)

data class HomeMissionResponse(
    val id: Long,
    val name: String,
    val missionDate: LocalDate,
    val status: DailyMissionStatus,
    val element: FiveElement,
)
