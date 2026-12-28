package com.moun.app.client.sajuontology

import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class StubSajuEngineClientTest {

    private val stub = StubSajuEngineClient()

    @Test
    fun `같은 요청에는 늘 같은 응답이고 요청이 다르면 값이 달라진다`() {
        val request = EngineReportRequest("request-1", 2027, BIRTH, "career")

        assertEquals(stub.report(request).raw, StubSajuEngineClient().report(request).raw)
        assertNotEquals(
            stub.report(request).thisYear?.monthBars,
            stub.report(request.copy(birth = BIRTH.copy(date = "1990-01-02"))).thisYear?.monthBars,
        )
        val today = EngineTodayRequest("request-1", LocalDate.of(2027, 3, 5), BIRTH, "career")
        assertEquals(stub.today(today).raw, stub.today(today).raw)
    }

    @Test
    fun `일진은 날짜에서 60갑자 차례로 구한다`() {
        val today = stub.today(EngineTodayRequest("request-1", LocalDate.of(2027, 3, 5), BIRTH, "career"))

        assertEquals("ganji:cheongan/gye", today.iljin?.cheongan?.character?.id)
        assertEquals("ganji:jiji/mi", today.iljin?.jiji?.character?.id)
        assertEquals(LocalDate.of(2027, 3, 5), today.iljin?.date)
        assertEquals(EngineOhaeng.SU, today.iljin?.cheongan?.ohaeng)
        assertEquals("saju.today@1.2.0", today.version.question)
        assertEquals(12, today.timeScores?.sijin?.size)
        assertEquals(5, today.timeScores?.dayParts?.size)
        assertTrue(today.sentences.all.all { it.text!!.startsWith("[stub]") })
        assertNotNull(today.luck?.direction)
    }

    @Test
    fun `결과 리포트는 필수 숫자를 모두 채우고 추천 소원은 분야 공통 소원 셋이다`() {
        val report = stub.report(EngineReportRequest("request-1", 2027, BIRTH, "wealth"))

        assertEquals("saju.report@2.4.0", report.version.question)
        assertNotNull(report.hero?.flowScore)
        assertNotNull(report.hero.energyToFill)
        assertNotNull(report.cornerstone)
        assertEquals(12, report.lastYear?.monthBars?.mapNotNull { it.barHeight }?.size)
        assertEquals(12, report.thisYear?.monthBars?.mapNotNull { it.barHeight }?.size)
        assertEquals(4, report.concern?.periods?.mapNotNull { it?.average }?.size)
        assertEquals(5, report.lackingEnergy?.distribution?.mapNotNull { it.count }?.size)
        assertEquals(
            listOf("wish.concern_wide.wealth.first", "wish.concern_wide.wealth.second", "wish.concern_wide.wealth.third"),
            report.recommendedWishes.map { it.key },
        )
        assertTrue(report.recommendedWishes.all { report.sentences.byKey(it.key)!!.text!!.length <= 18 })
        assertTrue(report.sentences.all.all { it.text!!.startsWith("[stub]") })
    }

    @Test
    fun `결과 리포트는 비유 세 줄, 맺음 두 줄, 들어오는 기운 이야기 세 문장을 낸다`() {
        val sentences = stub.report(EngineReportRequest("request-1", 2027, BIRTH, "wealth")).sentences

        assertEquals(listOf("one", "two", "three"), sentences.of("innate_self.core_energy.metaphor").map { it.selectedBy["ordinal"] })
        assertEquals(listOf("one", "two"), sentences.of("innate_self.closing").map { it.selectedBy["ordinal"] })
        listOf("arrival", "meeting", "outcome").forEach { part ->
            assertEquals("wealth", sentences.of("this_year.incoming_energy.$part").single().selectedBy["concern-category"])
        }
    }

    @Test
    fun `시각을 모르면 여섯 글자 알림을 싣고 서비스 기준 옵션을 켜면 좋은 것 목록을 낸다`() {
        val unknown = BIRTH.copy(time = null)

        val report = StubSajuEngineClient(serviceStandard = true).report(EngineReportRequest("request-1", 2027, unknown, "health"))

        assertEquals("three-pillars", report.version.wongukFormat)
        assertEquals(listOf("notice.may_change", "notice.six_characters.bars"), report.notices.single().sentences)
        assertEquals(3, report.concern?.goodFor?.size)
        assertEquals(3, report.concern?.carefulWith?.size)
    }

    private companion object {
        val BIRTH = EngineBirth("1990-01-01", LocalTime.of(10, 0), EngineCalendar.SOLAR, false, EngineSex.FEMALE)
    }
}
