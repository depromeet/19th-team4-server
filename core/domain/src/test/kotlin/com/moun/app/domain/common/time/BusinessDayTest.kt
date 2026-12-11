package com.moun.app.domain.common.time

import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.assertEquals

class BusinessDayTest {

    private fun businessDayAt(instant: String, zone: ZoneOffset = ZoneOffset.UTC) =
        BusinessDay(Clock.fixed(Instant.parse(instant), zone))

    @Test
    fun `한국 시간 23시 59분 59초는 그날이다`() {
        val day = businessDayAt("2026-12-10T14:59:59Z") // KST 2026-12-10 23:59:59

        assertEquals(LocalDate.of(2026, 12, 10), day.today())
    }

    @Test
    fun `한국 시간 0시가 되면 다음 날이다`() {
        val day = businessDayAt("2026-12-10T15:00:00Z") // KST 2026-12-11 00:00:00

        assertEquals(LocalDate.of(2026, 12, 11), day.today())
    }

    @Test
    fun `UTC로는 전날이어도 한국 날짜로 계산한다`() {
        val day = businessDayAt("2026-12-10T20:00:00Z") // KST 2026-12-11 05:00:00

        assertEquals(LocalDate.of(2026, 12, 11), day.today())
    }

    @Test
    fun `Clock의 시간대와 상관없이 한국 날짜로 계산한다`() {
        val utc = businessDayAt("2026-12-10T15:00:00Z", ZoneOffset.UTC)
        val newYork = businessDayAt("2026-12-10T15:00:00Z", ZoneOffset.ofHours(-5))

        assertEquals(LocalDate.of(2026, 12, 11), utc.today())
        assertEquals(LocalDate.of(2026, 12, 11), newYork.today())
    }

    @Test
    fun `주어진 시각이 속한 날짜를 구한다`() {
        val day = businessDayAt("2026-12-10T00:00:00Z")

        assertEquals(LocalDate.of(2026, 12, 10), day.dateOf(Instant.parse("2026-12-10T14:59:59Z")))
        assertEquals(LocalDate.of(2026, 12, 11), day.dateOf(Instant.parse("2026-12-10T15:00:00Z")))
    }
}
