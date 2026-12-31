package com.moun.app.api.fortune

import com.moun.app.api.auth.service.AccessTokenIssuer
import com.moun.app.api.fortune.service.DailyFortuneService
import com.moun.app.api.saju.calculation.llm.dailyFlowAnswer
import com.moun.app.api.saju.profile.service.SajuProfileReader
import com.moun.app.api.saju.analysis.dto.CalculationResult
import com.moun.app.api.saju.analysis.dto.PillarResult
import com.moun.app.api.saju.analysis.dto.PillarsResult
import com.moun.app.api.saju.analysis.dto.LlmV1Result
import com.moun.app.api.saju.analysis.dto.YearFlowResult
import com.moun.app.api.saju.analysis.service.StoredAnalysisResult
import com.moun.app.api.saju.analysis.service.StoredEngineAnalysis
import com.moun.app.client.sajuontology.EngineReport
import com.moun.app.api.fortune.writer.DailyFortuneDraft
import com.moun.app.api.fortune.writer.DailyFortunePrompt
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.api.saju.profile.service.SajuProfileView
import com.moun.app.domain.ReferenceTables
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.entity.ResultFormat
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInputSnapshot
import com.moun.app.domain.fortune.entity.DailyFortune
import com.moun.app.domain.fortune.repository.DailyFortuneRepository
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.calculation.rule.SajuTables
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.infra.ai.LlmTimeoutException
import com.moun.app.support.testsupport.db.DatabaseCleaner
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.convention.TestBean
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// 설정은 LLM 경로로 두고, 엔진 분석만 있는 회원의 운세가 엔진으로 만들어지는 것도 함께 본다
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = ["saju.generation.mode=llm"])
@ImportTestcontainers(MySqlTestContainer::class)
class DailyFortuneApiTest {
    @LocalServerPort private var port: Int = 0
    @Autowired private lateinit var jsonMapper: JsonMapper
    @Autowired private lateinit var dataSource: DataSource
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var members: MemberRepository
    @Autowired private lateinit var fortunes: DailyFortuneRepository
    @Autowired private lateinit var tokenIssuer: AccessTokenIssuer
    @Autowired private lateinit var service: DailyFortuneService
    @Autowired private lateinit var transactionManager: PlatformTransactionManager

    @MockitoSpyBean
    private lateinit var profiles: SajuProfileReader

    @TestBean(name = "clock", methodName = "testClock")
    private lateinit var clock: Clock

    @TestBean(name = "springAiLlmClient", methodName = "testLlm")
    private lateinit var llmClient: LlmClient

    private val testClock get() = clock as TestClock
    private val llm get() = llmClient as TestLlm
    private val http = HttpClient.newHttpClient()

    @AfterEach
    fun clean() {
        testClock.now = BEFORE_MIDNIGHT
        llm.reset()
        DatabaseCleaner(dataSource, ReferenceTables.NAMES).clean()
    }

    @Test
    fun `같은 날짜에는 저장된 운세를 반환하고 서울 자정이 지나면 다시 만든다`() {
        val member = memberWithProfile()
        val first = get(member.id)
        val repeated = get(member.id)
        assertEquals(200, first.statusCode(), first.body())
        assertEquals(200, repeated.statusCode(), repeated.body())
        assertEquals(jsonMapper.readTree(first.body()), jsonMapper.readTree(repeated.body()))
        assertEquals(1, llm.calls.get())

        val firstDate = LocalDate.of(2027, 3, 1)
        val firstData = jsonMapper.readTree(first.body())["data"]
        assertEquals(firstDate.toString(), firstData["fortuneDate"].asString())
        assertEquals(SajuTables.dayPillar(firstDate).toString(), firstData["dayPillar"].asString())
        assertEquals("운세 1", firstData["headline"].asString())
        assertEquals(
            mapOf("새벽" to 45, "아침" to 70, "오전" to 65, "낮" to 55, "저녁" to 80, "밤" to 40),
            firstData["timeScores"].propertyNames().associateWith { firstData["timeScores"][it].asInt() },
        )
        assertEquals("정리하기", firstData["adviceTitle"].asString())
        assertEquals("천천히 정리해 보세요.", firstData["adviceBody"].asString())
        assertEquals("정리", firstData["goodPoint"].asString())
        assertEquals("서두르기", firstData["cautionPoint"].asString())
        assertEquals("책", firstData["luckyItem"].asString())
        assertEquals("초록", firstData["luckyColor"].asString())
        assertEquals("동쪽", firstData["luckyDirection"].asString())
        val stored = checkNotNull(fortunes.findByMemberIdAndFortuneDate(member.id, firstDate))
        assertEquals("llm:v3", stored.calculationEngine)
        assertEquals(70, jsonMapper.readTree(stored.timeScores)["아침"].asInt())
        assertEquals(ResultFormat.LLM_V1, stored.resultFormat)
        assertEquals("LLM_V1", firstData["resultFormat"].asString())
        assertTrue(firstData["iljin"].isNull)
        assertEquals("정리하기", stored.text.adviceTitle)

        testClock.now = BEFORE_MIDNIGHT.plusSeconds(1)
        val next = get(member.id)
        assertEquals(200, next.statusCode(), next.body())
        assertEquals("2027-03-02", jsonMapper.readTree(next.body())["data"]["fortuneDate"].asString())
        assertEquals(2, llm.calls.get())
        assertEquals(2L, fortunes.count())
    }

