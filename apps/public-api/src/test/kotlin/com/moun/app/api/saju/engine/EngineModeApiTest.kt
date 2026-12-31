package com.moun.app.api.saju.engine

import com.moun.app.api.auth.service.AccessTokenIssuer
import com.moun.app.api.fortune.writer.DailyFortuneDraft
import com.moun.app.api.fortune.writer.DailyFortunePrompt
import com.moun.app.api.fortune.writer.adviceBasisFor
import com.moun.app.api.saju.profile.service.SajuProfileService
import com.moun.app.client.sajuontology.EngineReport
import com.moun.app.client.sajuontology.EngineReportRequest
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.EngineTodayRequest
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.client.sajuontology.SajuEngineClient
import com.moun.app.client.sajuontology.StubSajuEngineClient
import com.moun.app.client.sajuontology.error.EngineFailureException
import com.moun.app.client.sajuontology.error.EngineUnavailableException
import com.moun.app.domain.ReferenceTables
import com.moun.app.domain.auth.entity.SocialAccount
import com.moun.app.domain.auth.repository.SocialAccountRepository
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.fortune.entity.DailyFortune
import com.moun.app.domain.fortune.repository.DailyFortuneRepository
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.domain.saju.entity.ResultFormat
import com.moun.app.domain.saju.entity.SajuAnalysis
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInputSnapshot
import com.moun.app.domain.saju.repository.SajuAnalysisRepository
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.support.testsupport.db.DatabaseCleaner
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.test.context.bean.override.convention.TestBean
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * `saju.generation.mode=ontology`에서 분석과 오늘의 운세가 엔진 경로로 만들어지고, 저장한 형식과 상관없이 결과 화면 모양으로 응답하는지 본다.
 * 실제 엔진과 LLM 대신 스텁 엔진(필요하면 계약 예시 응답)과 가짜 LLM을 쓴다.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["saju.generation.mode=ontology"],
)
@ImportTestcontainers(MySqlTestContainer::class)
class EngineModeApiTest {
    @LocalServerPort private var port: Int = 0
    @Autowired private lateinit var jsonMapper: JsonMapper
    @Autowired private lateinit var dataSource: DataSource
    @Autowired private lateinit var analyses: SajuAnalysisRepository
    @Autowired private lateinit var fortunes: DailyFortuneRepository
    @Autowired private lateinit var members: MemberRepository
    @Autowired private lateinit var socialAccounts: SocialAccountRepository
    @Autowired private lateinit var profiles: SajuProfileService
    @Autowired private lateinit var tokens: AccessTokenIssuer
    @Autowired private lateinit var businessDay: BusinessDay

    @TestBean(name = "springAiLlmClient", methodName = "adviceLlm")
    private lateinit var llmClient: LlmClient

    @TestBean(name = "sajuEngineClient", methodName = "engineClient")
    private lateinit var engineClient: SajuEngineClient

    private val llm get() = llmClient as AdviceLlm
    private val engine get() = engineClient as TestEngine
    private val http = HttpClient.newHttpClient()

    @AfterEach
    fun tearDown() {
        engine.reset()
        llm.calls.set(0)
        DatabaseCleaner(dataSource, ReferenceTables.NAMES).clean()
    }

    @Test
    fun `분석은 결과 리포트로 만들고 결과 화면 모양으로 응답한다`() {
        val key = UUID.randomUUID().toString()
        assertEquals(202, post("/saju/analyses", body(key)).status)

        val done = awaitAnalysis(key)

        assertEquals("COMPLETED", done["status"].asString(), done.toString())
        assertEquals("ENGINE_V2", done["resultFormat"].asString())
        val result = done["result"]
        assertEquals("rule:v1", result["calculation"]["engines"]["pillars"].asString())
        assertEquals("saju.report@2.4.0", result["calculation"]["engines"]["flow"].asString())
        assertEquals(12, result["calculation"]["targetYear"]["monthlyScores"].size())
        assertTrue(result["calculation"]["pastYear"]["flowScore"].isNull)
        assertEquals(5, result["calculation"]["fiveElements"].size())
        assertEquals(3, result["cards"]["basic"]["traits"].size())
        assertTrue(result["cards"]["basic"]["traits"][2]["isCore"].asBoolean())
        assertEquals(4, result["cards"]["concern"]["quarters"].size())
        assertEquals(3, result["wishSuggestions"]["main"].size())
        assertEquals(0, result["wishSuggestions"]["more"].size())
        assertTrue(result["notices"].isArray)
        // 호칭은 응답을 만들 때 채우고, 저장한 원문에는 이름도 호칭도 없다
        assertFalse("{form_of_address}" in result.toString())
        assertTrue("하늘님" in result.toString())
        val stored = analyses.findByRequestKey(key)!!
        assertEquals(ResultFormat.ENGINE_V2, stored.resultFormat)
        assertFalse("김하늘" in stored.result!! || "하늘님" in stored.result!!)
        assertEquals(0, llm.calls.get(), "분석은 LLM을 부르지 않는다")
        assertEquals(1, engine.reports.get())
        assertEquals(0, engine.todays.get())

        val suggestions = get("/saju/analyses/$key/wish-suggestions").body["data"]
        assertEquals(result["wishSuggestions"], suggestions)
    }

