package com.moun.app.api.saju.engine

import com.moun.app.api.saju.calculation.llm.FakeLlmClient
import com.moun.app.api.saju.calculation.rule.RulePillarCalculator
import com.moun.app.client.sajuontology.EngineReport
import com.moun.app.client.sajuontology.EngineReportRequest
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.EngineTodayRequest
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.client.sajuontology.SajuEngineClient
import com.moun.app.client.sajuontology.error.EngineRejectedException
import com.moun.app.client.sajuontology.error.EngineUnavailableException
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.calculation.ganji.Pillar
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
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EngineProducersTest {
    private val jsonMapper = JsonMapper.builder().build()
    private val input = SajuInput("김하늘", Gender.FEMALE, BirthDate(1979, 12, 23), CalendarType.SOLAR, false, LocalTime.of(12, 35))

    @Test
    fun `분석은 결과 리포트만 부르고 기둥은 서버 규칙으로 계산해 원문과 함께 저장한다`() {
        val client = FakeClient(onReport = { EngineReport.parse(FakeEngine.response("saju-report.json")) })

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
        val client = FakeClient()

        assertThrows<EngineResultException> { producer(client).produce(input, 2027, null) }
        assertTrue(client.reports.isEmpty())
    }

    @Test
    fun `결과 화면의 필수 숫자 칸이 비면 실패한다`() {
        val response = response("saju-report.json")
        ((response["results"]["this_year"]["month_bars"] as ArrayNode)[3] as ObjectNode).putNull("bar_height")
        val client = FakeClient(onReport = { EngineReport.parse(FakeEngine.mapper.writeValueAsString(response)) })

        val failure = assertThrows<EngineResultException> { producer(client).produce(input, 2027, ConcernCategory.WEALTH) }
        assertContains(failure.message!!, "calculation.targetYear.monthlyScores")
    }

    @Test
    fun `추천 소원이 셋이 아니면 실패한다`() {
        val response = response("saju-report.json")
        (response["results"]["recommended_wishes"] as ArrayNode).remove(2)
        val client = FakeClient(onReport = { EngineReport.parse(FakeEngine.mapper.writeValueAsString(response)) })

        val failure = assertThrows<EngineResultException> { producer(client).produce(input, 2027, ConcernCategory.WEALTH) }
        assertContains(failure.message!!, "recommended_wishes")
    }

    @Test
    fun `엔진 예외는 그대로 던져 분석을 실패로 닫는다`() {
        val unavailable = FakeClient(onReport = { throw EngineUnavailableException("잠시 응답 불가") })
        assertThrows<EngineUnavailableException> { producer(unavailable).produce(input, 2027, ConcernCategory.WEALTH) }

        val rejected = FakeClient(onReport = { throw EngineRejectedException("input.schema", "거절") })
        assertThrows<EngineRejectedException> { producer(rejected).produce(input, 2027, ConcernCategory.WEALTH) }
    }

    @Test
    fun `오늘의 운세는 엔진 값과 재료로 쓴 LLM 조언을 합친다`() {
        val client = FakeClient(onToday = { EngineToday.parse(FakeEngine.response("saju-today.json")) })
        val llm = FakeLlmClient(EngineAdviceAnswer(" 집중의 날 ", "오늘은 한 가지 일에 오래 머물러 보세요.", "깊이 몰입할 수 있어요", "약속을 몰아 잡지 마세요"))

        val fortune = EngineDailyFortuneProducer(client, llm)
            .produce(input, ConcernCategory.CAREER, LocalDate.of(2027, 3, 5), Duration.ofSeconds(15))

        assertEquals(Pillar.parse("계미"), fortune.dayPillar)
        assertEquals("방해받지 않고 나만의 작업에 집중하기 좋아요", fortune.headline)
        // 행운 색과 지니면 좋은 것은 지니면 좋은 것 문장, 행운 방향은 방위 이름이다
        assertEquals("검은색", fortune.luckyColor)
        assertEquals("수첩", fortune.luckyItem)
        assertEquals("북쪽", fortune.luckyDirection)
        assertEquals("집중의 날", fortune.advice.adviceTitle)
        assertEquals("engine:saju.today@1.1.0", fortune.calculationEngine)
        assertEquals("career", client.todays.single().concernField)
        val prompt = llm.requests.single()
        assertEquals(EngineAdvicePrompt.PURPOSE, prompt.purpose)
        assertContains(prompt.user, "iljin.cheongan")
        assertFalse("김하늘" in prompt.user)
        assertFalse("1979" in prompt.user)
    }

    @Test
    fun `분야가 없는 회원의 오늘은 기본 분야로 묻는다`() {
        val client = FakeClient(onToday = { EngineToday.parse(FakeEngine.response("saju-today.json")) })

        EngineDailyFortuneProducer(client, FakeLlmClient(EngineAdviceAnswer("제목", "본문", "좋은 점", "조심할 점")))
            .produce(input, null, LocalDate.of(2027, 3, 5), Duration.ofSeconds(15))

        assertEquals("career", client.todays.single().concernField)
    }

    @Test
    fun `엔진 문장이 초고면 null로 두고 채우지 않는다`() {
        val today = response("saju-today.json")
        today["results"]["sentences"].forEach { (it as ObjectNode).putNull("text") }
        (today["results"]["luck"] as ObjectNode).put("direction", "up")
        val client = FakeClient(onToday = { EngineToday.parse(FakeEngine.mapper.writeValueAsString(today)) })

        val fortune = EngineDailyFortuneProducer(client, FakeLlmClient(EngineAdviceAnswer("제목", "본문", "좋은 점", "조심할 점")))
            .produce(input, null, LocalDate.of(2027, 3, 5), Duration.ofSeconds(15))

        assertNull(fortune.headline)
        assertNull(fortune.luckyColor)
        assertNull(fortune.luckyItem)
        assertNull(fortune.luckyDirection)
    }

    @Test
    fun `일진이 다른 날짜면 쓰지 않는다`() {
        val client = FakeClient(onToday = { EngineToday.parse(FakeEngine.response("saju-today.json")) })

        assertThrows<EngineResultException> {
            EngineDailyFortuneProducer(client, FakeLlmClient())
                .produce(input, null, LocalDate.of(2027, 3, 6), Duration.ofSeconds(15))
        }
    }

    @Test
    fun `오늘에서 엔진 예외는 그대로 던진다`() {
        val client = FakeClient(onToday = { throw EngineUnavailableException("잠시 응답 불가") })

        assertThrows<EngineUnavailableException> {
            EngineDailyFortuneProducer(client, FakeLlmClient())
                .produce(input, null, LocalDate.of(2027, 3, 5), Duration.ofSeconds(15))
        }
    }

    private fun producer(client: SajuEngineClient) = EngineSajuAnalysisProducer(client, RulePillarCalculator(), jsonMapper)

    private fun response(example: String): ObjectNode = FakeEngine.example(example)["response"] as ObjectNode

    private class FakeClient(
        val onReport: (EngineReportRequest) -> EngineReport = { error("결과 리포트를 부르지 않는다") },
        val onToday: (EngineTodayRequest) -> EngineToday = { error("오늘을 부르지 않는다") },
    ) : SajuEngineClient {
        val reports = mutableListOf<EngineReportRequest>()
        val todays = mutableListOf<EngineTodayRequest>()

        override fun report(request: EngineReportRequest): EngineReport {
            reports += request
            return onReport(request)
        }

        override fun today(request: EngineTodayRequest): EngineToday {
            todays += request
            return onToday(request)
        }
    }
}
