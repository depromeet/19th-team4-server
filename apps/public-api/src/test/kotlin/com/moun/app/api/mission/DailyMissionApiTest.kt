package com.moun.app.api.mission

import com.moun.app.api.auth.service.AccessTokenIssuer
import com.moun.app.api.composition.mission.MissionStoneReader
import com.moun.app.api.composition.mission.MissionStoneResponse
import com.moun.app.api.mission.service.DailyMissionQueryService
import com.moun.app.api.mission.service.DailyMissionService
import com.moun.app.api.mission.service.MissionFortune
import com.moun.app.api.mission.service.MissionFortuneReader
import com.moun.app.api.mission.service.MissionReasons
import com.moun.app.api.mission.service.MissionSajuReader
import com.moun.app.api.mission.service.MissionWish
import com.moun.app.api.mission.service.MissionWishReader
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.mission.entity.DailyMission
import com.moun.app.domain.mission.entity.DailyMissionStatus
import com.moun.app.domain.mission.entity.Mission
import com.moun.app.domain.mission.event.DailyMissionCompleted
import com.moun.app.domain.mission.repository.DailyMissionRepository
import com.moun.app.domain.mission.repository.MissionRecordRepository
import com.moun.app.domain.mission.repository.MissionRepository
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.support.testsupport.db.DatabaseCleaner
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.context.event.EventListener
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.convention.TestBean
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
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ImportTestcontainers(MySqlTestContainer::class)
class DailyMissionApiTest {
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
    @Autowired private lateinit var stone: TestStone
    @TestBean(methodName = "missionLlm") private lateinit var llmClient: LlmClient

    private val http = HttpClient.newHttpClient()
    private val date = LocalDate.of(2026, 12, 12)
    private lateinit var member: Member
    private val llm get() = llmClient as TestLlm

    @BeforeEach
    fun setup() {
        jdbc.execute(
            """
            CREATE TABLE IF NOT EXISTS mission_test_stone (
                daily_mission_id BIGINT PRIMARY KEY,
                wish_id BIGINT NOT NULL,
                member_id BIGINT NOT NULL,
                element VARCHAR(16) NOT NULL,
                stone_date DATE NOT NULL
            )
            """.trimIndent(),
        )
        member = members.save(Member())
        clock.now = Instant.parse("2026-12-11T15:00:00Z")
        stone.fail = false
        llm.invalid = false
        llm.calls.set(0)
    }

    @AfterEach
    fun cleanup() = DatabaseCleaner(dataSource).clean()

    @Test
    fun `home uses matching fresh catalog and concurrent detail saves one explanation`() {
        val recent = entry("previous")
        entry("wrong element", FiveElement.WOOD)
        entry("inactive", active = false)
        val expected = entry("fresh")
        val prior = assignments.save(DailyMission(member.id, WISH_ID, recent.id, date.minusDays(7), FiveElement.EARTH))
        jdbc.update("UPDATE daily_mission SET status = 'REPLACED' WHERE id = ?", prior.id)

        val summaries = together { missions.getOrAssignSummary(member.id, date) }
        assertEquals(listOf("fresh", "fresh"), summaries.map { it.name })
        assertEquals(1, summaries.map { it.id }.distinct().size)
        val summary = summaries.first()
        assertEquals(0, llm.calls.get())
        assertEquals(expected.id, assignments.findById(summary.id).orElseThrow().missionId)

        val responses = together { call("/today") }
        responses.forEach {
            assertEquals(200, it.status)
            assertEquals(summary.id, it.data["id"].asLong())
            assertEquals("오늘의 사주 설명", it.data["sajuReason"].asString())
            assertEquals(1, it.data["remainingRedraws"].asInt())
        }
        assertEquals(1, llm.calls.get())
    }

    @Test
    fun `redraw falls back to recent candidates and retries original id`() {
        val first = entry("first")
        val second = entry("second")
        assignments.save(DailyMission(member.id, WISH_ID, first.id, date.minusDays(1), FiveElement.EARTH))
        val original = missions.getOrAssignSummary(member.id, date)
        assertEquals(second.title, original.name)

        val responses = together { call("/${original.id}/redraw", post = true) }
        assertEquals(listOf(200, 200), responses.map { it.status })
        val redrawn = responses.first().data["id"].asLong()
        assertNotEquals(original.id, redrawn)
        assertEquals(redrawn, responses.last().data["id"].asLong())
        assertEquals(2, responses.first().data["drawNo"].asInt())
        assertEquals(0, responses.first().data["remainingRedraws"].asInt())
        assertEquals("first", responses.first().data["name"].asString())
        assertEquals(DailyMissionStatus.REPLACED, assignments.findById(original.id).orElseThrow().status)
        assertEquals(redrawn, missions.getOrAssignSummary(member.id, date).id)
        assertEquals(1, llm.calls.get())
        assertEquals("MISSION_REDRAW_NOT_ALLOWED", call("/$redrawn/redraw", post = true).code)
        assertEquals("MISSION_COMPLETE_NOT_ALLOWED", call("/${original.id}/complete", post = true).code)
    }

