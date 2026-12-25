package com.moun.app.api.mission

import com.moun.app.api.auth.service.AccessTokenIssuer
import com.moun.app.api.mission.service.DailyMissionQueryService
import com.moun.app.api.mission.service.DailyMissionService
import com.moun.app.api.mission.service.MissionDraft
import com.moun.app.api.mission.service.MissionReasons
import com.moun.app.api.saju.analysis.dto.CalculationResult
import com.moun.app.api.saju.analysis.dto.PillarResult
import com.moun.app.api.saju.analysis.dto.PillarsResult
import com.moun.app.api.saju.analysis.dto.SajuAnalysisResult
import com.moun.app.api.saju.analysis.dto.YearFlowResult
import com.moun.app.api.stone.service.StoneMissionService
import com.moun.app.domain.ReferenceTables
import com.moun.app.domain.fortune.entity.DailyFortune
import com.moun.app.domain.fortune.repository.DailyFortuneRepository
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.mission.entity.DailyMission
import com.moun.app.domain.mission.entity.DailyMissionStatus
import com.moun.app.domain.mission.entity.Mission
import com.moun.app.domain.mission.repository.DailyMissionRepository
import com.moun.app.domain.mission.repository.MissionRecordRepository
import com.moun.app.domain.mission.repository.MissionRepository
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import com.moun.app.domain.saju.entity.SajuAnalysis
import com.moun.app.domain.saju.entity.SajuProfile
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInputSnapshot
import com.moun.app.domain.saju.repository.SajuAnalysisRepository
import com.moun.app.domain.saju.repository.SajuProfileRepository
import com.moun.app.domain.stone.repository.StoneRepository
import com.moun.app.domain.wish.entity.Wish
import com.moun.app.domain.wish.repository.WishRepository
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.support.testsupport.db.DatabaseCleaner
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.reset
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.convention.TestBean
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.transaction.support.TransactionSynchronizationManager
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@SpringBootTest(properties = ["mission.recent-exclude-days=3"], webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ImportTestcontainers(MySqlTestContainer::class)
class LegacyDailyMissionApiTest {
    @LocalServerPort private var port: Int = 0
    @Autowired private lateinit var members: MemberRepository
    @Autowired private lateinit var catalog: MissionRepository
    @Autowired private lateinit var assignments: DailyMissionRepository
    @Autowired private lateinit var records: MissionRecordRepository
    @Autowired private lateinit var missions: DailyMissionService
    @Autowired private lateinit var missionQuery: DailyMissionQueryService
    @Autowired private lateinit var tokens: AccessTokenIssuer
    @Autowired private lateinit var mapper: JsonMapper
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var dataSource: DataSource
    @Autowired private lateinit var clock: MissionClock
    @Autowired private lateinit var stones: StoneRepository
    @Autowired private lateinit var wishes: WishRepository
    @Autowired private lateinit var analyses: SajuAnalysisRepository
    @Autowired private lateinit var profiles: SajuProfileRepository
    @Autowired private lateinit var fortunes: DailyFortuneRepository
    @MockitoSpyBean private lateinit var stoneLookup: StoneMissionService
    @TestBean(methodName = "missionLlm") private lateinit var llmClient: LlmClient

    private val http = HttpClient.newHttpClient()
    private val date = LocalDate.of(2026, 12, 12)
    private lateinit var member: Member
    private lateinit var wish: Wish
    private val llm get() = llmClient as TestLlm

    @BeforeEach
    fun setup() {
        clock.now = Instant.parse("2026-12-11T15:00:00Z")
        member = members.save(Member())
        wish = wishes.save(Wish(member.id, "테스트 소원", date.minusDays(1), FiveElement.EARTH))
        saveProfile()
        saveFortune(date)
        saveFortune(date.plusDays(1))
        llm.invalid = false
        llm.calls.set(0)
        llm.draws.set(0)
        llm.draft = { request ->
            MissionDraft("fixture ${request.user.lineSequence().first().trim()}", "실천 안내", 5, "오전")
        }
        llm.explain = {}
    }

    @AfterEach
    fun cleanup() = DatabaseCleaner(dataSource, ReferenceTables.NAMES).clean()

    @Test
    fun `rollback fills only the missing wish reason on the existing pool draw`() {
        val mission = catalog.save(
            Mission(FiveElement.EARTH, "오늘의 행동", "실천 안내", "earth-color-01", "ANY", "COLOR", "안내", 1),
        )
        val draw = assignments.save(
            DailyMission(member.id, wish.id, mission.id, date, FiveElement.EARTH, sajuReason = "기존 사주 설명"),
        )

        val first = call("/today")
        assertEquals(200, first.status)
        assertEquals(draw.id, first.data["id"].asLong())
        assertEquals("기존 사주 설명", first.data["sajuReason"].asString())
        assertEquals("소원 설명", first.data["wishReason"].asString())
        assertEquals(first.data, call("/today").data)
        assertEquals(0, llm.draws.get())
        assertEquals(1, llm.calls.get())
    }

    @Test
    fun `home generates one stored mission and concurrent detail keeps one explanation`() {
        val recent = entry("지난 개운법")
        val outsideWindow = entry("책상 정리하기")
        val prior = assignments.save(DailyMission(member.id, wish.id, recent.id, date.minusDays(3), FiveElement.EARTH))
        jdbc.update("UPDATE daily_mission SET status = 'REPLACED' WHERE id = ?", prior.id)
        assignments.save(DailyMission(member.id, wish.id, outsideWindow.id, date.minusDays(4), FiveElement.EARTH))
        llm.draft = { request ->
            assertContains(request.user, "지난 개운법")
            assertFalse(request.user.contains(outsideWindow.title))
            assertContains(request.system, "책상에 초록 물건 하나 두기")
            MissionDraft(outsideWindow.title, "책상 위를 정리해 보세요.", 5, "오전")
        }

        val summaries = together { missions.getOrAssignSummary(member.id, date) }
        assertEquals(List(2) { outsideWindow.title }, summaries.map { it.name })
        assertEquals(1, summaries.map { it.id }.distinct().size)
        val summary = summaries.first()
        assertEquals(0, llm.calls.get())
        assertEquals(3L, catalog.count())
        assertEquals(3L, assignments.count())
        val saved = catalog.findById(assignments.findById(summary.id).orElseThrow().missionId).orElseThrow()
        assertEquals(FiveElement.EARTH, saved.element)

        val draws = llm.draws.get()
        assertEquals(summary, missions.getOrAssignSummary(member.id, date))
        assertEquals(draws, llm.draws.get())
        val responses = together { call("/today") }
        responses.forEach {
            assertEquals(200, it.status)
            assertEquals(summary.id, it.data["id"].asLong())
            assertEquals("오늘의 사주 설명", it.data["sajuReason"].asString())
            assertEquals(1, it.data["remainingRedraws"].asInt())
            assertEquals("EARTH", it.data["element"].asString())
            assertEquals(5, it.data["durationMinutes"].asInt())
            assertEquals("오전", it.data["recommendedTime"].asString())
            assertTrue(it.data["illustrationUrl"].isNull)
        }
        assertEquals(responses[0].data, responses[1].data)
        val explanations = llm.calls.get()
        assertEquals(responses[0].data, call("/today").data)
        assertEquals(explanations, llm.calls.get())
    }

    @Test
    fun `redraw rejects normalized recent and previous titles and retries original id`() {
        val recent = entry("First Action")
        assignments.save(DailyMission(member.id, wish.id, recent.id, date.minusDays(1), FiveElement.EARTH))
        val original = missions.getOrAssignSummary(member.id, date)
        llm.draft = { request ->
            assertContains(request.user, recent.title)
            assertContains(request.user, original.name)
            MissionDraft("ＦＩＲＳＴ-action!", "실천 안내", 5, "오전")
        }
        assertEquals("INTERNAL_ERROR", call("/${original.id}/redraw", post = true).code)
        assertEquals(4, llm.draws.get())
        assertEquals(2L, catalog.count())
        assertEquals(DailyMissionStatus.ASSIGNED, assignments.findById(original.id).orElseThrow().status)

        llm.draft = { MissionDraft(original.name.uppercase(), "실천 안내", 5, "오전") }
        assertEquals("INTERNAL_ERROR", call("/${original.id}/redraw", post = true).code)
        assertEquals(7, llm.draws.get())
        llm.draft = { MissionDraft("새 행동", "실천 안내", 5, "오전") }

        val responses = together { call("/${original.id}/redraw", post = true) }
        assertEquals(listOf(200, 200), responses.map { it.status })
        val redrawn = responses.first().data["id"].asLong()
        assertNotEquals(original.id, redrawn)
        assertEquals(responses[0].data, responses[1].data)
        assertEquals(2, responses.first().data["drawNo"].asInt())
        assertEquals(0, responses.first().data["remainingRedraws"].asInt())
        assertEquals("새 행동", responses.first().data["name"].asString())
        assertEquals(3L, catalog.count())
        assertEquals(3L, assignments.count())
        assertEquals(DailyMissionStatus.REPLACED, assignments.findById(original.id).orElseThrow().status)
        assertEquals(redrawn, missions.getOrAssignSummary(member.id, date).id)
        assertEquals("MISSION_REDRAW_NOT_ALLOWED", call("/$redrawn/redraw", post = true).code)
        assertEquals("MISSION_COMPLETE_NOT_ALLOWED", call("/${original.id}/complete", post = true).code)
        assertEquals(200, call("/$redrawn/complete", post = true).status)
        assertEquals(redrawn, call("/${original.id}/redraw", post = true).data["id"].asLong())
    }

    @Test
    fun `invalid explanations can be retried without replacing the stored mission`() {
        val id = missions.getOrAssignSummary(member.id, date).id
        llm.invalid = true

        assertEquals("INTERNAL_ERROR", call("/today").code)
        assertNull(assignments.findById(id).orElseThrow().sajuReason)
        assertEquals(DailyMissionStatus.ASSIGNED, assignments.findById(id).orElseThrow().status)

        llm.invalid = false
        assertEquals(id, call("/today").data["id"].asLong())
        assertEquals(2, llm.calls.get())
        assertEquals(1, llm.draws.get())
    }

    @Test
    fun `completion can win while redraw generates without leaving an extra mission`() {
        val id = missions.getOrAssignSummary(member.id, date).id
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        llm.draft = {
            started.countDown()
            assertTrue(release.await(10, TimeUnit.SECONDS))
            MissionDraft("새 행동", "실천 안내", 5, "오전")
        }
        val redraw = CompletableFuture.supplyAsync { call("/$id/redraw", post = true) }
        try {
            assertTrue(started.await(10, TimeUnit.SECONDS))
            assertEquals(200, call("/$id/complete", post = true).status)
        } finally {
            release.countDown()
        }

        assertEquals("MISSION_REDRAW_NOT_ALLOWED", redraw.get(10, TimeUnit.SECONDS).code)
        assertEquals(1L, catalog.count())
        assertEquals(1L, assignments.count())
        assertEquals(1L, stones.count())
    }

    @Test
    fun `detail follows a redraw that commits while the first explanation is generating`() {
        val id = missions.getOrAssignSummary(member.id, date).id
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        llm.explain = { request ->
            if (request.user.contains("개운법: fixture")) {
                started.countDown()
                assertTrue(release.await(10, TimeUnit.SECONDS))
            }
        }
        llm.draft = { MissionDraft("새 행동", "실천 안내", 5, "오전") }
        val detail = CompletableFuture.supplyAsync { call("/today") }
        val redraw = try {
            assertTrue(started.await(10, TimeUnit.SECONDS))
            call("/$id/redraw", post = true)
        } finally {
            release.countDown()
        }
        assertEquals(200, redraw.status)
        assertEquals(redraw.data, detail.get(10, TimeUnit.SECONDS).data)
        assertNull(assignments.findById(id).orElseThrow().sajuReason)
    }

    @Test
    fun `record and synchronous stone roll back together then concurrent retries receive one stone`() {
        llm.draft = { MissionDraft("오늘의 행동", "실천 안내", 5, "오전") }
        val id = missions.getOrAssignSummary(member.id, date).id
        doThrow(IllegalStateException("Test stone lookup failure"))
            .`when`(stoneLookup).getByDailyMissionId(id, member.id)

        assertEquals("INTERNAL_ERROR", call("/$id/complete", """{"record":"오늘 실천"}""").code)
        assertEquals(DailyMissionStatus.ASSIGNED, assignments.findById(id).orElseThrow().status)
        assertNull(records.findByDailyMissionId(id))
        assertEquals(0L, stones.count())

        reset(stoneLookup)
        val responses = together { call("/$id/complete", """{"record":"오늘 실천"}""") }
        assertEquals(listOf(200, 200), responses.map { it.status })
        assertEquals(responses[0].data, responses[1].data)
        val reward = responses.first().data
        val storedStone = assertNotNull(stones.findByDailyMissionIdAndMemberId(id, member.id))
        assertEquals(storedStone.id, reward["id"].asLong())
        assertEquals(id, reward["dailyMissionId"].asLong())
        assertEquals(wish.id, reward["wishId"].asLong())
        assertEquals(date.toString(), reward["stoneDate"].asString())
        assertEquals("MISSION", reward["type"].asString())
        assertEquals("EARTH", reward["element"].asString())
        assertEquals("RECEIVED", reward["status"].asString())
        val record = missionQuery.getRecord(id, member.id)
        assertEquals("오늘의 행동", record.name)
        assertEquals("오늘 실천", record.record)
        assertEquals(1L, stones.count())
        val retry = call("/$id/complete", """{"record":"재시도"}""")
        assertEquals(200, retry.status)
        assertEquals(reward, retry.data)
        assertEquals("오늘 실천", records.findByDailyMissionId(id)?.content)
    }

    @Test
    fun `authentication ownership record validation and Seoul midnight are enforced`() {
        val id = missions.getOrAssignSummary(member.id, date).id
        val other = members.save(Member())

        assertEquals("MISSING_ACCESS_TOKEN", call("/today", owner = null).code)
        assertEquals("MISSION_NOT_FOUND", call("/$id/complete", post = true, owner = other.id).code)
        assertEquals("MISSION_NOT_FOUND", call("/$id/redraw", post = true, owner = other.id).code)
        assertEquals("INVALID_INPUT", call("/$id/complete", """{"record":""}""").code)
        assertEquals("INVALID_INPUT", call("/$id/complete", """{"record":"   "}""").code)
        assertEquals("INVALID_INPUT", call("/$id/complete", """{"record":"${"a".repeat(51)}"}""").code)
        clock.now = Instant.parse("2026-12-12T15:00:00Z")
        assertEquals("MISSION_NOT_TODAY", call("/$id/redraw", post = true).code)
        assertEquals("MISSION_NOT_TODAY", call("/$id/complete", post = true).code)
        assertEquals(0L, stones.count())

        val today = call("/today")
        assertEquals(200, today.status)
        assertNotEquals(id, today.data["id"].asLong())
        val newId = today.data["id"].asLong()
        assertEquals(200, call("/$newId/complete", post = true).status)
        assertNull(assertNotNull(records.findByDailyMissionId(newId)).content)
    }

    @Test
    fun `normalizes generated fields and stores a usable mission`() {
        llm.draft = { MissionDraft("  새\n행동\t하나  ", "첫 줄\n둘째 줄", -1, "밤".repeat(40)) }

        val summary = missions.getOrAssignSummary(member.id, date)
        val saved = catalog.findById(assignments.findById(summary.id).orElseThrow().missionId).orElseThrow()

        assertEquals("새 행동 하나", summary.name)
        assertEquals("첫 줄 둘째 줄", saved.description)
        assertNull(saved.durationMinutes)
        assertEquals("밤".repeat(32), saved.recommendedTime)
        assertEquals(1L, assignments.count())
        assertEquals(1L, catalog.count())
    }

    @Test
    fun `missing generated fields use a fallback and do not block first assignment`() {
        llm.draft = { MissionDraft(null, " ", null, null) }

        val summary = missions.getOrAssignSummary(member.id, date)
        val saved = catalog.findById(assignments.findById(summary.id).orElseThrow().missionId).orElseThrow()

        assertEquals("잠시 자리에서 일어나 가볍게 몸 풀기", summary.name)
        assertEquals(saved.title, saved.description)
        assertNull(saved.durationMinutes)
        assertNull(saved.recommendedTime)
        assertEquals(summary, missions.getOrAssignSummary(member.id, date))
        assertEquals(1L, catalog.count())
    }

    private fun saveProfile() {
        val now = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
        val input = SajuInputSnapshot("김하늘", Gender.FEMALE, "2001-01-18", CalendarType.SOLAR, false, null)
        val analysis = analyses.save(SajuAnalysis(UUID.randomUUID().toString(), null, 2026, input, now, memberId = member.id))
        val pillar = Pillar.parse("갑자")
        val value = PillarResult.of(pillar)
        val result = SajuAnalysisResult(
            CalculationResult(
                emptyMap(), PillarsResult(value, value, value, null), pillar.stem,
                mapOf(FiveElement.WOOD to 3, FiveElement.WATER to 3), FiveElement.FIRE,
                YearFlowResult(2025, 50, List(12) { 50 }, 1, 1),
                YearFlowResult(2026, 50, List(12) { 50 }, 1, 1),
            ),
        )
        assertEquals(1, analyses.complete(analysis.id, analysis.attempt, mapper.writeValueAsString(result), now))
        profiles.save(SajuProfile(member.id, analysis.id, analysis.id))
    }

    private fun saveFortune(fortuneDate: LocalDate) {
        val text = DailyFortuneText("테스트 운세", "정리하기", "천천히 정리해 보세요.", "정리", "서두르기", "책", "초록", "동쪽")
        fortunes.save(DailyFortune(member.id, fortuneDate, "갑자", """{"morning":70}""", text, "test:v1"))
    }

    private fun entry(title: String): Mission = catalog.save(Mission(FiveElement.EARTH, title, "Fixture instructions"))

    private fun call(
        path: String,
        body: String? = null,
        post: Boolean = body != null,
        owner: Long? = member.id,
    ): Response {
        val builder = HttpRequest.newBuilder(URI("http://localhost:$port/daily-missions$path"))
        if (owner != null) builder.header("Authorization", "Bearer ${tokens.issue(owner)}")
        if (post) {
            builder.header("Content-Type", "application/json")
            builder.POST(body?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody())
        }
        val response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString())
        return Response(response.statusCode(), mapper.readTree(response.body()))
    }

    private fun <T> together(action: () -> T): List<T> {
        val start = CompletableFuture<Unit>()
        val pending = List(2) {
            CompletableFuture.supplyAsync {
                start.join()
                action()
            }
        }
        start.complete(Unit)
        return pending.map { it.get(30, TimeUnit.SECONDS) }
    }

    private data class Response(val status: Int, val json: JsonNode) {
        val data: JsonNode get() = json["data"]
        val code: String get() = json["code"]?.asString() ?: json.toString()
    }

    @TestConfiguration
    class Fixtures {
        @Bean @Primary fun missionClock() = MissionClock()
    }

    class MissionClock : Clock() {
        @Volatile var now: Instant = Instant.EPOCH
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = fixed(now, zone)
        override fun instant(): Instant = now
    }

    class TestLlm : LlmClient {
        val calls = AtomicInteger()
        val draws = AtomicInteger()
        @Volatile lateinit var draft: (LlmRequest) -> MissionDraft
        @Volatile var explain: (LlmRequest) -> Unit = {}
        @Volatile var invalid = false

        override fun <T : Any> generate(request: LlmRequest, responseType: Class<T>): T {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive())
            if (request.purpose == "mission.generation") {
                draws.incrementAndGet()
                assertContains(request.user, "(EARTH)")
                return responseType.cast(draft(request))
            }
            assertEquals("mission.explanation", request.purpose)
            explain(request)
            assertContains(request.user, "일진: 갑자")
            assertContains(request.user, "운세 요약: 테스트 운세")
            assertContains(request.user, "소원: 테스트 소원")
            calls.incrementAndGet()
            val reasons = if (invalid) MissionReasons(" ", "소원 설명") else MissionReasons("오늘의 사주 설명", "소원 설명")
            return responseType.cast(reasons)
        }
    }

    companion object {
        @JvmStatic
        fun missionLlm(): LlmClient = TestLlm()
    }
}
