package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals

class JasiRuleTest {

    private val date = LocalDate.of(1992, 7, 19)

    @Test
    fun `30분 보정 후 23시(시계 23시 30분)부터 다음 날로 본다`() {
        assertEquals(date.plusDays(1), JasiRule.dayOf(BirthInput(date, LocalTime.of(23, 30))))
        assertEquals(date.plusDays(1), JasiRule.dayOf(BirthInput(date, LocalTime.of(23, 59))))
    }

    @Test
    fun `시계 23시대라도 23시 30분 전이면 보정 후 해시라 그날이다`() {
        assertEquals(date, JasiRule.dayOf(BirthInput(date, LocalTime.of(23, 0))))
        assertEquals(date, JasiRule.dayOf(BirthInput(date, LocalTime.of(23, 29))))
    }

    @Test
    fun `0시부터 23시 30분 전까지와 시각을 모르면 그날이다`() {
        // 0시~0시 29분은 보정하면 전날 23시대지만, 23시 환일로 이미 이 날짜가 시작된 뒤다
        assertEquals(date, JasiRule.dayOf(BirthInput(date, LocalTime.of(0, 0))))
        assertEquals(date, JasiRule.dayOf(BirthInput(date, LocalTime.of(0, 29))))
        assertEquals(date, JasiRule.dayOf(BirthInput(date, LocalTime.of(22, 59))))
        assertEquals(date, JasiRule.dayOf(BirthInput(date, null)))
    }
}