    @Test
    fun `계약 예시 리포트의 값을 결과 화면 칸으로 옮긴다`() {
        engine.onReport = { EngineReport.parse(FakeEngine.response("saju-report-career.json")) }
        val key = UUID.randomUUID().toString()
        post("/saju/analyses", body(key))

        val result = awaitAnalysis(key)["result"]

        assertEquals(76, result["calculation"]["targetYear"]["flowScore"].asInt())
        assertEquals("WATER", result["calculation"]["lackingElement"].asString())
        assertEquals(10, result["calculation"]["targetYear"]["bestPeriod"]["startMonth"].asInt())
        assertEquals("익숙한 틀을 깨는 불의 돌", result["gem"]["title"].asString())
        assertEquals("하늘님은 꺼지지 않는 불 기운을 타고나서 더 그랬을 거예요", result["cards"]["basic"]["title"].asString())
        assertEquals("FLOW", result["cards"]["targetYear"]["changes"][0]["aspect"].asString())
        assertEquals("한낮의 뜨거운 태양, 병화", result["cards"]["basic"]["dayMasterName"].asString())
        val timing = result["cards"]["concern"]["timing"]
        assertEquals("취업운이 열리는 때", timing["label"].asString())
        assertEquals(1, timing["periods"].size())
        assertEquals(11 to 12, timing["periods"][0]["startMonth"].asInt() to timing["periods"][0]["endMonth"].asInt())
        assertEquals(
            listOf("가고 싶은 회사에 들어가기", "11–12월에 원서 넣기", "벅찬 일은 주변에 도움 청하기"),
            result["wishSuggestions"]["main"].values().map { it.asString() },
        )
    }

    @Test
    fun `설정을 바꿔도 이미 저장된 LLM_V1 분석은 결과 화면 모양으로 읽는다`() {
        val key = llmAnalysis()

        val data = get("/saju/analyses/$key").body["data"]

        assertEquals("LLM_V1", data["resultFormat"].asString())
        assertEquals("IM", data["result"]["calculation"]["dayMaster"].asString())
        assertTrue(data["result"]["cards"].isNull)
        assertEquals(0, engine.reports.get())
    }

    @Test
    fun `엔진이 실패하면 분석은 FAILED이고 같은 키로 다시 요청하면 엔진으로 다시 만든다`() {
        engine.onReport = { throw EngineFailureException("엔진 500") }
        val key = UUID.randomUUID().toString()

        assertEquals(202, post("/saju/analyses", body(key)).status)
        val failed = awaitAnalysis(key)
        assertEquals("FAILED", failed["status"].asString())
        assertTrue(failed["resultFormat"].isNull)
        assertTrue(failed["result"].isNull)

        engine.reset()
        assertEquals(202, post("/saju/analyses", body(key)).status)
        assertEquals("ENGINE_V2", awaitAnalysis(key)["resultFormat"].asString())
    }

    @Test
    fun `결과 화면의 필수 숫자 칸이 비면 분석은 FAILED다`() {
        engine.onReport = {
            val response = FakeEngine.example("saju-report-career.json")["response"] as ObjectNode
            (response["results"]["last_year"] as ObjectNode).putArray("month_bars")
            EngineReport.parse(FakeEngine.mapper.writeValueAsString(response))
        }
        val key = UUID.randomUUID().toString()

        post("/saju/analyses", body(key))

        assertEquals("FAILED", awaitAnalysis(key)["status"].asString())
    }

