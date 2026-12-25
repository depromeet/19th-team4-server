package com.moun.app.api.mission

import com.moun.app.api.auth.service.AccessTokenIssuer
import com.moun.app.api.mission.service.DailyMissionQueryService
import com.moun.app.api.mission.service.DailyMissionService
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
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
import java.util.concurrent.TimeUnit
import javax.sql.DataSource
import kotlin.test.assertTrue
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@SpringBootTest(properties = ["mission.pool-enabled=true"], webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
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
    @Autowired private lateinit var stones: StoneRepository
    @Autowired private lateinit var wishes: WishRepository
    @Autowired private lateinit var analyses: SajuAnalysisRepository
    @Autowired private lateinit var profiles: SajuProfileRepository
    @Autowired private lateinit var fortunes: DailyFortuneRepository
    @MockitoSpyBean private lateinit var stoneLookup: StoneMissionService

    private val http = HttpClient.newHttpClient()
    private val date = LocalDate.of(2026, 12, 12)
    private lateinit var member: Member
    private lateinit var wish: Wish

    @BeforeEach
    fun setup() {
        clock.now = Instant.parse("2026-12-11T15:00:00Z")
        member = members.save(Member())
        wish = wishes.save(Wish(member.id, "테스트 소원", date.minusDays(1), FiveElement.EARTH))
        saveProfile()
        saveFortune(date)
        saveFortune(date.plusDays(1))
        entry("earth-color-01")
    }

    @AfterEach
    fun cleanup() = DatabaseCleaner(dataSource, ReferenceTables.NAMES).clean()

    @Test
    fun `catalog edits affect future draws but preserve home detail and completed stone history`() {
        val first = missions.getToday(member.id)
        jdbc.update("UPDATE mission SET updated_at = '2020-01-01' WHERE code = 'earth-color-01'")
        val before = catalog.poolVersion().lastUpdated
        jdbc.update(
            """UPDATE mission SET title = '새 행동', description = '새 안내', duration_minutes = 3,
               illustration_url = 'new.png' WHERE code = 'earth-color-01'""",
        )
        assertNotEquals(before, catalog.poolVersion().lastUpdated)
        assertEquals(first, missions.getToday(member.id))
        assertEquals(first.mission.name, missions.getOrAssignSummary(member.id, date).name)
        assertEquals(listOf(first.mission.name), assignments.findRecentMissionTitles(member.id, date, date))
        assertEquals(200, call("/${first.id}/complete", """{"record":"오늘 실천"}""").status)
        assertEquals(first.mission.name, missionQuery.getRecord(first.id, member.id).name)

        clock.now = clock.now.plusSeconds(86400)
        assertEquals("새 행동", missions.getToday(member.id).mission.name)
    }

    @Test
    fun `pool defaults to excluding the previous fourteen days and allows a missing wish reason`() {
        val today = missions.getToday(member.id)
        assertNull(today.wishReason.text)
        clock.now = clock.now.plusSeconds(14 * 86400L)
        val recent = missions.getToday(member.id)
        assertEquals("RECENT", assignments.findById(recent.id).orElseThrow().relaxation)
        clock.now = clock.now.plusSeconds(15 * 86400L)
        val available = missions.getToday(member.id)
        assertEquals("NONE", assignments.findById(available.id).orElseThrow().relaxation)
    }

    @Test
    fun `redraw uses another pool entry and retries return the saved assignment`() {
        entry("earth-color-02")
        val first = missions.getToday(member.id)
        val second = missions.redraw(member.id, first.id)
        assertNotEquals(first.mission.code, second.mission.code)
        assertEquals(second, missions.redraw(member.id, first.id))
        assertEquals(second, missions.getToday(member.id))
        assertEquals(2L, catalog.count())
    }

    @Test
    fun `empty redraw keeps the assignment and recent fallback selects the oldest entry`() {
        val first = missions.getToday(member.id)
        assertEquals("MISSION_REDRAW_NOT_ALLOWED", call("/${first.id}/redraw", post = true).code)
        assertEquals(first, missions.getToday(member.id))

        entry("earth-color-02")
        clock.now = clock.now.plusSeconds(86400)
        val next = missions.getToday(member.id)
        assertNotEquals(first.mission.code, next.mission.code)
        clock.now = clock.now.plusSeconds(86400)
        val oldest = missions.getToday(member.id)
        assertEquals(first.mission.code, oldest.mission.code)
        assertEquals("RECENT", assignments.findById(oldest.id).orElseThrow().relaxation)
    }

    @Test
    fun `record and synchronous stone roll back together then concurrent retries receive one stone`() {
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
    fun `seed can be applied twice and supplies every element`() {
        val seed = org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
            org.springframework.core.io.ClassPathResource("missions/mission-pool-seed.sql"),
        )
        catalog.deleteAll()
        repeat(2) { seed.execute(dataSource) }
        assertEquals(150L, catalog.count())
        for (element in FiveElement.entries) {
            val pool = catalog.findByElementAndIsActiveTrueOrderByCode(element)
            assertEquals(30, pool.size)
            for (tone in listOf("ACTIVE", "CALM")) {
                assertTrue(pool.count { it.tone == tone || it.tone == "ANY" } >= 15)
            }
        }
        assertEquals(FiveElement.EARTH, missions.getToday(member.id).mission.element)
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

    private fun entry(title: String): Mission = catalog.save(Mission(FiveElement.EARTH, "오늘의 행동", "Fixture instructions", title, "ANY", "COLOR", "안내", 1))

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

}
