package com.moun.app.domain.saju.input

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SajuInputTest {

    private fun input(
        name: String = "김하늘",
        birthDate: String = "2001-01-18",
        calendarType: CalendarType = CalendarType.SOLAR,
        leapMonth: Boolean = false,
        birthTime: LocalTime? = LocalTime.of(21, 5),
    ) = SajuInput(name, Gender.FEMALE, BirthDate.parse(birthDate), calendarType, leapMonth, birthTime)

    @Test
    fun `양력이면 입력한 날짜로 계산한다`() {
        val birth = input().toBirthInput()

        assertEquals(LocalDate.of(2001, 1, 18), birth.solarDate)
        assertEquals(LocalTime.of(21, 5), birth.birthTime)
    }

    @Test
    fun `음력이면 양력으로 바꿔 계산한다`() {
        // 음력 2001-01-18 = 양력 2001-02-10
        assertEquals(LocalDate.of(2001, 2, 10), input(calendarType = CalendarType.LUNAR).solarBirthDate)
    }

    @Test
    fun `음력 윤달을 구분한다`() {
        // 2023년 음력 2월 1일은 양력 2월 20일, 윤2월 1일은 양력 3월 22일
        assertEquals(LocalDate.of(2023, 2, 20), input(birthDate = "2023-02-01", calendarType = CalendarType.LUNAR).solarBirthDate)
        assertEquals(LocalDate.of(2023, 3, 22), input(birthDate = "2023-02-01", calendarType = CalendarType.LUNAR, leapMonth = true).solarBirthDate)
    }

    @Test
    fun `음력에만 있는 2월 30일을 받는다`() {
        // 2023년 음력 2월은 30일까지 있다
        assertEquals(LocalDate.of(2023, 3, 21), input(birthDate = "2023-02-30", calendarType = CalendarType.LUNAR).solarBirthDate)
    }

    @Test
    fun `출생 시각을 모르면 시각 없이 계산한다`() {
        assertNull(input(birthTime = null).toBirthInput().birthTime)
    }

    @Test
    fun `없는 날짜는 거절한다`() {
        assertThrows<IllegalArgumentException> { input(birthDate = "2001-02-30") }
        assertThrows<IllegalArgumentException> { input(birthDate = "2024-01-30", calendarType = CalendarType.LUNAR) }
        assertThrows<IllegalArgumentException> { input(birthDate = "2024-02-01", calendarType = CalendarType.LUNAR, leapMonth = true) }
    }

    @Test
    fun `윤달은 음력일 때만 고를 수 있다`() {
        assertThrows<IllegalArgumentException> { input(leapMonth = true) }
    }

    @Test
    fun `1900년 전 생일은 거절한다`() {
        assertThrows<IllegalArgumentException> { input(birthDate = "1899-12-31") }
    }

    @Test
    fun `이름은 공백 없이 10자 이하다`() {
        input(name = "가나다라마바사아자차")
        assertThrows<IllegalArgumentException> { input(name = "가나다라마바사아자차카") }
        assertThrows<IllegalArgumentException> { input(name = " ") }
        assertThrows<IllegalArgumentException> { input(name = " 김하늘") }
    }

    @Test
    fun `이름은 한글과 영문만 쓰고 단어 사이 공백 하나를 허용한다`() {
        listOf("김하늘", "Sky", "Kim Haneul", "김 하늘").forEach { input(name = it) }
        listOf("하늘1", "하늘!", "하늘😀", "ㅎㅏ늘", "Kim  Haneul", "김하늘 ", "하늘_").forEach {
            assertThrows<IllegalArgumentException>(it) { input(name = it) }
        }
    }

    @Test
    fun `로그에 이름과 생년월일이 남지 않는다`() {
        val text = input().toString()

        assertFalse("김하늘" in text)
        assertFalse("2001" in text)
    }

    @Test
    fun `검사 실패 메시지에 입력한 날짜가 남지 않는다`() {
        mapOf(
            "2024-01-30" to { input(birthDate = "2024-01-30", calendarType = CalendarType.LUNAR) },
            "2024-02-01" to { input(birthDate = "2024-02-01", calendarType = CalendarType.LUNAR, leapMonth = true) },
            "2001-13-01" to { input(birthDate = "2001-13-01") },
            "2001-02-30" to { input(birthDate = "2001-02-30") },
        ).forEach { (date, make) ->
            val message = assertThrows<IllegalArgumentException> { make() }.message.orEmpty()
            val (year, month, day) = date.split("-")
            assertFalse(year in message || ": $month" in message || ": $day" in message || "-$month-" in message, message)
        }
    }
}