    @Test
    fun `엔진 분석을 가져간 회원은 주춧돌 기운으로 소원을 만들고 마이페이지에 결과 화면의 원석 이름이 나온다`() {
        engine.onReport = { EngineReport.parse(FakeEngine.response("saju-report.json")) }
        val memberId = memberWithEngineProfile()

        val current = request("GET", "/me/saju/analysis", memberId).body["data"]
        assertEquals("ENGINE_V2", current["resultFormat"].asString())
        assertEquals(91, current["result"]["calculation"]["targetYear"]["flowScore"].asInt())

        val wish = request("POST", "/wishes", memberId, """{"content":"돈 모으기"}""")
        assertEquals(201, wish.status, wish.raw)
        assertEquals("METAL", wish.body["data"]["wish"]["element"].asString())

        val myPage = request("GET", "/me", memberId).body["data"]["saju"]
        assertEquals("차분히 익혀 나가는 나무의 돌", myPage["gemstoneName"].asString())
        assertEquals(current["result"]["gem"]["summary"].asString(), myPage["gemstoneSummary"].asString())
    }

    @Test
    fun `주춧돌 기운을 보류한 회원은 소원을 만들 수 없다`() {
        engine.onReport = {
            val response = FakeEngine.example("saju-report-career.json")["response"] as ObjectNode
            (response["results"] as ObjectNode).putNull("cornerstone")
            (response["results"]["on_hold"] as ArrayNode).addObject().put("field", "cornerstone").put("partial", false)
                .putArray("reasons").add("time_unknown")
            EngineReport.parse(FakeEngine.mapper.writeValueAsString(response))
        }
        val memberId = memberWithEngineProfile()

        val wish = request("POST", "/wishes", memberId, """{"content":"돈 모으기"}""")

        assertEquals(400, wish.status, wish.raw)
        assertEquals("INVALID_INPUT", wish.body["code"].asString())
    }

    @Test
    fun `오늘의 운세는 엔진 값과 재료로 쓴 LLM 조언으로 만들고 ENGINE_V2로 응답한다`() {
        val memberId = memberWithEngineProfile()
        engine.onToday = { request -> today(request) }

        val first = request("GET", "/fortunes/today", memberId)
        val repeated = request("GET", "/fortunes/today", memberId)

        assertEquals(200, first.status, first.raw)
        assertEquals(first.body, repeated.body)
        val data = first.body["data"]
        assertEquals("ENGINE_V2", data["resultFormat"].asString())
        assertEquals(businessDay.today().toString(), data["fortuneDate"].asString())
        assertEquals("방해받지 않고 나만의 작업에 집중하기 좋아요", data["headline"].asString())
        assertEquals("검은색", data["luckyColor"].asString())
        assertEquals("수첩", data["luckyItem"].asString())
        assertEquals("북쪽", data["luckyDirection"].asString())
        assertEquals("한 가지 일에 오래 머무는 날", data["adviceTitle"].asString())
        // 본문은 근거 문장과 설명 문장을 이은 글이고 호칭 자리표는 읽을 때 채운다
        assertEquals(
            "비와 이슬 같은 계수의 날이에요. 하늘님에게 잘 맞아서 한 가지 일에 머물기 좋아요. 알림을 잠시 꺼 두고 한 시간씩 끊어 일해 보세요.",
            data["adviceBody"].asString(),
        )
        // 화면이 읽는 여섯 구간은 시진 점수를 겹친 시간만큼 평균한 값이다
        assertEquals(
            mapOf("새벽" to 86, "아침" to 84, "오전" to 79, "낮" to 79, "저녁" to 79, "밤" to 87),
            data["timeScores"].propertyNames().associateWith { data["timeScores"][it].asInt() },
        )
        assertEquals(12, data["timeFlow"]["sijin"].size())
        assertEquals(5, data["timeFlow"]["dayParts"].size())
        assertEquals(84, data["timeFlow"]["dayBaseScore"].asInt())
        assertEquals("WATER", data["iljin"]["stem"]["element"].asString())
        assertEquals("north", data["luck"]["direction"].asString())
        assertEquals("notebook", data["goodToCarry"]["item"].asString())
        assertEquals(0, data["onHold"].size())
        assertEquals(1, llm.calls.get())
        assertEquals(1, engine.todays.get())
        val stored = fortunes.findAll().single()
        assertEquals(ResultFormat.ENGINE_V2, stored.resultFormat)
        assertEquals("engine:saju.today@1.1.0", stored.calculationEngine)
        assertFalse("김하늘" in stored.engineSnapshot!!)
        assertFalse("김하늘" in stored.analysis!!)
    }

