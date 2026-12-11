package com.moun.app.api.saju.analysis

import com.moun.app.infra.ai.LlmClient
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.port.FlowScoreCalculator
import com.moun.app.domain.saju.calculation.port.YearFlow
import com.moun.app.domain.saju.entity.SajuAnalysis
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInputSnapshot
import com.moun.app.domain.saju.repository.SajuAnalysisRepository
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
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.LocalDateTime
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ImportTestcontainers(MySqlTestContainer::class)
class SajuAnalysisApiTest {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jsonMapper: JsonMapper

    @Autowired
    private lateinit var dataSource: DataSource

    @Autowired
    private lateinit var repository: SajuAnalysisRepository

    // API 키가 있는 환경에서도 실제 LLM을 부르지 않게 흐름 계산을 바꾼다
    @TestBean(name = "llmFlowScoreCalculator", methodName = "fakeFlowScoreCalculator")
    private lateinit var flowScoreCalculator: FlowScoreCalculator

    @TestBean(name = "springAiLlmClient", methodName = "fakeInterpretationClient")
    private lateinit var llmClient: LlmClient

    private val client = HttpClient.newHttpClient()

    @AfterEach
    fun tearDown() {
        DatabaseCleaner(dataSource).clean()
    }

    @Test
    fun `로그인 없이 새 요청 키로 요청하면 202와 PENDING이다`() {
        val result = post(body())

        assertEquals(202, result.status, result.raw)
        assertEquals("PENDING", result.body["data"]["status"].asString())
        assertTrue(result.body["data"]["result"].isNull)
    }

    @Test
    fun `만료된 토큰이 붙어 와도 공개 API라 막지 않는다`() {
        val result = post(body(), authorization = "Bearer expired.token.value")

        assertEquals(202, result.status, result.raw)
    }

    @Test
    fun `끝난 분석은 조회와 같은 키 재요청 모두 200과 결과다`() {
        val key = completedAnalysis()

        listOf(get(key), post(body(requestKey = key))).forEach { result ->
            assertEquals(200, result.status, result.raw)
            val data = result.body["data"]
            assertEquals(key, data["requestKey"].asString())
            assertEquals("COMPLETED", data["status"].asString())
            val calculation = data["result"]["calculation"]
            assertEquals("IM", calculation["dayMaster"].asString())
            assertEquals("SIN", calculation["pillars"]["year"]["stem"].asString())
            assertTrue(calculation["pillars"]["hour"].isNull)
            assertEquals(2, calculation["fiveElements"]["WATER"].asInt())
            assertEquals(6, calculation["targetYear"]["bestMonth"].asInt())
        }
    }

    @Test
    fun `계산이 끝나면 조회 결과가 COMPLETED가 된다`() {
        val key = UUID.randomUUID().toString()
        post(body(requestKey = key))

        val done = generateSequence { get(key) }
            .onEach { Thread.sleep(50) }
            .take(100)
            .first { it.body["data"]["status"].asString() != "PENDING" }

        assertEquals("COMPLETED", done.body["data"]["status"].asString(), done.raw)
        assertEquals("fake-flow:v1", done.body["data"]["result"]["calculation"]["engines"]["flow"].asString())
    }

    @Test
    fun `추천 소원은 완료 결과와 같고 예전 계산 결과도 조회할 수 있다`() {
        val legacy = get("${completedAnalysis()}/wish-suggestions")
        assertEquals(200, legacy.status, legacy.raw)
        assertTrue(legacy.body["data"].isNull)

        val key = UUID.randomUUID().toString()
        assertEquals(202, post(body(requestKey = key)).status)
        val finished = generateSequence { get(key) }
            .onEach { Thread.sleep(20) }
            .take(100)
            .first { it.body["data"]["status"].asString() != "PENDING" }
        val result = finished.body["data"]["result"]
        assertEquals(5, result["cards"].size(), finished.raw)
        assertTrue(result["gem"]["title"].asString().endsWith("의 돌"))
        val suggestions = get("$key/wish-suggestions")
        assertEquals(200, suggestions.status, suggestions.raw)
        assertEquals(result["wishSuggestions"], suggestions.body["data"])
        assertEquals(3, suggestions.body["data"]["main"].size())
        assertEquals(3, suggestions.body["data"]["more"].size())
    }

    @Test
    fun `없는 요청 키는 404 SAJU_ANALYSIS_NOT_FOUND다`() {
        assertError(get(UUID.randomUUID().toString()), 404, "SAJU_ANALYSIS_NOT_FOUND")
    }

    @Test
    fun `조회할 요청 키가 UUID 형식이 아니면 400 INVALID_INPUT이다`() {
        assertError(get("not-a-uuid"), 400, "INVALID_INPUT")
    }

