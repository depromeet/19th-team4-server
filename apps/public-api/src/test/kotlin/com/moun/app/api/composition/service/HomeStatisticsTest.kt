package com.moun.app.api.composition.service

import com.moun.app.domain.common.time.BusinessDay
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.assertEquals

class HomeStatisticsTest {

    @Test
    fun `wish starts on day one and advances at Seoul midnight`() {
        val startedAt = Instant.parse("2026-12-31T14:59:58Z")
        val beforeMidnight = BusinessDay(Clock.fixed(Instant.parse("2026-12-31T14:59:59Z"), ZoneOffset.UTC))
        val atMidnight = BusinessDay(Clock.fixed(Instant.parse("2026-12-31T15:00:00Z"), ZoneOffset.UTC))
        val startDate = beforeMidnight.dateOf(startedAt)

        assertEquals(1L, wishDayCount(startDate, beforeMidnight.today()))
        assertEquals(2L, wishDayCount(startDate, atMidnight.today()))
    }

    @Test
    fun `wish counts intervening calendar dates including leap day`() {
        assertEquals(3L, wishDayCount(LocalDate.of(2028, 2, 28), LocalDate.of(2028, 3, 1)))
    }

    @Test
    fun `no received mission stones gives zero`() {
        assertEquals(0, longestMissionStoneStreak(emptyList()))
    }

    @Test
    fun `multiple mission stones received on one day count once`() {
        val date = LocalDate.of(2026, 12, 1)

        assertEquals(1, longestMissionStoneStreak(listOf(date, date)))
    }

    @Test
    fun `longest historical streak uses distinct dates across the year boundary`() {
        val first = LocalDate.of(2026, 12, 31)
        val dates = listOf(first.plusDays(6), first.plusDays(1), first, first.plusDays(5), first.plusDays(2), first)

        assertEquals(3, longestMissionStoneStreak(dates))
    }
}
