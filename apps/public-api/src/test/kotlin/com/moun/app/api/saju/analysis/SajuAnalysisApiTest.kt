package com.moun.app.api.saju.analysis

import com.moun.app.api.auth.service.AccessTokenIssuer
import com.moun.app.api.saju.profile.service.SajuProfileReader
import com.moun.app.api.saju.profile.service.SajuProfileService
import com.moun.app.domain.ReferenceTables
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.stone.repository.StoneRepository
import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.infra.ai.LlmClient
import com.moun.app.support.error.DomainException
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
import org.junit.jupiter.api.assertThrows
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// LLM 경로의 분석 흐름을 본다. 엔진 경로는 EngineModeApiTest가 본다
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = ["saju.generation.mode=llm"])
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

    @Autowired
    private lateinit var members: MemberRepository

    @Autowired
    private lateinit var accessTokenIssuer: AccessTokenIssuer

    @Autowired
    private lateinit var stones: StoneRepository

    @Autowired
    private lateinit var profiles: SajuProfileService

    @Autowired
    private lateinit var reader: SajuProfileReader

    // API 키가 있는 환경에서도 실제 LLM을 부르지 않게 흐름 계산을 바꾼다
    @TestBean(name = "llmFlowScoreCalculator", methodName = "fakeFlowScoreCalculator")
    private lateinit var flowScoreCalculator: FlowScoreCalculator

    @TestBean(name = "springAiLlmClient", methodName = "fakeInterpretationClient")
    private lateinit var llmClient: LlmClient

    private val client = HttpClient.newHttpClient()
    private val startedPublicAnalyses = mutableSetOf<String>()

    @AfterEach
    fun tearDown() {
        (llmClient as FakeInterpretationClient).overrideAnswer = { null }
        startedPublicAnalyses.forEach(::awaitAnalysis)
        DatabaseCleaner(dataSource, ReferenceTables.NAMES).clean()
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
            assertEquals("LLM_V1", data["resultFormat"].asString())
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
        assertEquals(0, suggestions.body["data"]["more"].size())
    }

    @Test
    fun `새 분석과 수정에는 고민 분야가 필요하다`() {
        val withoutConcern = body().replace(""","concernCategory":"CAREER"""", "")
        val nullConcern = body().replace(""""CAREER"""", "null")
        val memberId = members.saveAndFlush(Member()).id

        for (input in listOf(withoutConcern, nullConcern)) {
            assertError(post(input), 400, "INVALID_INPUT")
            assertError(me("PUT", memberId, input), 400, "INVALID_INPUT")
        }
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
    fun `출생 시각은 빼도 된다`() {
        val json = """{"requestKey":"${UUID.randomUUID()}","name":"김하늘","gender":"FEMALE","birthDate":"2001-01-18","calendarType":"SOLAR","concernCategory":"CAREER"}"""

        assertEquals(202, post(json).status)
    }

    @Test
    fun `내 사주 경로는 인증이 필요하고 완료된 분석만 가져올 수 있다`() {
        val key = completedAnalysis()
        assertError(me("POST", json = claimBody(key)), 401, "MISSING_ACCESS_TOKEN")
        assertError(me("PUT", json = body()), 401, "MISSING_ACCESS_TOKEN")
        assertError(me("GET"), 401, "MISSING_ACCESS_TOKEN")

        val memberId = member()
        val otherId = member()
        assertError(me("GET", memberId), 404, "SAJU_PROFILE_NOT_FOUND")
        assertError(me("PUT", memberId, body()), 404, "SAJU_PROFILE_NOT_FOUND")
        val pendingKey = newAnalysis().requestKey
        assertError(get("$pendingKey/wish-suggestions"), 409, "SAJU_ANALYSIS_NOT_COMPLETED")
        assertError(me("POST", memberId, claimBody(pendingKey)), 409, "SAJU_ANALYSIS_NOT_COMPLETED")
        val claimed = me("POST", memberId, claimBody(key))
        assertEquals(201, claimed.status, claimed.raw)
        assertEquals(memberId, claimed.body["data"]["memberId"].asLong())
        assertEquals("2001-01-18", claimed.body["data"]["birthDate"].asString())
        assertTrue(claimed.body["data"]["gemstoneName"].isNull)
        // 예전 응답처럼 계산 값을 최상위에도 준다
        assertEquals(claimed.body["data"]["result"]["calculation"], claimed.body["data"]["calculation"])
        assertNull(reader.requireByMemberId(memberId).gemstoneSummary)

        assertEquals(claimed.body, me("POST", memberId, claimBody(key)).body)
        val current = me("GET", memberId)
        assertEquals(200, current.status, current.raw)
        assertEquals(key, current.body["data"]["requestKey"].asString())
        assertEquals("COMPLETED", current.body["data"]["status"].asString())
        assertEquals(claimed.body["data"]["result"], current.body["data"]["result"])
        assertEquals("LLM_V1", claimed.body["data"]["resultFormat"].asString())
        assertEquals("LLM_V1", current.body["data"]["resultFormat"].asString())
        assertError(me("GET", otherId), 404, "SAJU_PROFILE_NOT_FOUND")
        assertError(me("POST", otherId, claimBody(key)), 409, "SAJU_ANALYSIS_ALREADY_CLAIMED")
        assertError(me("PUT", otherId, body(requestKey = key)), 404, "SAJU_PROFILE_NOT_FOUND")
        assertError(get(key), 404, "SAJU_ANALYSIS_NOT_FOUND")
        assertError(post(body(requestKey = key)), 404, "SAJU_ANALYSIS_NOT_FOUND")
        assertError(get("$key/wish-suggestions"), 404, "SAJU_ANALYSIS_NOT_FOUND")

        val anotherKey = completedAnalysis()
        assertError(me("POST", memberId, claimBody(anotherKey)), 409, "SAJU_PROFILE_ALREADY_EXISTS")
        assertNull(repository.findByRequestKey(anotherKey)?.memberId)
    }

    @Test
    fun `같은 분석을 두 회원이 동시에 가져가면 한 명만 성공한다`() {
        val key = completedAnalysis()
        val first = member()
        val second = member()
        val results = race({ claimCode(first, key) }, { claimCode(second, key) })

        assertEquals(setOf("OK", "SAJU_ANALYSIS_ALREADY_CLAIMED"), results.toSet())
        val winner = repository.findByRequestKey(key)!!.memberId!!
        assertEquals(key, reader.requireByMemberId(winner).requestKey)
        assertNull(reader.findByMemberId(if (winner == first) second else first))
    }

    @Test
    fun `한 회원의 다른 키 동시 요청은 프로필 하나만 생성한다`() {
        val first = completedAnalysis()
        val second = completedAnalysis()
        val memberId = member()
        val results = race({ claimCode(memberId, first) }, { claimCode(memberId, second) })

        assertEquals(setOf("OK", "SAJU_PROFILE_ALREADY_EXISTS"), results.toSet())
        val unclaimed = if (results.first() == "OK") second else first
        assertNull(repository.findByRequestKey(unclaimed)!!.memberId)
    }

    @Test
    fun `같은 회원의 동시 재요청은 모두 성공한다`() {
        val key = completedAnalysis()
        val memberId = member()
        assertEquals(listOf("OK", "OK"), race({ claimCode(memberId, key) }, { claimCode(memberId, key) }))
    }

    @Test
    fun `프로필 구성에 실패하면 분석 소유권과 프로필 생성이 롤백된다`() {
        val invalid = newAnalysis()
        repository.complete(invalid.id, invalid.attempt, "{}", LocalDateTime.now())
        val memberId = member()

        assertThrows<tools.jackson.core.JacksonException> { profiles.claim(memberId, invalid.requestKey) }
        assertNull(repository.findByRequestKey(invalid.requestKey)!!.memberId)
        assertNull(reader.findByMemberId(memberId))
    }

    @Test
    fun `수정이 완료될 때까지 현재 결과를 읽고 늦게 끝난 이전 수정은 무시한다`() {
        val memberId = member()
        val otherId = member()
        val initial = completedAnalysis()
        profiles.claim(memberId, initial)
        profiles.claim(otherId, completedAnalysis())
        val oldKey = UUID.randomUUID().toString()
        val newKey = UUID.randomUUID().toString()
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        (llmClient as FakeInterpretationClient).overrideAnswer = { request ->
            if (request.purpose.endsWith(".basic") && request.user.contains("느린수정님")) {
                started.countDown()
                check(release.await(10, TimeUnit.SECONDS))
            }
            null
        }

        try {
            assertEquals(202, me("PUT", memberId, body(requestKey = oldKey, name = "김느린수정")).status)
            assertTrue(started.await(5, TimeUnit.SECONDS))
            assertEquals(initial, reader.requireByMemberId(memberId).requestKey)
            assertError(me("PUT", otherId, body(requestKey = oldKey)), 404, "SAJU_ANALYSIS_NOT_FOUND")
            assertError(get(oldKey), 404, "SAJU_ANALYSIS_NOT_FOUND")
            assertEquals(202, me("PUT", memberId, body(requestKey = newKey, name = "새수정")).status)
            assertEquals(AnalysisStatus.COMPLETED, awaitAnalysis(newKey))
            assertEquals("새수정", reader.requireByMemberId(memberId).name)
        } finally {
            release.countDown()
        }
        assertEquals(AnalysisStatus.COMPLETED, awaitAnalysis(oldKey))
        assertEquals(newKey, reader.requireByMemberId(memberId).requestKey)
        assertEquals(200, me("PUT", memberId, body(requestKey = oldKey)).status)
        assertEquals(newKey, reader.requireByMemberId(memberId).requestKey)
    }

    @Test
    fun `실패한 수정은 현재 결과를 보존하고 같은 키의 재시도는 원래 입력을 쓴다`() {
        val memberId = member()
        val initial = completedAnalysis()
        profiles.claim(memberId, initial)
        val editKey = UUID.randomUUID().toString()
        val fake = llmClient as FakeInterpretationClient
        fake.overrideAnswer = { request ->
            if (request.purpose.endsWith(".basic")) throw IllegalStateException("Fake interpretation failure")
            null
        }

        assertEquals(202, me("PUT", memberId, body(requestKey = editKey, name = "새이름")).status)
        assertEquals(AnalysisStatus.FAILED, awaitAnalysis(editKey))
        assertEquals(initial, reader.requireByMemberId(memberId).requestKey)

        fake.overrideAnswer = { null }
        assertEquals(202, me("PUT", memberId, body(requestKey = editKey, name = "다른이름")).status)
        assertEquals(AnalysisStatus.COMPLETED, awaitAnalysis(editKey))
        assertEquals("새이름", reader.requireByMemberId(memberId).name)
        assertEquals(2, repository.findByRequestKey(editKey)?.attempt)
    }

    @Test
    fun `인증된 회원만 소원을 만들고 저장된 본인의 주춧돌을 받는다`() {
        val owner = member()
        val other = member()
        val body = """{"content":"  건강하기  ","memberId":$other}"""

        assertError(request("POST", "/wishes", json = body), 401, "MISSING_ACCESS_TOKEN")
        assertError(request("POST", "/wishes", other, body), 404, "SAJU_PROFILE_NOT_FOUND")
        profiles.claim(owner, completedAnalysis())

        val created = request("POST", "/wishes", owner, body)
        assertEquals(201, created.status, created.raw)
        assertEquals(201, created.body["status"].asInt())
        val data = created.body["data"]
        val wish = data["wish"]
        assertEquals(owner, wish["memberId"].asLong())
        assertEquals("건강하기", wish["content"].asString())
        assertEquals("FIRE", wish["element"].asString())

        val foundation = data["foundationStone"]
        val persisted = stones.findById(foundation["id"].asLong()).orElseThrow()
        assertEquals(owner, persisted.memberId)
        assertEquals(wish["id"].asLong(), foundation["wishId"].asLong())
        assertEquals(persisted.wishId, foundation["wishId"].asLong())
        assertEquals("FOUNDATION", foundation["type"].asString())
        assertEquals("STACKED", foundation["status"].asString())
        assertEquals(0, foundation["stackOrder"].asInt())
        assertEquals(wish["element"], foundation["element"])
        assertEquals(wish["startedOn"], foundation["stoneDate"])
        assertEquals(created.body, request("POST", "/wishes", owner, body).body)
        assertError(request("POST", "/wishes", owner, """{"content":"일찍 자기"}"""), 409, "WISH_ALREADY_EXISTS")
    }

    @Test
    fun `온보딩은 인증된 회원의 사주와 활성 소원 여부를 반환한다`() {
        val owner = member()
        val other = member()

        assertError(request("GET", "/me/onboarding"), 401, "MISSING_ACCESS_TOKEN")
        assertOnboarding(owner, hasProfile = false, hasWish = false)
        profiles.claim(owner, completedAnalysis())
        assertOnboarding(owner, hasProfile = true, hasWish = false)

        val created = request("POST", "/wishes", owner, """{"content":"건강하기"}""")
        assertEquals(201, created.status, created.raw)
        assertOnboarding(owner, hasProfile = true, hasWish = true)
        assertOnboarding(other, hasProfile = false, hasWish = false)
    }

    private fun assertOnboarding(memberId: Long, hasProfile: Boolean, hasWish: Boolean) {
        val result = request("GET", "/me/onboarding", memberId)
        assertEquals(200, result.status, result.raw)
        assertEquals(200, result.body["status"].asInt())
        val data = result.body["data"]
        assertEquals(hasProfile, data["hasSajuProfile"].booleanValue())
        assertEquals(hasWish, data["hasActiveWish"].booleanValue())
    }

    private fun member(): Long = members.saveAndFlush(Member()).id

    private fun claimBody(key: String): String = """{"requestKey":"$key"}"""

    private fun claimCode(memberId: Long, key: String): String = try {
        profiles.claim(memberId, key)
        "OK"
    } catch (e: DomainException) {
        e.errorCode.code
    }

    private fun race(first: () -> String, second: () -> String): List<String> {
        val gate = CountDownLatch(1)
        return Executors.newFixedThreadPool(2).use { threads ->
            val results = listOf(first, second).map { block -> threads.submit<String> { gate.await(); block() } }
            gate.countDown()
            results.map { it.get(5, TimeUnit.SECONDS) }
        }
    }

    private fun awaitAnalysis(key: String): AnalysisStatus =
        generateSequence {
            repository.findByRequestKey(key)?.status.also { Thread.sleep(20) } ?: AnalysisStatus.PENDING
        }.take(250).first { it != AnalysisStatus.PENDING }

    private fun me(method: String, memberId: Long? = null, json: String? = null): Result {
        val path = if (method == "GET") "/me/saju/analysis" else "/me/saju"
        return request(method, path, memberId, json)
    }

    private fun request(method: String, path: String, memberId: Long? = null, json: String? = null): Result {
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port$path"))
            .method(method, json?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody())
            .header("Content-Type", "application/json")
            .apply { memberId?.let { header("Authorization", "Bearer ${accessTokenIssuer.issue(it)}") } }
            .build()
        return send(request)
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
        val result = send(request)
        if (result.status == 202) startedPublicAnalyses += result.body["data"]["requestKey"].asString()
        return result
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

    private fun newAnalysis(): SajuAnalysis {
        val key = UUID.randomUUID().toString()
        val snapshot = SajuInputSnapshot("김하늘", Gender.FEMALE, "2001-01-18", CalendarType.SOLAR, false, null)
        return repository.saveAndFlush(SajuAnalysis(key, ConcernCategory.CAREER, 2027, snapshot, LocalDateTime.now()))
    }

    /** 계산을 거치지 않고 끝난 분석을 만든다 */
    private fun completedAnalysis(): String {
        val analysis = newAnalysis()
        val flow = """{"year":2027,"flowScore":82,"monthlyScores":[40,41,42,43,44,90,45,46,47,48,49,50],"bestMonth":6,"lowestMonth":1}"""
        val result = """{"calculation":{"engines":{"pillars":"rule:v1","flow":"llm:v1"},""" +
            """"pillars":{"year":{"stem":"SIN","branch":"SA"},"month":{"stem":"GI","branch":"CHUK"},"day":{"stem":"IM","branch":"SIN"},"hour":null},""" +
            """"dayMaster":"IM","fiveElements":{"WOOD":0,"FIRE":0,"EARTH":2,"METAL":2,"WATER":2},"lackingElement":"FIRE",""" +
            """"pastYear":${flow.replace("2027", "2026")},"targetYear":$flow}}"""
        repository.complete(analysis.id, analysis.attempt, result, LocalDateTime.now())
        return analysis.requestKey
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