    @Test
    fun `형식이 다른 입력은 400 INVALID_INPUT과 필드 오류다`() {
        mapOf(
            "requestKey" to body(requestKey = "123"),
            "name" to body(name = " "),
            "birthDate" to body(birthDate = "2001.01.18"),
            "gender" to body().replace("FEMALE", "UNKNOWN"),
            "calendarType" to body().replace(""""calendarType":"SOLAR",""", ""),
        ).forEach { (field, json) ->
            val result = post(json)
            assertError(result, 400, "INVALID_INPUT")
            assertTrue(result.body["errors"].any { it["field"].asString() == field }, "$field: ${result.raw}")
        }
    }

    @Test
    fun `날짜나 이름 규칙에 맞지 않으면 500이 아니라 400 INVALID_INPUT이다`() {
        listOf(
            body(birthDate = "2001-02-30"),
            body(birthDate = "2024-01-30", calendarType = "LUNAR"),
            body(leapMonth = true),
            body(name = "가나다라마바사아자차카"),
            body(name = "하늘1"),
            body(birthDate = "1899-12-31"),
            body(birthDate = "2999-01-01"),
        ).forEach { json -> assertError(post(json), 400, "INVALID_INPUT") }
    }

    @Test
    fun `출생 시각과 고민 분야는 빼도 된다`() {
        val json = """{"requestKey":"${UUID.randomUUID()}","name":"김하늘","gender":"FEMALE","birthDate":"2001-01-18","calendarType":"SOLAR"}"""

        assertEquals(202, post(json).status)
    }

    private data class Result(val status: Int, val body: JsonNode, val raw: String)

    private fun body(
        requestKey: String = UUID.randomUUID().toString(),
        name: String = "김하늘",
        birthDate: String = "2001-01-18",
        calendarType: String = "SOLAR",
        leapMonth: Boolean = false,
    ) = """{"requestKey":"$requestKey","name":"$name","gender":"FEMALE","birthDate":"$birthDate",""" +
        """"calendarType":"$calendarType","leapMonth":$leapMonth,"birthTime":"21:05","concernCategory":"CAREER"}"""

    private fun post(json: String, authorization: String? = null): Result {
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port/saju/analyses"))
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .header("Content-Type", "application/json")
            .apply { authorization?.let { header("Authorization", it) } }
            .build()
        return send(request)
    }

    private fun get(requestKey: String): Result =
        send(HttpRequest.newBuilder(URI.create("http://localhost:$port/saju/analyses/$requestKey")).build())

    private fun send(request: HttpRequest): Result {
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        return Result(response.statusCode(), jsonMapper.readTree(response.body()), response.body())
    }

    private fun assertError(result: Result, status: Int, code: String) {
        assertEquals(status, result.status, result.raw)
        assertEquals(code, result.body["code"].asString(), result.raw)
    }

    /** 계산을 거치지 않고 끝난 분석을 만든다 */
    private fun completedAnalysis(): String {
        val key = UUID.randomUUID().toString()
        val snapshot = SajuInputSnapshot("김하늘", Gender.FEMALE, "2001-01-18", CalendarType.SOLAR, false, null)
        val analysis = repository.saveAndFlush(SajuAnalysis(key, ConcernCategory.CAREER, 2027, snapshot, LocalDateTime.now()))
        val flow = """{"year":2027,"flowScore":82,"monthlyScores":[40,41,42,43,44,90,45,46,47,48,49,50],"bestMonth":6,"lowestMonth":1}"""
        val result = """{"calculation":{"engines":{"pillars":"rule:v1","flow":"llm:v1"},""" +
            """"pillars":{"year":{"stem":"SIN","branch":"SA"},"month":{"stem":"GI","branch":"CHUK"},"day":{"stem":"IM","branch":"SIN"},"hour":null},""" +
            """"dayMaster":"IM","fiveElements":{"WOOD":0,"FIRE":0,"EARTH":2,"METAL":2,"WATER":2},"lackingElement":"FIRE",""" +
            """"pastYear":${flow.replace("2027", "2026")},"targetYear":$flow}}"""
        repository.complete(analysis.id, analysis.attempt, result, LocalDateTime.now())
        return key
    }

    companion object {
        @JvmStatic
        fun fakeInterpretationClient(): LlmClient = FakeInterpretationClient()

        @JvmStatic
        fun fakeFlowScoreCalculator(): FlowScoreCalculator = object : FlowScoreCalculator {
            override val engineId = "fake-flow:v1"
            override fun calculate(pillars: FourPillars, year: Int) = YearFlow(year, 70, List(12) { 40 + it })
        }
    }
}