    @Test
    fun `기존 4구간 운세는 다시 생성하지 않고 저장된 그대로 응답한다`() {
        val member = memberWithProfile()
        val date = LocalDate.of(2027, 3, 1)
        val scores = mapOf("아침" to 70, "낮" to 55, "저녁" to 80, "밤" to 40)
        val text = checkNotNull(dailyFlowAnswer().toReading()).text
        fortunes.saveAndFlush(DailyFortune(member.id, date, SajuTables.dayPillar(date).toString(), jsonMapper.writeValueAsString(scores), text, "llm:v2"))

        val response = get(member.id)

        assertEquals(200, response.statusCode(), response.body())
        val returned = jsonMapper.readTree(response.body())["data"]["timeScores"]
        assertEquals(scores, returned.propertyNames().associateWith { returned[it].asInt() })
        assertEquals(0, llm.calls.get())
    }

    @Test
    fun `동시에 생성한 요청은 먼저 커밋된 운세를 함께 받는다`() {
        val member = memberWithProfile()
        llm.firstCalls = CountDownLatch(2)

        val first = http.sendAsync(request(member.id), HttpResponse.BodyHandlers.ofString())
        val second = http.sendAsync(request(member.id), HttpResponse.BodyHandlers.ofString())
        val responses = listOf(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS))

