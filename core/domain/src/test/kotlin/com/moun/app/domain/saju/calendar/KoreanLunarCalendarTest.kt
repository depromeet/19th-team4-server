package com.moun.app.domain.saju.calendar

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KoreanLunarCalendarTest {

    private fun solar(year: Int, month: Int, day: Int, leap: Boolean = false) =
        KoreanLunarCalendar.toSolar(LunarDate(year, month, day, leap))

    @Test
    fun `기준일 음력 1900년 1월 1일은 양력 1900년 1월 31일이다`() {
        assertEquals(LocalDate.of(1900, 1, 31), solar(1900, 1, 1))
    }

    @Test
    fun `설날(음력 1월 1일)을 양력으로 바꾼다`() {
        val expected = mapOf(
            1990 to LocalDate.of(1990, 1, 27),
            2000 to LocalDate.of(2000, 2, 5),
            2017 to LocalDate.of(2017, 1, 28),
            2018 to LocalDate.of(2018, 2, 16),
            2019 to LocalDate.of(2019, 2, 5),
            2020 to LocalDate.of(2020, 1, 25),
            2021 to LocalDate.of(2021, 2, 12),
            2022 to LocalDate.of(2022, 2, 1),
            2023 to LocalDate.of(2023, 1, 22),
            2024 to LocalDate.of(2024, 2, 10),
            2025 to LocalDate.of(2025, 1, 29),
            2026 to LocalDate.of(2026, 2, 17),
        )

        expected.forEach { (year, date) -> assertEquals(date, solar(year, 1, 1), "${year}년 설날") }
    }

    @Test
    fun `추석(음력 8월 15일)을 양력으로 바꾼다`() {
        val expected = mapOf(
            2021 to LocalDate.of(2021, 9, 21),
            2022 to LocalDate.of(2022, 9, 10),
            2023 to LocalDate.of(2023, 9, 29),
            2024 to LocalDate.of(2024, 9, 17),
            2025 to LocalDate.of(2025, 10, 6),
        )

        expected.forEach { (year, date) -> assertEquals(date, solar(year, 8, 15), "${year}년 추석") }
    }

    @Test
    fun `윤달은 같은 숫자의 평달 다음에 온다`() {
        // 2023년은 2월 다음에 윤2월이 있다
        assertEquals(2, KoreanLunarCalendar.leapMonthOf(2023))
        assertEquals(LocalDate.of(2023, 3, 22), solar(2023, 2, 1, leap = true))
        assertEquals(LocalDate.of(2023, 4, 20), solar(2023, 3, 1))
        // 2020년 윤4월, 2025년 윤6월
        assertEquals(LocalDate.of(2020, 5, 23), solar(2020, 4, 1, leap = true))
        assertEquals(LocalDate.of(2025, 7, 25), solar(2025, 6, 1, leap = true))
    }

    @Test
    fun `윤달이 없는 해를 알려 준다`() {
        assertNull(KoreanLunarCalendar.leapMonthOf(2024))
    }

    @Test
    fun `달의 마지막 날 다음 날은 다음 달 1일이다`() {
        listOf(1950, 1990, 2024).forEach { year ->
            (1..11).forEach { month ->
                val last = runCatching { solar(year, month, 30) }.getOrElse { solar(year, month, 29) }
                val next = if (KoreanLunarCalendar.leapMonthOf(year) == month) solar(year, month, 1, leap = true) else solar(year, month + 1, 1)
                assertEquals(last.plusDays(1), next, "${year}년 ${month}월")
            }
        }
    }

    @Test
    fun `해의 마지막 날 다음 날은 다음 해 설날이다`() {
        (1900 until 2049).forEach { year ->
            val last = runCatching { solar(year, 12, 30) }.getOrElse { solar(year, 12, 29) }
            assertEquals(last.plusDays(1), solar(year + 1, 1, 1), "${year}년 섣달 그믐")
        }
    }

    @Test
    fun `합삭이 자정 직전인 달도 한국 기준으로 바꾼다`() {
        // 2017-02-26 23:58(한국 시간)에 합삭이라 음력 2월 1일은 2월 26일이다. 천문 계산 근사(ICU)는 27일로 넘긴다
        assertEquals(LocalDate.of(2017, 2, 26), solar(2017, 2, 1))
        assertThrows<IllegalArgumentException> { solar(2017, 1, 30) }
    }

    @Test
    fun `작은달의 30일은 없는 날짜다`() {
        // 2024년 1월은 29일까지다 (2월 1일 = 양력 3월 10일, 1월 1일 = 양력 2월 10일)
        assertThrows<IllegalArgumentException> { solar(2024, 1, 30) }
    }

    @Test
    fun `그해에 없는 윤달은 거절한다`() {
        assertThrows<IllegalArgumentException> { solar(2024, 2, 1, leap = true) }
        assertThrows<IllegalArgumentException> { solar(2023, 3, 1, leap = true) }
    }

    @Test
    fun `지원 범위 밖 연도는 거절한다`() {
        assertThrows<IllegalArgumentException> { solar(1899, 12, 1) }
        assertThrows<IllegalArgumentException> { solar(2050, 1, 1) }
    }

    @Test
    fun `월과 일의 기본 범위를 검사한다`() {
        assertThrows<IllegalArgumentException> { LunarDate(2024, 13, 1) }
        assertThrows<IllegalArgumentException> { LunarDate(2024, 1, 31) }
    }
}
