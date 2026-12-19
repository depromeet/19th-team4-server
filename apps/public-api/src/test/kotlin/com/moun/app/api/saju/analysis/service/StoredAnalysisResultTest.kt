package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.dto.CalculationResult
import com.moun.app.api.saju.analysis.dto.ChangeAspect
import com.moun.app.api.saju.analysis.dto.ConcernTiming
import com.moun.app.api.saju.analysis.dto.GemResult
import com.moun.app.api.saju.analysis.dto.LlmV1BasicCard
import com.moun.app.api.saju.analysis.dto.LlmV1Cards
import com.moun.app.api.saju.analysis.dto.LlmV1ConcernCard
import com.moun.app.api.saju.analysis.dto.LlmV1LackingElementCard
import com.moun.app.api.saju.analysis.dto.LlmV1PastYearCard
import com.moun.app.api.saju.analysis.dto.LlmV1Result
import com.moun.app.api.saju.analysis.dto.LlmV1TargetYearCard
import com.moun.app.api.saju.analysis.dto.PillarResult
import com.moun.app.api.saju.analysis.dto.PillarsResult
import com.moun.app.api.saju.analysis.dto.WishSuggestions
import com.moun.app.api.saju.analysis.dto.YearFlowResult
import com.moun.app.api.saju.analysis.service.ScreenText.PLACEHOLDER
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.entity.ResultFormat
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode
import tools.jackson.module.kotlin.kotlinModule
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class StoredAnalysisResultTest {
    private val jsonMapper = JsonMapper.builder().addModule(kotlinModule()).build()
    private val reader = StoredAnalysisReader(jsonMapper)
    private val pillar = PillarResult(HeavenlyStem.IM, EarthlyBranch.SIN)
    private val flow = YearFlowResult(2027, 50, List(12) { 50 }, 1, 1)
    private val calculation = CalculationResult(
        mapOf("pillars" to "rule:v1", "flow" to "llm:v1"), PillarsResult(pillar, pillar, pillar, null),
        HeavenlyStem.IM, FiveElement.entries.associateWith { 1 }, FiveElement.FIRE, flow, flow,
    )

    @Test
    fun `예전 LLM 결과는 그때 없던 칸을 보류 표시로 채우고 예전 글을 새 칸에 옮긴다`() {
        val stored = LlmV1Result(
            calculation = calculation,
            gem = GemResult("고요한 물의 돌", "차분하게 준비해요"),
            cards = LlmV1Cards(
                LlmV1PastYearCard("지난해", "한 해를 돌아봐요"),
                LlmV1BasicCard("차분해요", "꾸준해요", "쉬어 가요", "믿음직해요", weakness = "결정하기 어려워요"),
                LlmV1TargetYearCard("시작", "준비해요", "실천해요", "천천히 바꿔요", description = "잇는 해예요", motto = "한 걸음씩"),
                LlmV1ConcernCard("차분히 준비해요", listOf("1분기", "2분기", "3분기", "4분기"), "계획", "무리"),
                LlmV1LackingElementCard("쉽게 지쳐요", "산책해요"),
            ),
            wishSuggestions = WishSuggestions(listOf("하나", "둘", "셋")),
        )
        val read = assertIs<StoredAnalysisResult.Llm>(read(ResultFormat.LLM_V1, jsonMapper.writeValueAsString(stored)))
        val screen = read.screen("김하늘")

        assertEquals(FiveElement.FIRE, read.foundationElement)
        assertEquals(calculation, screen.calculation)
        assertEquals("고요한 물의 돌", screen.gem?.title)
        val cards = checkNotNull(screen.cards)
        assertEquals("지난해", cards.pastYear.title)
        assertEquals(PLACEHOLDER, cards.pastYear.lowestMonthNote)
        assertEquals("차분해요", cards.basic.personality)
        assertEquals(listOf(false, false, true), cards.basic.traits.map { it.isCore })
        assertEquals("쉬어 가요", cards.basic.challenge)
        assertEquals("준비해요", cards.targetYear.firstHalfFlow.description)
        assertEquals(PLACEHOLDER, cards.targetYear.firstHalfFlow.title)
        assertEquals("준비해요", cards.targetYear.firstHalf)
        assertEquals(ChangeAspect.entries, cards.targetYear.changes.map { it.aspect })
        assertEquals(listOf("1분기", "2분기", "3분기", "4분기"), cards.concern.quarters.map { it.guidance })
        assertEquals(listOf("계획", PLACEHOLDER, PLACEHOLDER), cards.concern.pursueItems)
        assertEquals("계획", cards.concern.pursue)
        // 예전 풀이에는 분야의 때가 없어 그 자리에 그리던 가장 좋은 시기를 옮긴다
        assertEquals(ConcernTiming("가장 좋은 시기", listOf(calculation.targetYear.bestPeriod)), cards.concern.timing)
        assertEquals(PLACEHOLDER, cards.basic.dayMasterName)
        assertEquals("산책해요", cards.lackingElement.action)
        assertEquals(listOf(PLACEHOLDER, PLACEHOLDER, PLACEHOLDER), cards.lackingElement.effects)
        assertEquals(listOf("하나", "둘", "셋"), screen.wishSuggestions?.main)
        assertEquals(emptyList(), screen.notices)
    }

    @Test
    fun `카드가 없던 예전 LLM 결과는 계산 값만 준다`() {
        val screen = read(ResultFormat.LLM_V1, jsonMapper.writeValueAsString(mapOf("calculation" to calculation))).screen("김하늘")

        assertEquals(calculation, screen.calculation)
        assertNull(screen.cards)
        assertNull(screen.gem)
    }

    @Test
    fun `엔진 결과는 저장한 원문으로 조회할 때마다 결과 화면을 다시 짠다`() {
        val raw = FakeEngine.response("saju-report-career.json")
        val stored = StoredEngineAnalysis(
            version = StoredEngineAnalysis.Version("saju.report@2.3.0", "kb", "s", "a", "FOUR_PILLARS"),
            pillars = PillarsResult(pillar, pillar, pillar, pillar),
            pillarEngine = "rule:v1",
            wishes = listOf("하나", "둘", "셋"),
            raw = jsonMapper.readTree(raw),
        )
        val read = assertIs<StoredAnalysisResult.Engine>(read(ResultFormat.ENGINE_V2, jsonMapper.writeValueAsString(stored)))
        val screen = read.screen("김하늘")

        assertEquals(FiveElement.WATER, read.foundationElement)
        assertEquals(76, screen.calculation.targetYear.flowScore)
        assertEquals(HeavenlyStem.IM, screen.calculation.dayMaster)
        assertEquals("하늘님은 꺼지지 않는 불 기운을 타고나서 더 그랬을 거예요", screen.cards?.basic?.title)
        assertEquals(listOf("하나", "둘", "셋"), screen.wishSuggestions?.main)
    }

    @Test
    fun `엔진이 주춧돌을 보류했으면 소원의 기운이 없다`() {
        val response = FakeEngine.example("saju-report-career.json")["response"] as ObjectNode
        (response["results"] as ObjectNode).putNull("cornerstone")
        val stored = StoredEngineAnalysis(
            version = StoredEngineAnalysis.Version("saju.report@2.3.0", null, null, null, null),
            pillars = PillarsResult(pillar, pillar, pillar, null),
            pillarEngine = "rule:v1",
            wishes = emptyList(),
            raw = response,
        )

        val read = read(ResultFormat.ENGINE_V2, jsonMapper.writeValueAsString(stored))

        assertNull(read.foundationElement)
    }

    private fun read(format: ResultFormat, result: String): StoredAnalysisResult = reader.read(format, result, 2027)
}
