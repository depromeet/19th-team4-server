package com.moun.app.api.stone

import com.moun.app.api.auth.service.AccessTokenIssuer
import com.moun.app.api.stone.service.StoneMissionService
import com.moun.app.api.stone.service.StoneQueryService
import com.moun.app.domain.ReferenceTables
import com.moun.app.domain.mission.event.DailyMissionCompleted
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.entity.StoneType
import com.moun.app.domain.wish.event.WishStarted
import com.moun.app.support.testsupport.db.DatabaseCleaner
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.context.ApplicationEventPublisher
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ImportTestcontainers(MySqlTestContainer::class)
class StoneApiTest {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    lateinit var tokens: AccessTokenIssuer

    @Autowired
    lateinit var jdbc: JdbcTemplate

    @Autowired
    lateinit var dataSource: DataSource

    @Autowired
    lateinit var transactionManager: PlatformTransactionManager

    @Autowired
    lateinit var events: ApplicationEventPublisher

    @Autowired
    lateinit var missionStones: StoneMissionService

    @Autowired
    lateinit var queries: StoneQueryService

    @Autowired
    lateinit var json: JsonMapper

    private val client = HttpClient.newHttpClient()

    @BeforeEach
    fun setUp() {
        jdbc.update("insert into member (id, created_at, updated_at) values (?, now(), now()), (?, now(), now())", owner, 2L)
        startWish(wish, owner)
    }

    @AfterEach
    fun tearDown() = DatabaseCleaner(dataSource, ReferenceTables.NAMES).clean()

    @Test
    fun `두 미션돌을 동시에 쌓아도 순서가 다르고 재요청은 같은 돌을 반환한다`() {
        val first = grant(1L, day)
        val second = grant(2L, day.plusDays(1))

        val responses = listOf(first, second).map { id ->
            client.sendAsync(request("POST", "/stones/$id/stack"), HttpResponse.BodyHandlers.ofString())
        }.map { parse(it.get(20, TimeUnit.SECONDS), 200) }

        assertEquals(setOf(1, 2), responses.map { it["data"]["stackOrder"].asInt() }.toSet())
        assertEquals(setOf("STACKED"), responses.map { it["data"]["status"].asString() }.toSet())
        assertEquals(responses.first(), call("POST", "/stones/$first/stack", 200))
    }

    @Test
    fun `돌의 주인만 돌을 읽거나 쌓을 수 있고 없는 돌과 같은 오류를 받는다`() {
        val stone = grant(1L, day)

        for ((method, suffix) in listOf("GET" to "", "POST" to "/stack")) {
            val other = call(method, "/stones/$stone$suffix", 404, memberId = 2L)
            val missing = call(method, "/stones/999$suffix", 404)
            assertEquals("STONE_NOT_FOUND", other["code"].asString())
            assertEquals(missing, other)
            val anonymous = call(method, "/stones/$stone$suffix", 401, memberId = null)
            assertEquals("MISSING_ACCESS_TOKEN", anonymous["code"].asString())
        }
        assertEquals(StoneStatus.RECEIVED, missionStones.getByDailyMissionId(1L, owner).status)
    }

    @Test
    fun `돌 기록과 홈 마이페이지 조회는 돌 종류와 쌓은 순서를 반영한다`() {
        val foundation = queries.listForWish(wish, owner).single().id
        val first = grant(1L, day, "한 바퀴")
        val second = grant(2L, day.plusDays(1))
        val pendingFirst = grant(3L, day.plusDays(2))
        val pendingSecond = grant(4L, day.plusDays(3))
        startWish(2L, 2L)
        grant(5L, day.plusDays(4), memberId = 2L, wishId = 2L)

        call("POST", "/stones/$second/stack", 200)
        call("POST", "/stones/$first/stack", 200)

        val tower = queries.listForWish(wish, owner)
        assertEquals(listOf(foundation, second, first, pendingFirst, pendingSecond), tower.map { it.id })
        assertEquals(listOf(0, 1, 2, null, null), tower.map { it.stackOrder })
        assertEquals(3L, queries.countStacked(owner))
        assertEquals((0L..3L).map(day::plusDays), queries.listMissionDates(owner))
        assertEquals(emptyList(), queries.listForWish(wish, 2L))
        assertEquals(1L, queries.countStacked(2L))

        val foundationDetail = call("GET", "/stones/$foundation", 200)["data"]
        val foundationAssetNo = tower.single { it.id == foundation }.assetNo
        assertEquals(
            json.readTree("""{"date":"$day","content":"행복하기","assetNo":$foundationAssetNo,"assetUrl":null}"""),
            foundationDetail,
        )
        val recorded = call("GET", "/stones/$first", 200)["data"]
        val firstAssetNo = tower.single { it.id == first }.assetNo
        assertEquals(
            json.readTree("""{"date":"$day","name":"산책하기","record":"한 바퀴","assetNo":$firstAssetNo,"assetUrl":null}"""),
            recorded,
        )
        val unrecorded = call("GET", "/stones/$second", 200)["data"]
        assertEquals(day.plusDays(1).toString(), unrecorded["date"].asString())
        assertEquals("산책하기", unrecorded["name"].asString())
        assertFalse(unrecorded.has("record"))
    }