        responses.forEach { assertEquals(200, it.statusCode(), it.body()) }
        assertEquals(jsonMapper.readTree(responses[0].body()), jsonMapper.readTree(responses[1].body()))
        assertEquals(2, llm.calls.get())
        assertEquals(1L, fortunes.count())
    }

    @Test
    fun `생성하는 동안 회원이 탈퇴하면 401이고 운세를 저장하지 않는다`() {
        val member = memberWithProfile()
        llm.onCall = { jdbc.update("UPDATE member SET withdrawn_at = NOW() WHERE id = ?", member.id) }

        val response = get(member.id)

        assertEquals(401, response.statusCode(), response.body())
        assertEquals("INVALID_ACCESS_TOKEN", jsonMapper.readTree(response.body())["code"].asString())
        assertEquals(0L, fortunes.count())
    }

    @Test
    fun `시간 초과는 500을 반환하고 다음 요청에서 다시 생성한다`() {
        val member = memberWithProfile()
        llm.timeoutFirst = true

        val failed = get(member.id)
        assertEquals(500, failed.statusCode(), failed.body())
        assertEquals("INTERNAL_ERROR", jsonMapper.readTree(failed.body())["code"].asString())
        assertEquals(0L, fortunes.count())

        val retried = get(member.id)
        assertEquals(200, retried.statusCode(), retried.body())
        assertEquals(2, llm.calls.get())
        assertEquals(1L, fortunes.count())
    }

    @Test
    fun `인증이 없거나 사주 프로필이 없으면 운세를 생성하지 않는다`() {
        val member = members.save(Member())
        val anonymous = get()
        assertEquals(401, anonymous.statusCode(), anonymous.body())

        val missing = get(member.id)
        assertEquals(404, missing.statusCode(), missing.body())
        assertEquals("SAJU_PROFILE_NOT_FOUND", jsonMapper.readTree(missing.body())["code"].asString())
        assertEquals(0, llm.calls.get())
    }

    @Test
    fun `호출자가 정한 날짜를 쓰고 운세 저장은 호출자 트랜잭션과 독립적이다`() {
        val member = memberWithProfile()
        val date = LocalDate.of(2027, 2, 28)
        val view = TransactionTemplate(transactionManager).execute { tx ->
            service.getOrCreate(member.id, date).also { tx.setRollbackOnly() }
        }

        checkNotNull(view)
        assertEquals(date, view.fortuneDate)
        assertEquals(view.summary, fortunes.findByMemberIdAndFortuneDate(member.id, date)?.text?.headline)
    }

    private fun memberWithProfile(): Member {
        val member = members.save(Member())
        val pillar = { stem: HeavenlyStem, branch: EarthlyBranch -> PillarResult(stem, branch) }
        val flow = YearFlowResult(2027, 50, List(12) { 50 }, 1, 1)
        val calculation = CalculationResult(
            emptyMap(),
            PillarsResult(pillar(HeavenlyStem.IM, EarthlyBranch.SIN), pillar(HeavenlyStem.JEONG, EarthlyBranch.MI), pillar(HeavenlyStem.JEONG, EarthlyBranch.YU), null),
            HeavenlyStem.JEONG, emptyMap(), FiveElement.FIRE, flow, flow,
        )
        val snapshot = SajuInputSnapshot("김하늘", Gender.FEMALE, "2001-01-18", CalendarType.SOLAR, false, null)
        val profile = SajuProfileView(member.id, "key", snapshot, ConcernCategory.CAREER, StoredAnalysisResult.Llm(LlmV1Result(calculation)))
        Mockito.doReturn(profile).`when`(profiles).requireByMemberId(member.id)
        return member
    }

    @Test
    fun `llm 설정이어도 엔진 분석만 있는 회원의 운세는 엔진으로 만든다`() {
        val member = engineMember()

        val response = get(member.id)

        assertEquals(200, response.statusCode(), response.body())
        val data = jsonMapper.readTree(response.body())["data"]
        assertEquals("ENGINE_V2", data["resultFormat"].asString())
        assertEquals("차분하게 정리하는 날 1", data["adviceTitle"].asString())
        // 본문은 근거 문장과 설명 문장을 이은 글이고, 근거 문장의 호칭 자리표는 회원 이름(김하늘)의 호칭으로 채운다
        assertEquals(
            "비와 이슬을 닮은 계수의 날이에요. 하늘님에게 잘 맞아서 차분히 정리하기 좋아요. 책상 위를 먼저 치우고 할 일을 세 가지만 적어 보세요.",
            data["adviceBody"].asString(),
        )
        assertEquals("방해받지 않고 나만의 작업에 집중하기 좋아요", data["headline"].asString())
        // 행운 방향은 방위 이름만, 행운 색과 지니면 좋은 것은 지니면 좋은 것 문장이다
        assertEquals("북쪽", data["luckyDirection"].asString())
        assertEquals("검은색", data["luckyColor"].asString())
        assertEquals("수첩", data["luckyItem"].asString())
        assertEquals("north", data["luck"]["direction"].asString())
        assertEquals("WATER", data["luck"]["element"].asString())
        assertEquals(6, data["timeScores"].size())
        assertEquals(12, data["timeFlow"]["sijin"].size())
        assertEquals(5, data["timeFlow"]["dayParts"].size())
        val body = FakeEngine.mapper.readTree(engine.requests.last().body)
        assertEquals("saju.today@1", body["question"].asString())
        assertEquals("career", body["input"]["concern_category"].asString())

        val stored = checkNotNull(fortunes.findByMemberIdAndFortuneDate(member.id, LocalDate.of(2027, 3, 1)))
        assertEquals(ResultFormat.ENGINE_V2, stored.resultFormat)
        // 저장한 본문은 자리표를 그대로 두고 이름을 넣지 않는다
        assertEquals(
            "비와 이슬을 닮은 계수의 날이에요. {form_of_address}에게 잘 맞아서 차분히 정리하기 좋아요. 책상 위를 먼저 치우고 할 일을 세 가지만 적어 보세요.",
            stored.text.adviceBody,
        )
        val engineSnapshot = jsonMapper.readTree(stored.engineSnapshot)
        assertEquals("ENGINE_V2", engineSnapshot["format"].asString())
        assertEquals("saju.today@1.1.0", engineSnapshot["version"]["question"].asString())
        assertEquals("2027-03-01", engineSnapshot["raw"]["results"]["iljin"]["date"].asString())
        // 그날의 사주 분석은 analysis 칸에 굳혀 이름 없이 저장하고, 시간대 점수 칸은 LLM_V1만 쓰므로 빈 객체다
        val analysis = checkNotNull(stored.analysis)
        assertFalse("김하늘" in analysis)
        assertFalse("하늘님" in analysis)
        assertEquals("saju.today@1.1.0", jsonMapper.readTree(analysis)["version"]["question"].asString())
        assertEquals("active", jsonMapper.readTree(analysis)["missionKey"]["dayTendency"].asString())
        assertFalse(jsonMapper.readTree(analysis).has("dayTendency"))
        assertEquals("{}", stored.timeScores)

        // 저장한 analysis 칸으로 읽은 응답이 처음 응답과 같다
        val repeated = get(member.id)
        assertEquals(jsonMapper.readTree(response.body()), jsonMapper.readTree(repeated.body()))
        assertEquals(1, llm.calls.get())
    }

    @Test
    fun `analysis 칸이 빈 옛 엔진 운세는 보관한 원문으로 읽어도 처음 응답과 같다`() {
        val member = engineMember()
        val created = get(member.id)
        val engineCalls = engine.requests.size
        // 배포 전에 만든 행은 analysis가 비어 있고 time_scores에 엔진의 시진 점수가 들어 있다
        val updated = jdbc.update("""UPDATE daily_fortune SET analysis = NULL, time_scores = '{"sijin":[{"score":89}]}' WHERE member_id = ?""", member.id)
        assertEquals(1, updated)

        val read = get(member.id)

        assertEquals(200, read.statusCode(), read.body())
        assertEquals(created.body(), read.body())
        assertEquals(engineCalls, engine.requests.size)
        assertEquals(1, llm.calls.get())
    }

    @Test
    fun `시간대 점수와 행운이 통째로 보류된 오늘도 저장하고 다시 읽은 응답이 처음 응답과 같다`() {
        val member = engineMember()
        engine.respond("/v1/evaluate") { body ->
            val response = FakeEngine.mapper.readTree(TODAY(body).body) as ObjectNode
            val results = response["results"] as ObjectNode
            listOf("time_scores", "luck").forEach { field ->
                results.putNull(field)
                (results["on_hold"] as ArrayNode).addObject().put("field", field).put("partial", false).putArray("reasons").add("time_unknown")
            }
            FakeEngine.Reply(200, FakeEngine.mapper.writeValueAsString(response))
        }
        try {
            val first = get(member.id)
            val repeated = get(member.id)

            assertEquals(200, first.statusCode(), first.body())
            assertEquals(first.body(), repeated.body())
            val data = jsonMapper.readTree(first.body())["data"]
            assertTrue(data["timeFlow"]["dayBaseScore"].isNull)
            assertEquals(0, data["timeFlow"]["sijin"].size() + data["timeFlow"]["dayParts"].size())
            assertTrue(data["luck"].isNull)
            assertEquals(6, data["timeScores"].size())
            assertTrue(data["timeScores"].values().all { it.isNull })
            assertTrue(data["luckyDirection"].isNull)
            assertEquals(2, data["onHold"].size())
            assertEquals(1L, fortunes.count())
            assertEquals(1, llm.calls.get())
        } finally {
            engine.respond("/v1/evaluate", TODAY)
        }
    }

    @Test
    fun `엔진이 잠시 응답하지 못하고 저장한 운세가 없으면 503을 반환한다`() {
        val member = engineMember()
        engine.reply("/v1/evaluate", FakeEngine.Reply(503, """{"error":{"code":"engine.busy","message":"잠시 뒤","retryable":true}}"""))
        try {
            val failed = get(member.id)

            assertEquals(503, failed.statusCode(), failed.body())
            assertEquals("FORTUNE_NOT_READY", jsonMapper.readTree(failed.body())["code"].asString())
            assertEquals(0L, fortunes.count())
            assertEquals(0, llm.calls.get())
        } finally {
            engine.respond("/v1/evaluate", TODAY)
        }
    }

    @Test
    fun `엔진이 요청을 거절하면 500을 반환한다`() {
        val member = engineMember()
        engine.reply("/v1/evaluate", FakeEngine.Reply(400, """{"error":{"code":"input.schema","message":"형식","retryable":false}}"""))
        try {
            val failed = get(member.id)

            assertEquals(500, failed.statusCode(), failed.body())
            assertEquals("INTERNAL_ERROR", jsonMapper.readTree(failed.body())["code"].asString())
            assertEquals(0L, fortunes.count())
        } finally {
            engine.respond("/v1/evaluate", TODAY)
        }
    }

    private fun engineMember(): Member {
        val member = members.save(Member())
        val snapshot = SajuInputSnapshot("김하늘", Gender.FEMALE, "2001-01-18", CalendarType.SOLAR, false, null)
        val raw = FakeEngine.response("saju-report-career.json")
        val pillar = { stem: HeavenlyStem, branch: EarthlyBranch -> PillarResult(stem, branch) }
        val stored = StoredEngineAnalysis(
            version = StoredEngineAnalysis.Version("saju.report@2.3.0", null, null, null, null),
            pillars = PillarsResult(pillar(HeavenlyStem.IM, EarthlyBranch.SIN), pillar(HeavenlyStem.JEONG, EarthlyBranch.MI), pillar(HeavenlyStem.JEONG, EarthlyBranch.YU), null),
            pillarEngine = "rule:v1",
            wishes = emptyList(),
            raw = jsonMapper.readTree(raw),
        )
        val profile = SajuProfileView(member.id, "key", snapshot, ConcernCategory.CAREER, StoredAnalysisResult.Engine(stored, EngineReport.parse(raw), 2027))
        Mockito.doReturn(profile).`when`(profiles).requireByMemberId(member.id)
        return member
    }

    private fun get(memberId: Long? = null) = http.send(request(memberId), HttpResponse.BodyHandlers.ofString())

    private fun request(memberId: Long?) = HttpRequest.newBuilder(URI("http://localhost:$port/fortunes/today"))
        .apply { if (memberId != null) header("Authorization", "Bearer ${tokenIssuer.issue(memberId)}") }
        .timeout(Duration.ofSeconds(20))
        .GET()
        .build()

    private class TestClock : Clock() {
        @Volatile var now: Instant = BEFORE_MIDNIGHT
        override fun instant(): Instant = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = fixed(now, zone)
    }

    private class TestLlm : LlmClient {
        val calls = AtomicInteger()
        @Volatile var firstCalls: CountDownLatch? = null
        @Volatile var timeoutFirst = false
        @Volatile var onCall: () -> Unit = {}

        override fun <T : Any> generate(request: LlmRequest, responseType: Class<T>): T {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive())
            assertTrue(request.timeout > Duration.ZERO && request.timeout <= Duration.ofSeconds(15))
            val call = calls.incrementAndGet()
            onCall()
            firstCalls?.let {
                it.countDown()
                check(it.await(10, TimeUnit.SECONDS)) { "경쟁 요청이 생성에 진입하지 않았습니다." }
            }
            if (timeoutFirst && call == 1) throw LlmTimeoutException(request.purpose, request.timeout)
            if (request.purpose == DailyFortunePrompt.PURPOSE) {
                return responseType.cast(
                    DailyFortuneDraft(
                        "차분하게 정리하는 날 $call",
                        "비와 이슬을 닮은 계수의 날이에요. {form_of_address}에게 잘 맞아서 차분히 정리하기 좋아요.",
                        "책상 위를 먼저 치우고 할 일을 세 가지만 적어 보세요.",
                        "할 일 목록 정리하기",
                        "한꺼번에 여러 일 벌이기",
                    ),
                )
            }
            return responseType.cast(dailyFlowAnswer("운세 $call"))
        }

        fun reset() {
            calls.set(0)
            firstCalls = null
            timeoutFirst = false
            onCall = {}
        }
    }

    companion object {
        private val BEFORE_MIDNIGHT = Instant.parse("2027-03-01T14:59:59Z")

        // 엔진 분석만 있는 회원의 운세에서만 부른다. 예시의 날짜를 요청한 날짜로 바꿔 답한다
        private val TODAY: (JsonNode?) -> FakeEngine.Reply = { body ->
            val response = FakeEngine.example("saju-today.json").get("response") as ObjectNode
            (response.get("results").get("iljin") as ObjectNode).put("date", body!!.get("time_scope").get("date").asString())
            FakeEngine.Reply(200, FakeEngine.mapper.writeValueAsString(response))
        }
        private val engine = FakeEngine().apply { respond("/v1/evaluate", TODAY) }

        @JvmStatic
        @DynamicPropertySource
        fun engineUrl(registry: DynamicPropertyRegistry) {
            registry.add("saju-engine.mode") { "http" }
            registry.add("saju-engine.base-url") { engine.baseUrl }
            registry.add("saju-engine.retry-backoff") { "10ms" }
        }

        @JvmStatic
        @AfterAll
        fun closeEngine() {
            engine.close()
        }

        @JvmStatic fun testClock(): Clock = TestClock()
        @JvmStatic fun testLlm(): LlmClient = TestLlm()
    }
}
