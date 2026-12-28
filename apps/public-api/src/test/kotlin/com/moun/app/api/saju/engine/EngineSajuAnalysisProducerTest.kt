package com.moun.app.api.saju.engine

import com.moun.app.api.saju.calculation.rule.RulePillarCalculator
import com.moun.app.client.sajuontology.EngineReport
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.client.sajuontology.FakeSajuEngineClient
import com.moun.app.client.sajuontology.SajuEngineClient
import com.moun.app.client.sajuontology.error.EngineRejectedException
import com.moun.app.client.sajuontology.error.EngineUnavailableException
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.entity.ResultFormat
import com.moun.app.domain.saju.input.BirthDate
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInput
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode
import java.time.LocalTime
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EngineSajuAnalysisProducerTest {
    private val jsonMapper = JsonMapper.builder().build()
    private val input = SajuInput("김하늘", Gender.FEMALE, BirthDate(1979, 12, 23), CalendarType.SOLAR, false, LocalTime.of(12, 35))

    @Test
    fun `분석은 결과 리포트만 부르고 기둥은 서버 규칙으로 계산해 원문과 함께 저장한다`() {
        val client = FakeSajuEngineClient(onReport = { EngineReport.parse(FakeEngine.response("saju-report.json")) })

        val stored = producer(client).produce(input, 2027, ConcernCategory.WEALTH)

        val request = client.reports.single()
        assertEquals(2027, request.year)
        assertEquals("wealth", request.concernField)
        assertTrue(client.todays.isEmpty())
        assertEquals(ResultFormat.ENGINE_V2, stored.format)
        assertEquals("rule:v1", stored.pillarEngine)
        // 1979-12-23 12:35는 기미년 병자월 갑신일 경오시다
        assertEquals(HeavenlyStem.GI, stored.pillars.year.stem)
        assertEquals(EarthlyBranch.MI, stored.pillars.year.branch)
        assertEquals(HeavenlyStem.GAP, stored.pillars.day.stem)
        assertEquals("saju.report@2.3.0", stored.version.question)
        assertEquals("four-pillars", stored.version.wongukFormat)
        assertEquals(3, stored.wishes.size)
        assertEquals(FakeEngine.mapper.readTree(FakeEngine.response("saju-report.json")), stored.raw)
        assertFalse("김하늘" in jsonMapper.writeValueAsString(stored))
    }

    @Test
    fun `고민 분야가 없으면 엔진을 부르지 않고 실패한다`() {
        val client = FakeSajuEngineClient()

        assertThrows<EngineResultException> { producer(client).produce(input, 2027, null) }
        assertTrue(client.reports.isEmpty())
    }

    @Test
    fun `결과 화면의 필수 숫자 칸이 비면 실패한다`() {
        val response = response("saju-report.json")
        ((response["results"]["this_year"]["month_bars"] as ArrayNode)[3] as ObjectNode).putNull("bar_height")
        val client = FakeSajuEngineClient(onReport = { EngineReport.parse(FakeEngine.mapper.writeValueAsString(response)) })

        val failure = assertThrows<EngineResultException> { producer(client).produce(input, 2027, ConcernCategory.WEALTH) }
        assertContains(failure.message!!, "calculation.targetYear.monthlyScores")
    }

    @Test
    fun `추천 소원이 셋이 아니면 실패한다`() {
        val response = response("saju-report.json")
        (response["results"]["recommended_wishes"] as ArrayNode).remove(2)
        val client = FakeSajuEngineClient(onReport = { EngineReport.parse(FakeEngine.mapper.writeValueAsString(response)) })

        val failure = assertThrows<EngineResultException> { producer(client).produce(input, 2027, ConcernCategory.WEALTH) }
        assertContains(failure.message!!, "recommended_wishes")
    }

    @Test
    fun `엔진 예외는 그대로 던져 분석을 실패로 닫는다`() {
        val unavailable = FakeSajuEngineClient(onReport = { throw EngineUnavailableException("잠시 응답 불가") })
        assertThrows<EngineUnavailableException> { producer(unavailable).produce(input, 2027, ConcernCategory.WEALTH) }

        val rejected = FakeSajuEngineClient(onReport = { throw EngineRejectedException("input.schema", "거절") })
        assertThrows<EngineRejectedException> { producer(rejected).produce(input, 2027, ConcernCategory.WEALTH) }
    }

    private fun producer(client: SajuEngineClient) = EngineSajuAnalysisProducer(client, RulePillarCalculator(), jsonMapper)

    private fun response(example: String): ObjectNode = FakeEngine.example(example)["response"] as ObjectNode
}
