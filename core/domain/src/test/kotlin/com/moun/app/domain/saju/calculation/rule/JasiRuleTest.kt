package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JasiRuleTest {

    /** 시계 시각 → 기준 시각(UTC+8:30). 시기마다 시계 오프셋이 다르다 */
    private val referenceCases = listOf(
        // 보통 시기(UTC+9): 30분 이르다
        Triple("1993-05-31T08:30", listOf("1993-05-31T08:00"), "보통"),
        Triple("1993-06-01T00:20", listOf("1993-05-31T23:50"), "보통: 자정 넘어도 전날 기준 시각"),
        Triple("2000-01-01T00:10", listOf("1999-12-31T23:40"), "보통: 해가 바뀌는 자정"),
        // 서머타임(UTC+10): 1시간 30분 이르다
        Triple("1987-07-01T13:30", listOf("1987-07-01T12:00"), "서머타임 UTC+10"),
        Triple("1987-07-01T00:15", listOf("1987-06-30T22:45"), "서머타임 UTC+10: 자정 뒤인데 전날"),
        // 서머타임(UTC+9:30): 1시간 이르다
        Triple("1957-07-01T23:45", listOf("1957-07-01T22:45"), "서머타임 UTC+9:30"),
        // 옛 표준시(UTC+8:30): 시계와 같다
        Triple("1958-01-15T23:10", listOf("1958-01-15T23:10"), "표준시 UTC+8:30"),
        // 서머타임 시작일의 빈 시각, 종료일의 두 번 있는 시각: 해석이 둘이다
        Triple("1988-05-08T02:30", listOf("1988-05-08T01:00", "1988-05-08T02:00"), "없는 시각(서머타임 시작)"),
        Triple("1988-10-09T02:30", listOf("1988-10-09T01:00", "1988-10-09T02:00"), "두 번 있는 시각(서머타임 종료)"),
    )

    @TestFactory
    fun `시계 시각을 시간대 이력으로 기준 시각(UTC+8시 30분)으로 바꾼다`(): List<DynamicTest> = referenceCases.map { (clock, expected, name) ->
        dynamicTest(name) {
            val time = LocalDateTime.parse(clock)
            val input = BirthInput(time.toLocalDate(), time.toLocalTime())
            assertEquals(expected.map(LocalDateTime::parse), JasiRule.referenceTimes(input))
        }
    }

    @Test
    fun `기준 시각 23시부터 다음 날로 본다`() {
        assertEquals(LocalDate.of(1993, 6, 1), JasiRule.dayOf(LocalDateTime.parse("1993-05-31T23:00")))
        assertEquals(LocalDate.of(1993, 6, 1), JasiRule.dayOf(LocalDateTime.parse("1993-05-31T23:59")))
        assertEquals(LocalDate.of(1993, 5, 31), JasiRule.dayOf(LocalDateTime.parse("1993-05-31T22:59")))
    }

    @Test
    fun `보통 시기에는 시계 23시 30분에 날이 바뀐다`() {
        val date = LocalDate.of(1993, 5, 31)
        assertEquals(date, JasiRule.dayOf(BirthInput(date, LocalTime.of(23, 29))))
        assertEquals(date.plusDays(1), JasiRule.dayOf(BirthInput(date, LocalTime.of(23, 30))))
    }

    @Test
    fun `시기마다 시계 기준 날이 바뀌는 시각이 다르다`() {
        // 옛 표준시(UTC+8:30): 23:00
        assertEquals(LocalDate.of(1958, 1, 16), JasiRule.dayOf(BirthInput(LocalDate.of(1958, 1, 15), LocalTime.of(23, 10))))
        // 서머타임 UTC+9:30: 시계 자정
        assertEquals(LocalDate.of(1957, 7, 1), JasiRule.dayOf(BirthInput(LocalDate.of(1957, 7, 1), LocalTime.of(23, 45))))
        // 서머타임 UTC+10: 다음 날 시계 00:30
        assertEquals(LocalDate.of(1987, 6, 30), JasiRule.dayOf(BirthInput(LocalDate.of(1987, 7, 1), LocalTime.of(0, 15))))
        assertEquals(LocalDate.of(1987, 7, 1), JasiRule.dayOf(BirthInput(LocalDate.of(1987, 7, 1), LocalTime.of(0, 45))))
    }

    @Test
    fun `시각을 모르면 입력한 날짜 그대로다`() {
        val date = LocalDate.of(1993, 5, 31)
        assertEquals(date, JasiRule.dayOf(BirthInput(date, null)))
        assertTrue(JasiRule.referenceTimes(BirthInput(date, null)).isEmpty())
    }

    @Test
    fun `시지는 기준 시각으로 정하고 자시는 23시부터 1시 전까지다`() {
        fun branch(time: String) = JasiRule.hourBranch(LocalDateTime.parse("1993-05-31T$time"))

        assertEquals(EarthlyBranch.of(11), branch("22:59"))
        assertEquals(EarthlyBranch.of(0), branch("23:00"))
        assertEquals(EarthlyBranch.of(0), branch("00:59"))
        assertEquals(EarthlyBranch.of(1), branch("01:00"))
        assertEquals(EarthlyBranch.of(4), branch("08:00"))
    }
}
