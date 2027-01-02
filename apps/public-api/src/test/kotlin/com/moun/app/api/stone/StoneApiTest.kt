package com.moun.app.api.stone

import com.moun.app.api.auth.service.AccessTokenIssuer
import com.moun.app.api.stone.service.StoneAssetCatalog
import com.moun.app.api.stone.service.StoneMissionService
import com.moun.app.api.stone.service.StoneQueryService
import com.moun.app.api.stone.service.catalogOf
import com.moun.app.api.stone.service.foundationAsset
import com.moun.app.domain.ReferenceTables
import com.moun.app.domain.common.time.BusinessDay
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
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.test.context.bean.override.convention.TestBean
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

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["stone.asset.base-url=https://assets.example"],
)
@ImportTestcontainers(MySqlTestContainer::class)
class StoneApiTest {
    @TestBean(methodName = "testCatalog")
    private lateinit var catalog: StoneAssetCatalog

    @LocalServerPort
    private var port: Int = 0

    @Autowired
    lateinit var businessDay: BusinessDay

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

        val responses = stackTogether(first, second)

        assertEquals(setOf(1, 2), responses.map { it["stackOrder"].asInt() }.toSet())
        assertEquals(setOf("STACKED"), responses.map { it["status"].asString() }.toSet())
        val retry = call("POST", "/stones/$first/stack", 200)["data"]
        val last = responses.single { it["stackOrder"].asInt() == 2 }
        assertEquals(last["towerHeightMm"], retry["towerHeightMm"])
        assertEquals(responses.first()["stackOrder"], retry["stackOrder"])
        assertTrue(retry["achievedMilestoneMm"].isNull)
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
        assertEquals(day.toString(), foundationDetail["date"].asString())
        assertEquals("행복하기", foundationDetail["content"].asString())
        val recorded = call("GET", "/stones/$first", 200)["data"]
        assertEquals(day.toString(), recorded["date"].asString())
        assertEquals("산책하기", recorded["name"].asString())
        assertEquals("한 바퀴", recorded["record"].asString())
        for ((id, detail) in listOf(foundation to foundationDetail, first to recorded)) {
            val stone = tower.single { it.id == id }
            assertEquals(stone.assetType?.name, detail["assetType"].asString())
            assertEquals(stone.assetNo, detail["assetNo"].asInt())
            assertEquals(stone.assetUrl, detail["assetUrl"].asString())
            assertEquals(stone.heightMm, detail["heightMm"].asInt())
            assertEquals(stone.horizontalOffsetPercent, detail["horizontalOffsetPercent"].asInt())
        }
        val unrecorded = call("GET", "/stones/$second", 200)["data"]
        assertEquals(day.plusDays(1).toString(), unrecorded["date"].asString())
        assertEquals("산책하기", unrecorded["name"].asString())
        assertFalse(unrecorded.has("record"))
    }

    @Test
    fun `천간 이미지를 받은 미션돌을 동시에 쌓아도 이미지와 배치는 한 번만 정해진다`() {
        val foundation = queries.listForWish(wish, owner).single()
        val id = grant(1L, businessDay.today())
        val received = missionStones.getByDailyMissionId(1L, owner)
        assertEquals(StoneType.MISSION, received.type)
        assertEquals(StoneType.FOUNDATION, received.assetType)
        assertTrue(received.assetNo in 1..10)
        assertTrue(received.assetNo != foundation.assetNo)
        assertEquals("https://assets.example/stones/foundation/v1/${received.assetNo}.webp", received.assetUrl)
        assertNull(received.heightMm)
        assertNull(received.horizontalOffsetPercent)
        val pending = call("GET", "/stones/$id", 200)["data"]
        assertTrue(pending["heightMm"].isNull)
        assertTrue(pending["horizontalOffsetPercent"].isNull)

        val responses = stackTogether(id, id)
        assertEquals(responses.first(), responses.last())
        val stacked = responses.first()
        assertEquals("FOUNDATION", stacked["assetType"].asString())
        assertEquals(received.assetUrl, stacked["assetUrl"].asString())
        assertEquals(received.assetNo, stacked["assetNo"].asInt())
        assertTrue(stacked["heightMm"].asInt() in 25..30)
        assertTrue(kotlin.math.abs(stacked["horizontalOffsetPercent"].asInt()) in 1..8)
        val home = call("GET", "/home", 200)["data"]
        val homeStone = home["stackedStones"][1]
        assertEquals(id, homeStone["id"].asLong())
        assertEquals(stacked["heightMm"], homeStone["heightMm"])
        assertEquals(stacked["assetUrl"], homeStone["assetUrl"])
        assertEquals(stacked["horizontalOffsetPercent"], homeStone["horizontalOffsetPercent"])
        assertEquals(checkNotNull(foundation.heightMm) + stacked["heightMm"].asInt(), home["towerHeightMm"].asInt())
        assertEquals(stacked["towerHeightMm"], home["towerHeightMm"])
        assertTrue(stacked["achievedMilestoneMm"].isNull)
        assertFalse(homeStone.has("achievedMilestoneMm"))
        assertEquals(0, home["receivedStones"].size())
    }

    @Test
    fun `지급할 때 쌓인 세 돌만 제외하고 네 번째부터는 다시 사용할 수 있다`() {
        val images = mutableListOf(queries.listForWish(wish, owner).single().assetNo)
        for (index in 1L..6L) {
            val id = grant(index, day.plusDays(index))
            val image = missionStones.getByDailyMissionId(index, owner).assetNo
            assertTrue(image != null && image !in images.takeLast(3))
            images.add(image)
            call("POST", "/stones/$id/stack", 200)
        }
        assertEquals(images[0], images[4])
    }

    @Test
    fun `OpenAPI에 돌 역할과 이미지 종류 및 배치 필드를 함께 공개한다`() {
        val schemas = call("GET", "/v3/api-docs", 200, memberId = null)["components"]["schemas"]
        val stack = schemas["StoneStackResponse"]["properties"]
        assertTrue(stack.has("towerHeightMm") && stack.has("achievedMilestoneMm"), stack.toString())
        assertFalse(stack.has("stone"))
        assertTrue(schemas["HomeResponse"]["properties"].has("towerHeightMm"))
        val properties = schemas["StoneResponse"]["properties"]
        for (field in listOf("type", "assetType", "assetNo", "assetUrl", "heightMm", "horizontalOffsetPercent")) {
            assertTrue(properties.has(field), field)
            assertTrue(stack.has(field), field)
        }
    }

    @Test
    fun `같은 돌로 동시에 기준을 넘으면 한 응답만 달성하고 이후 재요청은 현재 높이만 준다`() {
        prepareTower()
        val id = grant(10L, day)
        val results = stackTogether(id, id)
        val achievements = results.map { it["achievedMilestoneMm"] }
        assertEquals(1, achievements.count { it.isNull })
        assertEquals(200, achievements.single { !it.isNull }.asInt())
        assertEquals(results.first()["towerHeightMm"], results.last()["towerHeightMm"])
        val height = results.first()["towerHeightMm"].asInt()
        assertEquals(186 + results.first()["heightMm"].asInt(), height)
        assertEquals(id, jdbc.queryForObject("SELECT stone_id FROM stone_milestone", Long::class.java))
        val retry = call("POST", "/stones/$id/stack", 200)["data"]
        assertTrue(retry["achievedMilestoneMm"].isNull)
        assertEquals(height, retry["towerHeightMm"].asInt())
    }

    @Test
    fun `서로 다른 돌이 동시에 기준을 넘어도 순서와 높이를 직렬로 계산한다`() {
        prepareTower()
        val first = grant(10L, day)
        val second = grant(11L, day.plusDays(1))
        val (a, b) = stackTogether(first, second).sortedBy { it["stackOrder"].asInt() }
        assertEquals(200, a["achievedMilestoneMm"].asInt())
        assertTrue(b["achievedMilestoneMm"].isNull)
        assertEquals(186 + a["heightMm"].asInt(), a["towerHeightMm"].asInt())
        assertEquals(a["towerHeightMm"].asInt() + b["heightMm"].asInt(), b["towerHeightMm"].asInt())
        assertEquals(a["id"].asLong(), jdbc.queryForObject("SELECT stone_id FROM stone_milestone", Long::class.java))
    }

    @Test
    fun `달성 이력 저장에 실패하면 돌 배치도 롤백한다`() {
        prepareTower()
        val id = grant(10L, day)
        jdbc.update(
            "INSERT INTO stone_milestone (wish_id, threshold_mm, stone_id, achieved_at) VALUES (?, 200, ?, NOW())",
            wish, queries.listForWish(wish, owner).first().id,
        )
        call("POST", "/stones/$id/stack", 500)
        val pending = missionStones.getByDailyMissionId(10L, owner)
        assertEquals(StoneStatus.RECEIVED, pending.status)
        assertNull(pending.stackOrder)
        assertNull(pending.heightMm)
        assertNull(pending.horizontalOffsetPercent)
    }

    private fun stackTogether(first: Long, second: Long): List<JsonNode> =
        listOf(first, second).map { id ->
            client.sendAsync(request("POST", "/stones/$id/stack"), HttpResponse.BodyHandlers.ofString())
        }.map { parse(it.get(20, TimeUnit.SECONDS), 200)["data"] }

    @Test
    fun `이미 550mm까지 쌓은 소원은 다음 돌에서 과거 달성을 재노출하지 않는다`() {
        prepareTower(22, 25, 25)
        val migration = ClassPathResource("db/migration/V202612290124__backfill_stone_milestones.sql")
        ResourceDatabasePopulator(migration).execute(dataSource)
        val id = grant(30L, day)
        val response = call("POST", "/stones/$id/stack", 200)["data"]
        assertTrue(response["achievedMilestoneMm"].isNull)
        assertEquals(550 + response["heightMm"].asInt(), response["towerHeightMm"].asInt())
        assertEquals(
            listOf(200, 500),
            jdbc.queryForList("SELECT threshold_mm FROM stone_milestone ORDER BY threshold_mm", Int::class.java),
        )
    }

    // 기본값은 30 + 26 × 6 = 186mm. 다음 돌의 랜덤 높이에 관계없이 200mm를 통과한다.
    private fun prepareTower(count: Int = 7, foundationMm: Int = 30, missionMm: Int = 26) {
        jdbc.update("UPDATE stone SET height_mm = ? WHERE wish_id = ?", foundationMm, wish)
        for (order in 1 until count) {
            val id = grant(order.toLong(), day.minusDays(order.toLong()))
            jdbc.update(
                """
                UPDATE stone SET status = 'STACKED', stack_order = ?, stacked_at = NOW(),
                    height_mm = ?, horizontal_offset_percent = -3 WHERE id = ?
                """.trimIndent(),
                order, missionMm, id,
            )
        }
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

    companion object {
        // 4개만 활성화해 네 번째 이후에는 직전 3개를 제외한 후보가 정확히 하나 남는다.
        @JvmStatic
        fun testCatalog() = catalogOf((1..4).map { foundationAsset(it, "GAP") } + foundationAsset(11, "EUL"))

        const val owner = 1L
        const val wish = 1L
        val day = LocalDate.of(2026, 12, 11)
    }
}
