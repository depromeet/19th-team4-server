package com.moun.app.api.fortune.analysis

import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class DailySajuAnalysisTest {

    @Test
    fun `엔진의 오늘에서 서버가 쓰는 값을 옮기고 오행은 서버 enum으로 바꾼다`() {
        val analysis = DailySajuAnalysis.from(EngineToday.parse(FakeEngine.response("saju-today.json")))

        assertEquals(
            DailySajuAnalysis.Version(
                question = "saju.today@1.1.0",
                knowledgeBaseVersion = "development-2bba41a6213f",
                structureHash = "991dab08e25d365b03aa770f2e0dd31046d22158eaee18c98c3977b8fbb70ad8",
                assetHash = "55d98ff82100",
                wongukFormat = "four-pillars",
            ),
            analysis.version,
        )
        val stem = checkNotNull(analysis.dayPillar?.stem)
        assertEquals(DailySajuAnalysis.Term("ganji:cheongan/gye", "계"), stem.character)
        assertEquals(FiveElement.WATER, stem.element)
        assertEquals(DailySajuAnalysis.Term("saju:sipsin/pyeonin", "편인"), stem.sipsin)
        assertEquals("favorable", stem.effect)
        val timeFlow = checkNotNull(analysis.timeFlow)
        assertEquals(12, timeFlow.sijin.size)
        assertEquals(DailySajuAnalysis.SijinScore(DailySajuAnalysis.Term("ganji:jiji/ja", "자"), "23:30", "01:30", FiveElement.WATER, 89), timeFlow.sijin[0])
        assertEquals(listOf("dawn", "morning", "daytime", "evening", "night"), timeFlow.dayParts.map { it.id })
        assertEquals(DailySajuAnalysis.Luck(FiveElement.WATER, "north"), analysis.luck)
        assertEquals(DailySajuAnalysis.GoodToCarry(FiveElement.WATER, "notebook"), analysis.goodToCarry)
        assertEquals(DailySajuAnalysis.MissionKey(FiveElement.WATER, "active"), analysis.missionKey)
        assertEquals("active", analysis.dayTendency)
        assertEquals("iljin.cheongan", analysis.materials[0].id)
        assertEquals("남들과 다른 관점으로 문제를 바라보는 기운이에요", analysis.materials[0].plainMeaning)
    }

    @Test
    fun `알림과 보류의 칸 경로는 엔진 경로 그대로 둔다`() {
        val analysis = DailySajuAnalysis.from(EngineToday.parse(FakeEngine.response("saju-today-time-unknown.json")))

        assertEquals(
            listOf(DailySajuAnalysis.Notice("three-pillars-basis", listOf("iljin", "time_scores", "mission_key"), listOf("notice.three_pillars_basis"), emptyList())),
            analysis.notices,
        )
        assertEquals("three-pillars", analysis.version?.wongukFormat)
    }
}
