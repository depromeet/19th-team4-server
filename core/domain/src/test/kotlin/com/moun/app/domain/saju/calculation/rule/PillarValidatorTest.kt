package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.PillarFixtures
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PillarValidatorTest {

    // 1990-06-15 10시: 경오 임오 신해 계사
    private val input = BirthInput(LocalDate.of(1990, 6, 15), LocalTime.of(10, 0))
    private val correct = pillars("경오", "임오", "신해", "계사")

    @TestFactory
    fun `표본의 사주팔자는 모두 통과한다`(): List<DynamicTest> = PillarFixtures.all.map { fixture ->
        dynamicTest(fixture.name) {
            val result = assertIs<PillarValidation.Passed>(PillarValidator.validate(fixture.input, fixture.expected))
            assertEquals(fixture.expected, result.pillars)
            assertFalse(result.dayCorrected)
        }
    }

    @Test
    fun `서머타임 시기에 시계 날짜로 구한 일주를 주면 기준 시각의 일주로 고친다`() {
        // 1987-07-01 00:15(UTC+10)는 기준 시각 06-30 22:45라 전날(경술) 해시다
        val input = BirthInput(LocalDate.of(1987, 7, 1), LocalTime.of(0, 15))

        val result = assertIs<PillarValidation.Passed>(PillarValidator.validate(input, pillars("정묘", "병오", "신해", "정해")))
        assertEquals(Pillar.parse("경술"), result.pillars.day)
        assertTrue(result.dayCorrected)
    }

    @Test
    fun `시주의 지지가 출생 시각의 시진이 아니면 실패한다`() {
        // 10시(기준 9시 30분)는 사시인데 오시를 준 답
        val result = PillarValidator.validate(input, correct.copy(hour = Pillar.parse("갑오")))

        assertEquals(listOf(PillarViolation.HOUR_BRANCH_MISMATCH), assertIs<PillarValidation.Failed>(result).violations)
    }

    @Test
    fun `60갑자에 없는 기둥이 있으면 다른 검사 없이 실패한다`() {
        val result = PillarValidator.validate(input, correct.copy(month = Pillar.parse("임축")))

        assertEquals(listOf(PillarViolation.NOT_SEXAGENARY), assertIs<PillarValidation.Failed>(result).violations)
    }

    @Test
    fun `일주만 틀리면 코드로 구한 일주로 고쳐서 통과한다`() {
        // 일주를 임자로 잘못 주고, 시주는 고친 일주(신해) 기준으로 맞다
        val result = PillarValidator.validate(input, correct.copy(day = Pillar.parse("임자")))

        val passed = assertIs<PillarValidation.Passed>(result)
        assertEquals(correct, passed.pillars)
        assertTrue(passed.dayCorrected)
    }

    @Test
    fun `틀린 일주에 맞춘 시주는 고친 일주로 검사해서 걸린다`() {
        // 일간 임이면 사시는 을사지만, 실제 일간은 신이라 계사여야 한다
        val result = PillarValidator.validate(input, correct.copy(day = Pillar.parse("임자"), hour = Pillar.parse("을사")))

        assertEquals(listOf(PillarViolation.HOUR_STEM_MISMATCH), assertIs<PillarValidation.Failed>(result).violations)
    }

    @Test
    fun `시주의 천간이 시두법에 맞지 않으면 실패한다`() {
        val result = PillarValidator.validate(input, correct.copy(hour = Pillar.parse("을사")))

        assertEquals(listOf(PillarViolation.HOUR_STEM_MISMATCH), assertIs<PillarValidation.Failed>(result).violations)
    }

    @Test
    fun `월주의 천간이 월두법에 맞지 않으면 실패한다`() {
        val result = PillarValidator.validate(input, correct.copy(month = Pillar.parse("갑오")))

        assertEquals(listOf(PillarViolation.MONTH_STEM_MISMATCH), assertIs<PillarValidation.Failed>(result).violations)
    }

    @Test
    fun `월지가 절기에 맞지 않아도 월두법이 맞으면 통과한다`() {
        // 6월 15일은 오월(임오)이지만 사월(신사)로 줘도 경년의 월두법에는 맞다
        val result = PillarValidator.validate(input, correct.copy(month = Pillar.parse("신사")))

        assertIs<PillarValidation.Passed>(result)
    }

    @Test
    fun `입춘 무렵이 아닌데 연주가 그해의 간지가 아니면 실패한다`() {
        // 연주를 신미로 주고 월주도 신년의 월두법(갑오)에 맞춘다
        val result = PillarValidator.validate(input, correct.copy(year = Pillar.parse("신미"), month = Pillar.parse("갑오")))

        assertEquals(listOf(PillarViolation.YEAR_PILLAR_MISMATCH), assertIs<PillarValidation.Failed>(result).violations)
    }

    @Test
    fun `2월 1일까지는 앞 해의 간지여야 한다`() {
        val january = BirthInput(LocalDate.of(2024, 2, 1), null)
        val before = pillars("계묘", "을축", SajuTables.dayPillar(january.solarDate).toString(), null)
        val after = pillars("갑진", "정축", SajuTables.dayPillar(january.solarDate).toString(), null)

        assertIs<PillarValidation.Passed>(PillarValidator.validate(january, before))
        assertEquals(
            listOf(PillarViolation.YEAR_PILLAR_MISMATCH),
            assertIs<PillarValidation.Failed>(PillarValidator.validate(january, after)).violations,
        )
    }

    @Test
    fun `입춘 무렵(2월 2일~6일)에는 연주를 검사하지 않는다`() {
        listOf(2, 6).forEach { day ->
            val date = LocalDate.of(2024, 2, day)
            val dayPillar = SajuTables.dayPillar(date).toString()

            assertIs<PillarValidation.Passed>(PillarValidator.validate(BirthInput(date, null), pillars("계묘", "을축", dayPillar, null)))
            assertIs<PillarValidation.Passed>(PillarValidator.validate(BirthInput(date, null), pillars("갑진", "병인", dayPillar, null)))
        }
    }

    @Test
    fun `여러 검사에 걸리면 모두 알려 준다`() {
        val wrong = correct.copy(year = Pillar.parse("신미"), month = Pillar.parse("병오"), hour = Pillar.parse("을사"))

        assertEquals(
            listOf(PillarViolation.HOUR_STEM_MISMATCH, PillarViolation.MONTH_STEM_MISMATCH, PillarViolation.YEAR_PILLAR_MISMATCH),
            assertIs<PillarValidation.Failed>(PillarValidator.validate(input, wrong)).violations,
        )
    }

    @Test
    fun `출생 시각을 모르면 시주 없이 통과한다`() {
        val result = PillarValidator.validate(input.copy(birthTime = null), correct.copy(hour = null))

        assertNull(assertIs<PillarValidation.Passed>(result).pillars.hour)
    }

    @Test
    fun `출생 시각과 시주가 함께 있거나 함께 없지 않으면 실패한다`() {
        val noHour = PillarValidator.validate(input, correct.copy(hour = null))
        val extraHour = PillarValidator.validate(input.copy(birthTime = null), correct)

        assertEquals(listOf(PillarViolation.HOUR_PRESENCE_MISMATCH), assertIs<PillarValidation.Failed>(noHour).violations)
        assertEquals(listOf(PillarViolation.HOUR_PRESENCE_MISMATCH), assertIs<PillarValidation.Failed>(extraHour).violations)
    }

    @Test
    fun `23시 30분 이후 출생은 다음 날 일주와 다음 날 일간으로 정한 자시로 검사한다`() {
        // 1990-06-15 23:30 → 보정 후 23시, 다음 날(06-16) 임자일의 경자시
        val result = PillarValidator.validate(input.copy(birthTime = LocalTime.of(23, 30)), pillars("경오", "임오", "임자", "경자"))

        val passed = assertIs<PillarValidation.Passed>(result)
        assertFalse(passed.dayCorrected)
    }

    @Test
    fun `23시 30분 이후 출생에 당일 일주를 주면 다음 날 일주로 고친다`() {
        // 야자시처럼 일주를 당일(신해)로 준 답. 시주(경자)는 다음 날 일간 기준이라 맞다
        val result = PillarValidator.validate(input.copy(birthTime = LocalTime.of(23, 30)), pillars("경오", "임오", "신해", "경자"))

        val passed = assertIs<PillarValidation.Passed>(result)
        assertEquals(Pillar.parse("임자"), passed.pillars.day)
        assertTrue(passed.dayCorrected)
    }

    @Test
    fun `23시 30분 전 출생은 보정 후 해시라 그날 일주로 검사한다`() {
        // 1990-06-15 23:10 → 보정 후 22:40, 신해일의 기해시
        val result = PillarValidator.validate(input.copy(birthTime = LocalTime.of(23, 10)), pillars("경오", "임오", "신해", "기해"))

        assertFalse(assertIs<PillarValidation.Passed>(result).dayCorrected)
    }

    @Test
    fun `0시 30분 전 출생은 이미 그날이 시작된 자시로 검사한다`() {
        // 1990-06-15 00:10 → 보정 후 전날 23:40이지만 23시 환일로 06-15 신해일의 무자시
        val result = PillarValidator.validate(input.copy(birthTime = LocalTime.of(0, 10)), pillars("경오", "임오", "신해", "무자"))

        assertFalse(assertIs<PillarValidation.Passed>(result).dayCorrected)
    }

    private fun pillars(year: String, month: String, day: String, hour: String?) =
        FourPillars(Pillar.parse(year), Pillar.parse(month), Pillar.parse(day), hour?.let(Pillar::parse))
}