    @Test
    fun `invalid explanations can be retried and insufficient redraw candidates keep the original`() {
        entry("only")
        val id = missions.getOrAssignSummary(member.id, date).id
        llm.invalid = true

        assertEquals("INTERNAL_ERROR", call("/today").code)
        assertNull(assignments.findById(id).orElseThrow().sajuReason)
        assertEquals("MISSION_REDRAW_NOT_ALLOWED", call("/$id/redraw", post = true).code)
        assertEquals(DailyMissionStatus.ASSIGNED, assignments.findById(id).orElseThrow().status)

        llm.invalid = false
        assertEquals(200, call("/today").status)
        assertEquals(id, call("/today").data["id"].asLong())
        assertEquals(2, llm.calls.get())
    }

    @Test
    fun `record and synchronous stone roll back together then concurrent retries receive one stone`() {
        entry("fixture")
        val id = missions.getOrAssignSummary(member.id, date).id
        stone.fail = true

        assertEquals("INTERNAL_ERROR", call("/$id/complete", """{"record":"오늘 실천"}""").code)
        assertEquals(DailyMissionStatus.ASSIGNED, assignments.findById(id).orElseThrow().status)
        assertNull(records.findByDailyMissionId(id))
        assertEquals(0, stone.count())

        stone.fail = false
        val responses = together { call("/$id/complete", """{"record":"오늘 실천"}""") }
        assertEquals(listOf(200, 200), responses.map { it.status })
        assertEquals(responses[0].data, responses[1].data)
        assertEquals("EARTH", responses.first().data["element"].asString())
        assertEquals("RECEIVED", responses.first().data["status"].asString())
        val record = missionQuery.getRecord(id, member.id)
        assertEquals("fixture", record.name)
        assertEquals("오늘 실천", record.record)
        assertEquals(1, stone.count())
        assertEquals(200, call("/$id/complete", """{"record":"재시도"}""").status)
        assertEquals("오늘 실천", records.findByDailyMissionId(id)?.content)
    }

    @Test
    fun `authentication ownership record validation and Seoul midnight are enforced`() {
        entry("fixture")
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
        assertEquals(0, stone.count())

        val today = call("/today")
        assertEquals(200, today.status)
        assertNotEquals(id, today.data["id"].asLong())
        val newId = today.data["id"].asLong()
        assertEquals(200, call("/$newId/complete", post = true).status)
        assertNull(assertNotNull(records.findByDailyMissionId(newId)).content)
    }

    @Test
    fun `empty catalog returns explicit error and leaves no assignment`() {
        assertEquals("MISSION_CATALOG_EMPTY", call("/today").code)
        assertEquals(0L, assignments.count())
    }

    private fun entry(title: String, element: FiveElement = FiveElement.FIRE, active: Boolean = true): Mission =
        catalog.save(Mission(element, title, "Fixture instructions", isActive = active))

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
        @Bean fun missionWishReader() = MissionWishReader { MissionWish(WISH_ID, "테스트 소원", FiveElement.EARTH) }
        @Bean fun missionSajuReader() = MissionSajuReader { FiveElement.FIRE }
        @Bean fun missionFortuneReader() = MissionFortuneReader { _, _ -> MissionFortune("갑자", emptyMap(), "테스트 운세") }
        @Bean fun missionTestStone(jdbc: JdbcTemplate) = TestStone(jdbc)
    }

    class MissionClock : Clock() {
        @Volatile var now: Instant = Instant.EPOCH
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = fixed(now, zone)
        override fun instant(): Instant = now
    }

    class TestStone(private val jdbc: JdbcTemplate) : MissionStoneReader {
        @Volatile var fail = false

        @EventListener
        fun grant(event: DailyMissionCompleted) {
            check(TransactionSynchronizationManager.isActualTransactionActive())
            jdbc.update(
                "INSERT INTO mission_test_stone VALUES (?, ?, ?, ?, ?)",
                event.dailyMissionId, event.wishId, event.memberId, event.element, event.date,
            )
            check(!fail) { "Test listener failed after inserting the stone" }
        }

        override fun getByDailyMissionId(dailyMissionId: Long, memberId: Long): MissionStoneResponse =
            jdbc.queryForObject(
                "SELECT * FROM mission_test_stone WHERE daily_mission_id = ? AND member_id = ?",
                { rs, _ ->
                    MissionStoneResponse(
                        dailyMissionId, rs.getLong("wish_id"), "MISSION",
                        rs.getString("element"), "RECEIVED", null,
                        rs.getObject("stone_date", LocalDate::class.java), dailyMissionId,
                    )
                },
                dailyMissionId,
                memberId,
            )

        fun count(): Int = checkNotNull(jdbc.queryForObject("SELECT COUNT(*) FROM mission_test_stone", Int::class.java))
    }

    class TestLlm : LlmClient {
        val calls = AtomicInteger()
        @Volatile var invalid = false

        override fun <T : Any> generate(request: LlmRequest, responseType: Class<T>): T {
            check(request.purpose == "mission.explanation")
            calls.incrementAndGet()
            val reasons = if (invalid) MissionReasons(" ", "소원 설명") else MissionReasons("오늘의 사주 설명", "소원 설명")
            return responseType.cast(reasons)
        }
    }

    companion object {
        const val WISH_ID = 42L

        @JvmStatic
        fun missionLlm(): LlmClient = TestLlm()
    }
}
