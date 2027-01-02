package com.moun.app.api.composition.service

import com.moun.app.api.mission.service.DailyMissionService
import com.moun.app.api.mission.service.DailyMissionSummary
import com.moun.app.api.stone.dto.StoneResponse
import com.moun.app.api.stone.service.StoneQueryService
import com.moun.app.api.wish.service.WishService
import com.moun.app.api.wish.service.WishView
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.mission.entity.DailyMissionStatus
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.entity.StoneType
import com.moun.app.domain.wish.error.WishErrorCode
import com.moun.app.infra.ai.LlmResponseException
import com.moun.app.support.error.DomainException
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class HomeServiceTest {
    private val wishes = mockk<WishService>()
    private val stones = mockk<StoneQueryService>()
    private val missions = mockk<DailyMissionService>()
    private val today = LocalDate.of(2026, 12, 11)
    private val service = HomeService(
        wishes,
        stones,
        missions,
        BusinessDay(Clock.fixed(Instant.parse("2026-12-10T15:00:00Z"), ZoneOffset.UTC)),
    )

    @Test
    fun `빌고 있는 소원이 없으면 개운법을 배정하기 전에 실패한다`() {
        every { wishes.findActive(7) } returns null

        val failure = assertFailsWith<DomainException> { service.get(7) }

        assertEquals(WishErrorCode.WISH_NOT_FOUND, failure.errorCode)
        confirmVerified(stones, missions)
    }

    @Test
    fun `오늘의 개운법 생성 실패는 홈 오류로 전달된다`() {
        every { wishes.findActive(7) } returns WishView(9, 7, "일찍 일어나기", today, "WOOD")
        val failure = LlmResponseException("daily-mission", "잘못된 추천 형식")
        every { missions.getOrAssignSummary(7, today) } throws failure

        assertSame(failure, assertFailsWith<LlmResponseException> { service.get(7) })
    }

    @Test
    fun `쌓은 순서대로 돌을 보여 주고 당일 개운법 요약을 사용한다`() {
        every { wishes.findActive(7) } returns WishView(9, 7, "일찍 일어나기", today.minusDays(1), "WOOD")
        val foundation = StoneResponse(
            11, 9, StoneType.FOUNDATION, StoneStatus.STACKED, 0, "WOOD", 28, 0, null, null, null, today.minusDays(1), null,
        )
        val stackedMission = StoneResponse(
            12, 9, StoneType.MISSION, StoneStatus.STACKED, 1, "WOOD", 25, -1, StoneType.MISSION, 47, null, today.minusDays(1), 1,
        )
        val receivedMission = StoneResponse(
            13, 9, StoneType.MISSION, StoneStatus.RECEIVED, null, "WOOD", null, null, StoneType.FOUNDATION, 8, null, today, 2,
        )
        every { stones.listForWish(9, 7) } returns listOf(stackedMission, receivedMission, foundation)
        every { missions.getOrAssignSummary(7, today) } returns
            DailyMissionSummary(2, "산책", today, DailyMissionStatus.COMPLETED, FiveElement.WOOD)

        val home = service.get(7)

        assertEquals(2L, home.wish.dayCount)
        assertEquals(listOf(foundation, stackedMission), home.stackedStones)
        assertEquals(listOf(receivedMission), home.receivedStones)
        assertEquals(2, home.stackedStoneCount)
        assertEquals(53L, home.towerHeightMm)
        assertEquals("산책", home.dailyMission.name)
        assertEquals(DailyMissionStatus.COMPLETED, home.dailyMission.status)
        verify(exactly = 1) { missions.getOrAssignSummary(7, today) }
        confirmVerified(missions)
    }
}
