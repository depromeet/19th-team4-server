package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.PillarFixtures
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import java.time.LocalDate
import kotlin.test.assertEquals

class SajuTablesTest {

    @Test
    fun `기준일의 일주를 구한다`() {
        assertEquals("갑술", SajuTables.dayPillar(LocalDate.of(1900, 1, 1)).toString())
        assertEquals("갑자", SajuTables.dayPillar(LocalDate.of(1949, 10, 1)).toString())
        assertEquals("무오", SajuTables.dayPillar(LocalDate.of(2000, 1, 1)).toString())
    }

    @Test
    fun `일주는 하루에 한 칸씩 가고 60일마다 돌아온다`() {
        val day = LocalDate.of(2026, 12, 10)

        assertEquals(SajuTables.dayPillar(day).sexagenaryIndex + 1, SajuTables.dayPillar(day.plusDays(1)).sexagenaryIndex)
        assertEquals(SajuTables.dayPillar(day), SajuTables.dayPillar(day.plusDays(60)))
    }

    @TestFactory
    fun `표본의 일주를 모두 맞힌다`(): List<DynamicTest> = PillarFixtures.all.map { fixture ->
        dynamicTest(fixture.name) {
            // 23시 30분 이후 출생은 자시 규칙으로 다음 날 일주다
            assertEquals(fixture.expected.day, SajuTables.dayPillar(JasiRule.dayOf(fixture.input)))
        }
    }

    @Test
    fun `그해의 간지를 구한다`() {
        assertEquals("갑자", SajuTables.yearPillar(1984).toString())
        assertEquals("경진", SajuTables.yearPillar(2000).toString())
        assertEquals("병오", SajuTables.yearPillar(2026).toString())
        assertEquals("정미", SajuTables.yearPillar(2027).toString())
    }

    @Test
    fun `시두법으로 자시의 천간을 구한다`() {
        val expected = mapOf("갑" to "갑", "기" to "갑", "을" to "병", "경" to "병", "병" to "무", "신" to "무", "정" to "경", "임" to "경", "무" to "임", "계" to "임")

        expected.forEach { (day, hour) ->
            assertEquals(hour, SajuTables.hourStem(HeavenlyStem.fromKorean(day), EarthlyBranch.JA).korean, "일간 $day")
        }
        assertEquals(HeavenlyStem.EUL, SajuTables.hourStem(HeavenlyStem.GAP, EarthlyBranch.CHUK))
        assertEquals(HeavenlyStem.EUL, SajuTables.hourStem(HeavenlyStem.GAP, EarthlyBranch.HAE))
    }

    @Test
    fun `월두법으로 인월의 천간을 구한다`() {
        val expected = mapOf("갑" to "병", "기" to "병", "을" to "무", "경" to "무", "병" to "경", "신" to "경", "정" to "임", "임" to "임", "무" to "갑", "계" to "갑")

        expected.forEach { (year, month) ->
            assertEquals(month, SajuTables.monthStem(HeavenlyStem.fromKorean(year), EarthlyBranch.IN).korean, "연간 $year")
        }
        // 갑년은 병인월에서 시작해 정축월로 끝난다
        assertEquals(HeavenlyStem.JEONG, SajuTables.monthStem(HeavenlyStem.GAP, EarthlyBranch.CHUK))
        assertEquals(HeavenlyStem.BYEONG, SajuTables.monthStem(HeavenlyStem.GAP, EarthlyBranch.JA))
    }

    @Test
    fun `오행을 여덟 글자로 센다`() {
        // 경오 임오 신해 계사: 금 화 / 수 화 / 금 수 / 수 화
        val pillars = pillars("경오", "임오", "신해", "계사")

        assertEquals(
            mapOf(FiveElement.WOOD to 0, FiveElement.FIRE to 3, FiveElement.EARTH to 0, FiveElement.METAL to 2, FiveElement.WATER to 3),
            SajuTables.fiveElements(pillars),
        )
    }

    @Test
    fun `시주가 없으면 오행을 여섯 글자로 센다`() {
        val counts = SajuTables.fiveElements(pillars("무진", "경신", "임인", null))

        assertEquals(6, counts.values.sum())
        assertEquals(mapOf(FiveElement.WOOD to 1, FiveElement.FIRE to 0, FiveElement.EARTH to 2, FiveElement.METAL to 2, FiveElement.WATER to 1), counts)
    }

    @Test
    fun `부족한 기운은 개수가 가장 적은 오행이다`() {
        // 갑자 병인 무진 갑인: 목 4, 화 1, 토 2, 금 0, 수 1
        assertEquals(FiveElement.METAL, SajuTables.lackingElement(pillars("갑자", "병인", "무진", "갑인")))
    }

    @Test
    fun `가장 적은 오행이 여럿이면 목화토금수 순서에서 앞의 것을 고른다`() {
        // 경오 임오 신해 계사: 목 0, 토 0
        assertEquals(FiveElement.WOOD, SajuTables.lackingElement(pillars("경오", "임오", "신해", "계사")))
        // 무진 경신 임인: 화 0만 가장 적다
        assertEquals(FiveElement.FIRE, SajuTables.lackingElement(pillars("무진", "경신", "임인", null)))
    }

    private fun pillars(year: String, month: String, day: String, hour: String?) =
        FourPillars(Pillar.parse(year), Pillar.parse(month), Pillar.parse(day), hour?.let(Pillar::parse))
}
