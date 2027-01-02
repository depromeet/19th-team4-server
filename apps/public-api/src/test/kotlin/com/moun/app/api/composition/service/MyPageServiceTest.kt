package com.moun.app.api.composition.service

import com.moun.app.api.auth.service.SocialAccountReader
import com.moun.app.api.saju.profile.service.SajuProfileReader
import com.moun.app.api.saju.profile.service.SajuProfileView
import com.moun.app.api.stone.service.StoneQueryService
import com.moun.app.api.wish.service.WishService
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.Gender
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MyPageServiceTest {
    private val socialAccounts = mockk<SocialAccountReader> { every { getProvider(7) } returns SocialProvider.NAVER }

    @Test
    fun `사주 미등록 회원의 기록을 해당 회원으로 조회한다`() {
        val sajuProfiles = mockk<SajuProfileReader>()
        val stones = mockk<StoneQueryService>()
        val wishes = mockk<WishService>()
        val first = LocalDate.of(2026, 12, 1)
        every { sajuProfiles.findByMemberId(7) } returns null
        every { stones.countStacked(7) } returns 4
        every { wishes.countFulfilled(7) } returns 2
        every { stones.listMissionDates(7) } returns
            listOf(first.plusDays(5), first.plusDays(1), first, first.plusDays(1))

        val page = MyPageService(socialAccounts, sajuProfiles, stones, wishes).get(7)

        assertEquals(SocialProvider.NAVER, page.provider)
        assertNull(page.saju)
        assertEquals(4L, page.stackedStoneCount)
        assertEquals(2L, page.fulfilledWishCount)
        assertEquals(2, page.longestStreakDays)
    }

    @Test
    fun `프로필의 생년월일과 저장된 원석 정보를 보여 준다`() {
        val profile = mockk<SajuProfileView> {
            every { name } returns "모운"
            every { gender } returns Gender.FEMALE
            every { birthDate } returns "1996-10-15"
            every { calendarType } returns CalendarType.LUNAR
            every { leapMonth } returns true
            every { birthTime } returns "19:30"
            every { gemstoneName } returns "자수정"
            every { gemstoneSummary } returns "차분한 자수정"
        }
        val sajuProfiles = mockk<SajuProfileReader> { every { findByMemberId(7) } returns profile }
        val stones = mockk<StoneQueryService> {
            every { countStacked(7) } returns 0
            every { listMissionDates(7) } returns emptyList()
        }
        val wishes = mockk<WishService> { every { countFulfilled(7) } returns 0 }

        val saju = assertNotNull(MyPageService(socialAccounts, sajuProfiles, stones, wishes).get(7).saju)

        assertEquals("모운", saju.name)
        assertEquals("1996-10-15", saju.birthDate)
        assertEquals("19:30", saju.birthTime)
        assertEquals(CalendarType.LUNAR, saju.calendarType)
        assertEquals("자수정", saju.gemstoneName)
        assertEquals("차분한 자수정", saju.gemstoneSummary)
    }
}