    @Test
    fun `최근 미션돌끼리는 이미지 번호가 겹치지 않고 주춧돌은 일간의 번호를 받는다`() {
        val granted = (1L..5L).map { grant(it, day.plusDays(it)) }
        val stacked = call("POST", "/stones/${granted.first()}/stack", 200)["data"]
        assertTrue(stacked.has("assetNo"))
        assertTrue(stacked.has("assetUrl"))
        assertTrue(stacked["assetUrl"].isNull)

        val tower = queries.listForWish(wish, owner)
        assertTrue(tower.single { it.type == StoneType.FOUNDATION }.assetNo in 1..10)
        val missionAssets = tower.filter { it.type == StoneType.MISSION }.map { it.assetNo }
        assertEquals(5, missionAssets.toSet().size)
        assertTrue(missionAssets.all { it in 1..107 })
        assertEquals(stacked["assetNo"].asInt(), tower.single { it.id == granted.first() }.assetNo)
    }

    private fun startWish(wishId: Long, memberId: Long) {
        TransactionTemplate(transactionManager).executeWithoutResult {
            jdbc.update(
                """
                insert into wish (id, member_id, content, status, started_on, element, created_at, updated_at)
                values (?, ?, '행복하기', 'ACTIVE', ?, 'WOOD', now(), now())
                """.trimIndent(),
                wishId, memberId, day,
            )
            events.publishEvent(WishStarted(wishId, memberId, "WOOD", day, "GAP"))
        }
    }

    private fun grant(
        id: Long,
        date: LocalDate,
        record: String? = null,
        memberId: Long = owner,
        wishId: Long = wish,
    ): Long = requireNotNull(TransactionTemplate(transactionManager).execute {
        jdbc.update(
            """
            insert into mission (id, element, title, description, is_active, created_at, code, tone, means, writer_hint, duration_minutes, updated_at)
            values (?, 'WOOD', '산책하기', '산책', true, now(), concat('wood-color-', ?), 'ANY', 'COLOR', '안내', 1, now())
            """.trimIndent(),
            id, id,
        )
        jdbc.update(
            """
            insert into daily_mission
                (id, member_id, wish_id, mission_id, mission_date, foundation_element,
                 draw_no, status, completed_at, created_at, relaxation, saju_reason)
            values (?, ?, ?, ?, ?, 'WOOD', 1, 'COMPLETED', now(), now(), 'NONE', '테스트 이유')
            """.trimIndent(),
            id, memberId, wishId, id, date,
        )
        if (record != null) {
            jdbc.update("insert into mission_record (daily_mission_id, content, created_at) values (?, ?, now())", id, record)
        }
        events.publishEvent(DailyMissionCompleted(id, wishId, memberId, "WOOD", date))
        missionStones.getByDailyMissionId(id, memberId).id
    })

    private fun call(method: String, path: String, status: Int, memberId: Long? = owner): JsonNode =
        parse(client.send(request(method, path, memberId), HttpResponse.BodyHandlers.ofString()), status)

    private fun request(method: String, path: String, memberId: Long? = owner): HttpRequest =
        HttpRequest.newBuilder(URI("http://localhost:$port$path"))
            .timeout(Duration.ofSeconds(15))
            .method(method, HttpRequest.BodyPublishers.noBody())
            .apply { if (memberId != null) header("Authorization", "Bearer ${tokens.issue(memberId)}") }
            .build()

    private fun parse(response: HttpResponse<String>, status: Int): JsonNode {
        assertEquals(status, response.statusCode(), response.body())
        return json.readTree(response.body())
    }

    private companion object {
        const val owner = 1L
        const val wish = 1L
        val day = LocalDate.of(2026, 12, 11)
    }
}