    @Test
    fun `스텁 엔진으로도 오늘의 운세를 만든다`() {
        val memberId = memberWithEngineProfile()

        val response = request("GET", "/fortunes/today", memberId)

        assertEquals(200, response.status, response.raw)
        val data = response.body["data"]
        assertEquals("ENGINE_V2", data["resultFormat"].asString())
        assertTrue(data["headline"].asString().startsWith("[stub]"))
        assertEquals(6, data["timeScores"].size())
        assertEquals(12, data["timeFlow"]["sijin"].size())
    }

    @Test
    fun `정해지지 않은 오늘 값은 null로 두고 onHold로 알린다`() {
        val memberId = memberWithEngineProfile()
        engine.onToday = { request ->
            today(request) { results ->
                (results["time_scores"]["sijin"][0] as ObjectNode).putNull("score")
                results["sentences"].forEach { if (it["field"].asString() == "headline") (it as ObjectNode).putNull("text") }
                (results["on_hold"] as ArrayNode).addObject().put("field", "time_scores.sijin").put("partial", false)
                    .putArray("reasons").add("boundary_jasi")
            }
        }

        val data = request("GET", "/fortunes/today", memberId).body["data"]

        assertTrue(data["headline"].isNull)
        assertTrue(data["timeFlow"]["sijin"][0]["score"].isNull)
        // 자시(23:30–01:30)가 빠지면 자시와 겹치는 새벽과 밤만 정하지 못한다
        assertTrue(data["timeScores"]["새벽"].isNull)
        assertTrue(data["timeScores"]["밤"].isNull)
        assertEquals(84, data["timeScores"]["아침"].asInt())
        assertEquals("timeFlow.sijin", data["onHold"][0]["field"].asString())
        assertEquals("boundary_jasi", data["onHold"][0]["reasons"][0].asString())
        assertFalse(data["onHold"][0]["partial"].asBoolean())
    }

    @Test
    fun `엔진이 잠시 응답하지 못하면 503 FORTUNE_NOT_READY이고 엔진이 실패하면 500이다`() {
        val memberId = memberWithEngineProfile()
        engine.onToday = { throw EngineUnavailableException("잠시 응답 불가") }

        val unavailable = request("GET", "/fortunes/today", memberId)

        assertEquals(503, unavailable.status, unavailable.raw)
        assertEquals("FORTUNE_NOT_READY", unavailable.body["code"].asString())

        engine.onToday = { throw EngineFailureException("엔진 500") }
        val failed = request("GET", "/fortunes/today", memberId)

        assertEquals(500, failed.status, failed.raw)
        assertEquals("INTERNAL_ERROR", failed.body["code"].asString())
        assertEquals(0L, fortunes.count())
        assertEquals(0, llm.calls.get())
    }

    @Test
    fun `설정을 바꿔도 이미 저장된 LLM_V1 운세는 LLM_V1 모양으로 읽는다`() {
        val memberId = memberWithEngineProfile()
        val text = DailyFortuneText("예전 운세", "정리하기", "천천히 정리해 보세요.", "정리", "서두르기", "책", "초록", "동쪽")
        fortunes.saveAndFlush(DailyFortune(memberId, businessDay.today(), "갑자", """{"아침":70}""", text, "llm:v3"))

        val data = request("GET", "/fortunes/today", memberId).body["data"]

        assertEquals("LLM_V1", data["resultFormat"].asString())
        assertEquals(70, data["timeScores"]["아침"].asInt())
        assertEquals("예전 운세", data["headline"].asString())
        assertTrue(data["iljin"].isNull)
        assertTrue(data["onHold"].isNull)
        assertEquals(0, engine.todays.get())
    }

    private fun memberWithEngineProfile(): Long {
        val key = UUID.randomUUID().toString()
        post("/saju/analyses", body(key))
        check(awaitAnalysis(key)["status"].asString() == "COMPLETED")
        val memberId = members.saveAndFlush(Member()).id
        socialAccounts.saveAndFlush(SocialAccount(memberId, "KAKAO", key))
        profiles.claim(memberId, key)
        return memberId
    }

