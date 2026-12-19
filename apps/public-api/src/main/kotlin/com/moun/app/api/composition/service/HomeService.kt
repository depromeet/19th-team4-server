package com.moun.app.api.composition.service

import com.moun.app.api.composition.dto.HomeMissionResponse
import com.moun.app.api.composition.dto.HomeResponse
import com.moun.app.api.composition.dto.HomeWishResponse
import com.moun.app.api.mission.service.DailyMissionService
import com.moun.app.api.stone.service.StoneQueryService
import com.moun.app.api.wish.service.WishService
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.wish.error.WishErrorCode
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Service

@Service
class HomeService(
    private val wishService: WishService,
    private val stoneQueryService: StoneQueryService,
    private val dailyMissionService: DailyMissionService,
    private val businessDay: BusinessDay,
) {
    fun get(memberId: Long): HomeResponse {
        val wish = wishService.findActive(memberId) ?: throw DomainException(WishErrorCode.WISH_NOT_FOUND)
        val today = businessDay.today()
        val mission = dailyMissionService.getOrAssignSummary(memberId, today)
        val stones = stoneQueryService.listForWish(wish.id, memberId)

        return HomeResponse(
            wish = HomeWishResponse(wish.id, wish.content, wish.startedOn, wishDayCount(wish.startedOn, today)),
            stackedStones = stones.filter { it.status == StoneStatus.STACKED }.sortedBy { it.stackOrder },
            receivedStones = stones.filter { it.status == StoneStatus.RECEIVED },
            dailyMission = HomeMissionResponse(mission.id, mission.name, mission.missionDate, mission.status, mission.element),
        )
    }
}