    private fun llmAnalysis(): String {
        val key = UUID.randomUUID().toString()
        val snapshot = SajuInputSnapshot("김하늘", Gender.FEMALE, "2001-01-18", CalendarType.SOLAR, false, null)
        val analysis = analyses.saveAndFlush(SajuAnalysis(key, ConcernCategory.CAREER, 2027, snapshot, LocalDateTime.now()))
        val flow = """{"year":2027,"flowScore":82,"monthlyScores":[40,41,42,43,44,90,45,46,47,48,49,50],"bestMonth":6,"lowestMonth":1}"""
        val result = """{"calculation":{"engines":{"pillars":"rule:v1","flow":"llm:v1"},""" +
            """"pillars":{"year":{"stem":"SIN","branch":"SA"},"month":{"stem":"GI","branch":"CHUK"},"day":{"stem":"IM","branch":"SIN"},"hour":null},""" +
            """"dayMaster":"IM","fiveElements":{"WOOD":0,"FIRE":0,"EARTH":2,"METAL":2,"WATER":2},"lackingElement":"FIRE",""" +
            """"pastYear":${flow.replace("2027", "2026")},"targetYear":$flow}}"""
        analyses.complete(analysis.id, analysis.attempt, result, LocalDateTime.now())
        return key
    }

    private fun awaitAnalysis(key: String): JsonNode =
        generateSequence { get("/saju/analyses/$key").body["data"] }
            .onEach { Thread.sleep(30) }
            .take(200)
            .first { it["status"].asString() != AnalysisStatus.PENDING.name }

    private fun body(key: String) =
        """{"requestKey":"$key","name":"김하늘","gender":"FEMALE","birthDate":"2001-01-18",""" +
            """"calendarType":"SOLAR","leapMonth":false,"birthTime":"21:05","concernCategory":"WEALTH"}"""

    private data class Result(val status: Int, val body: JsonNode, val raw: String)

    private fun get(path: String) = request("GET", path)

    private fun post(path: String, json: String) = request("POST", path, json = json)

    private fun request(method: String, path: String, memberId: Long? = null, json: String? = null): Result {
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port$path"))
            .method(method, json?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody())
            .header("Content-Type", "application/json")
            .timeout(Duration.ofSeconds(20))
            .apply { memberId?.let { header("Authorization", "Bearer ${tokens.issue(it)}") } }
            .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        return Result(response.statusCode(), jsonMapper.readTree(response.body()), response.body())
    }

    /** 오늘 계약 예시를 요청한 날짜로 바꿔 돌려준다 */
    private fun today(request: EngineTodayRequest, edit: (ObjectNode) -> Unit = {}): EngineToday {
        val response = FakeEngine.example("saju-today.json")["response"] as ObjectNode
        val results = response["results"] as ObjectNode
        (results["iljin"] as ObjectNode).put("date", request.date.toString())
        edit(results)
        return EngineToday.parse(FakeEngine.mapper.writeValueAsString(response))
    }

    /** 엔진 재료로 쓰는 조언만 답한다. 분석에서 LLM을 부르면 실패한다 */
    class AdviceLlm : LlmClient {
        val calls = AtomicInteger()

        override fun <T : Any> generate(request: LlmRequest, responseType: Class<T>): T {
            check(request.purpose == DailyFortunePrompt.PURPOSE) { "엔진 경로에서 부르지 않는 LLM: ${request.purpose}" }
            calls.incrementAndGet()
            return responseType.cast(
                DailyFortuneDraft(
                    "한 가지 일에 오래 머무는 날",
                    adviceBasisFor(request.user, "한 가지 일에 머물기 좋아요."),
                    "알림을 잠시 꺼 두고 한 시간씩 끊어 일해 보세요.",
                    "깊이 몰입해 끝내기",
                    "약속을 한꺼번에 몰아 잡기",
                ),
            )
        }
    }

    /** 기본은 스텁 엔진이다. 테스트마다 답을 바꿔 예시 응답이나 실패를 돌려준다 */
    class TestEngine : SajuEngineClient {
        private val stub = StubSajuEngineClient()
        val reports = AtomicInteger()
        val todays = AtomicInteger()

        @Volatile var onReport: (EngineReportRequest) -> EngineReport = stub::report
        @Volatile var onToday: (EngineTodayRequest) -> EngineToday = stub::today

        override fun report(request: EngineReportRequest): EngineReport {
            reports.incrementAndGet()
            return onReport(request)
        }

        override fun today(request: EngineTodayRequest): EngineToday {
            todays.incrementAndGet()
            return onToday(request)
        }

        fun reset() {
            onReport = stub::report
            onToday = stub::today
            reports.set(0)
            todays.set(0)
        }
    }

    companion object {
        @JvmStatic
        fun adviceLlm(): LlmClient = AdviceLlm()

        @JvmStatic
        fun engineClient(): SajuEngineClient = TestEngine()
    }
}
