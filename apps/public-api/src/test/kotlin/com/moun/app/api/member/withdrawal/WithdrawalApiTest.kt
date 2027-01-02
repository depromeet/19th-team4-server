package com.moun.app.api.member.withdrawal

import com.moun.app.api.auth.FakeSocialLoginClient
import com.moun.app.api.common.security.SecurityTestApi
import com.moun.app.client.sociallogin.SocialLoginClient
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.error.InvalidSocialCredentialException
import com.moun.app.client.sociallogin.error.SocialProviderException
import com.moun.app.domain.ReferenceTables
import com.moun.app.support.testsupport.db.DatabaseCleaner
import com.moun.app.support.testsupport.db.MySqlTestContainer
import com.moun.apitest.security.AuthMemberTestController
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertTimeoutPreemptively
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.test.context.bean.override.convention.TestBean
import tools.jackson.databind.json.JsonMapper
import java.sql.DriverManager
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import javax.crypto.SecretKey
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ImportTestcontainers(MySqlTestContainer::class)
@Import(AuthMemberTestController::class)
class WithdrawalApiTest {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jsonMapper: JsonMapper

    @Autowired
    private lateinit var dataSource: DataSource

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var accessTokenKey: SecretKey

    @TestBean(name = "kakaoLoginClient", methodName = "fakeKakaoLoginClient")
    private lateinit var kakaoLoginClient: SocialLoginClient

    @TestBean(name = "naverLoginClient", methodName = "fakeNaverLoginClient")
    private lateinit var naverLoginClient: SocialLoginClient

    private val kakao get() = kakaoLoginClient as FakeSocialLoginClient
    private val naver get() = naverLoginClient as FakeSocialLoginClient
    private val api by lazy { SecurityTestApi(port, jsonMapper) }

    @AfterEach
    fun tearDown() {
        DatabaseCleaner(dataSource, ReferenceTables.NAMES).clean()
        kakao.reset()
        naver.reset()
    }

    @Test
    fun `탈퇴하면 연결을 해제하고 회원 행만 남긴 채 그 회원의 기록을 모두 지운다`() {
        val member = login()
        val other = login(providerUserId = "user-2")
        kakao.providerUserId = "user-1"
        insertMission()
        insertRecords(member.id)
        insertRecords(other.id)
        insertAnalysis(memberId = null)
        val tables = memberTables()
        val otherRows = tables.associateWith { countOf(it, other.id) }
        val assets = count("stone_asset")
        // 회원 기록 테이블을 추가하고 MemberRecordEraser나 insertRecords에 넣지 않으면 여기서 드러난다
        assertEquals(emptyList(), tables.filter { countOf(it, member.id) == 0 }, "회원의 행을 넣지 않은 테이블")

        val result = withdraw(member)

        assertEquals(204, result.status, result.raw)
        assertEquals("", result.raw)
        assertEquals(listOf("user-1"), kakao.unlinked)
        assertFalse(kakao.calledInTransaction)
        assertEquals(emptyList(), tables.filter { countOf(it, member.id) > 0 }, "회원의 행이 남은 테이블")
        assertNotNull(withdrawnAt(member.id))

        assertEquals(otherRows, tables.associateWith { countOf(it, other.id) })
        assertEquals(listOf(other.id), jdbc.queryForList("SELECT daily_mission_id FROM mission_record", Long::class.java))
        assertNull(withdrawnAt(other.id))
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM saju_analysis WHERE member_id IS NULL", Int::class.java))
        assertEquals(1, count("mission"))
        assertEquals(assets, count("stone_asset"))
        assertEquals(200, api.get(AuthMemberTestController.PATH, other.bearer).status)
    }

    @Test
    fun `네이버로 가입한 회원도 탈퇴한다`() {
        val member = login(SocialProvider.NAVER, "naver-1")

        assertEquals(204, withdraw(member, SocialProvider.NAVER).status)

        assertEquals(listOf("naver-1"), naver.unlinked)
        assertNotNull(withdrawnAt(member.id))
    }

    @Test
    fun `마이페이지에서 받은 가입 벤더로 탈퇴할 수 있다`() {
        for (provider in SocialProvider.entries) {
            val member = login(provider)

            val page = api.get("/me", member.bearer)

            assertEquals(200, page.status, page.raw)
            val joinedWith = SocialProvider.valueOf(page.body["data"]["provider"].asString())
            assertEquals(provider, joinedWith)
            assertEquals(204, withdraw(member, joinedWith).status)
        }
    }

    @Test
    fun `탈퇴하면 모든 기기의 토큰이 바로 막히고 같은 계정으로 로그인하면 새 회원이 된다`() {
        val phone = login()
        val tablet = login()

        assertEquals(204, withdraw(phone).status)

        val rejoined = login()
        assertNotEquals(phone.id, rejoined.id)
        assertEquals(200, api.get(AuthMemberTestController.PATH, rejoined.bearer).status)
        for (device in listOf(phone, tablet)) {
            api.get(AuthMemberTestController.PATH, device.bearer).assertError(401, "INVALID_ACCESS_TOKEN")
            refresh(device).assertError(401, "AUTH_REFRESH_TOKEN_INVALID")
        }
        withdraw(phone).assertError(401, "INVALID_ACCESS_TOKEN")
        assertEquals(1, kakao.unlinkCalls)
    }

    @Test
    fun `가입한 계정과 다른 벤더 계정이면 403이고 연결과 기록을 그대로 둔다`() {
        val member = login()
        kakao.providerUserId = "someone-else"

        withdraw(member).assertError(403, "AUTH_SOCIAL_ACCOUNT_MISMATCH")
        withdraw(member, SocialProvider.NAVER).assertError(403, "AUTH_SOCIAL_ACCOUNT_MISMATCH")

        assertEquals(emptyList(), kakao.unlinked)
        assertEquals(0, naver.unlinkCalls)
        assertStillJoined(member)
    }

    @Test
    fun `벤더가 인가 코드를 거절하거나 요청이 잘못되면 400이고 계정을 그대로 둔다`() {
        val member = login()
        kakao.failure = InvalidSocialCredentialException(SocialProvider.KAKAO, "인가 코드 거절")

        withdraw(member).assertError(400, "AUTH_SOCIAL_CODE_REJECTED")
        api.delete("/me", """{"provider":"KAKAO","redirectUri":"r","state":"s"}""", member.bearer).assertError(400, "INVALID_INPUT")
        api.delete("/me", """{"provider":"KAKAO","code":" ","redirectUri":"r","state":"s"}""", member.bearer)
            .assertError(400, "INVALID_INPUT")

        assertStillJoined(member)
    }

    @Test
    fun `연결 해제에 실패하면 503이고 계정이 유지되어 다시 탈퇴할 수 있다`() {
        val member = login()
        kakao.failure = SocialProviderException("KAKAO 연결 해제 실패: status=500")

        withdraw(member).assertError(503, "AUTH_SOCIAL_UNLINK_FAILED")
        assertStillJoined(member)

        kakao.failure = null
        assertEquals(204, withdraw(member).status)
    }

    @Test
    fun `연결을 해제한 뒤 삭제에 실패하면 모두 되돌리고 다시 탈퇴할 수 있다`() {
        val member = login()
        insertMission()
        insertRecords(member.id)
        val tables = memberTables()
        val rows = tables.associateWith { countOf(it, member.id) }
        jdbc.execute("CREATE TABLE wish_lock (wish_id BIGINT NOT NULL, FOREIGN KEY (wish_id) REFERENCES wish (id))")
        try {
            jdbc.update("INSERT INTO wish_lock VALUES (?)", member.id)

            withdraw(member).assertError(500, "INTERNAL_ERROR")

            assertEquals(rows, tables.associateWith { countOf(it, member.id) })
            assertStillJoined(member)
        } finally {
            jdbc.execute("DROP TABLE wish_lock")
        }

        assertEquals(204, withdraw(member).status)
        assertNotNull(withdrawnAt(member.id))
    }

    @Test
    fun `동시에 탈퇴하면 한 요청만 성공하고 나머지는 401이다`() {
        val member = login()

        val results = List(2) { api.deleteAsync("/me", body(SocialProvider.KAKAO), member.bearer) }
            .map { it.get(10, TimeUnit.SECONDS) }

        assertEquals(listOf(204, 401), results.map { it.status }.sorted())
        results.single { it.status == 401 }.assertError(401, "INVALID_ACCESS_TOKEN")
    }

    @Test
    fun `탈퇴하는 동안 다른 회원의 요청은 기다리지 않는다`() {
        login(providerUserId = "user-2")
        val member = login()
        insertMission()
        insertRecords(member.id)

        val withdrawal = dataSource.connection.use { connection ->
            // 소원 행을 잠가 탈퇴를 도중에 멈춰 둔다
            connection.autoCommit = false
            connection.createStatement().use { it.execute("SELECT id FROM wish WHERE member_id = ${member.id} FOR UPDATE") }
            val withdrawal = api.deleteAsync("/me", body(SocialProvider.KAKAO), member.bearer)
            awaitLockWait()

            assertTimeoutPreemptively(Duration.ofSeconds(10)) { login(providerUserId = "user-2") }

            assertFalse(withdrawal.isDone)
            connection.rollback()
            withdrawal
        }

        assertEquals(204, withdrawal.get(10, TimeUnit.SECONDS).status)
    }

    private class LoggedIn(val id: Long, val bearer: String, val refreshToken: String)

    private fun login(provider: SocialProvider = SocialProvider.KAKAO, providerUserId: String = "user-1"): LoggedIn {
        (if (provider == SocialProvider.KAKAO) kakao else naver).providerUserId = providerUserId
        val result = api.post("/auth/login", body(provider))
        assertEquals(200, result.status, result.raw)
        val accessToken = result.body["data"]["accessToken"].asString()
        val memberId = NimbusJwtDecoder.withSecretKey(accessTokenKey).build().decode(accessToken).subject!!.toLong()
        return LoggedIn(memberId, "Bearer $accessToken", result.body["data"]["refreshToken"].asString())
    }

    private fun awaitLockWait() = MySqlTestContainer.mysql.let {
        // performance_schema는 root로만 볼 수 있다
        DriverManager.getConnection(it.jdbcUrl, "root", it.password)
    }.use { root ->
        assertTimeoutPreemptively(Duration.ofSeconds(10)) {
            while (!root.createStatement().executeQuery("SELECT 1 FROM performance_schema.data_lock_waits").use { it.next() }) {
                Thread.sleep(20)
            }
        }
    }

    private fun withdraw(member: LoggedIn, provider: SocialProvider = SocialProvider.KAKAO) =
        api.delete("/me", body(provider), member.bearer)

    private fun refresh(member: LoggedIn) = api.post("/auth/refresh", """{"refreshToken":"${member.refreshToken}"}""")

    private fun body(provider: SocialProvider) = """{"provider":"$provider","code":"c","redirectUri":"r","state":"s"}"""

    private fun assertStillJoined(member: LoggedIn) {
        assertNull(withdrawnAt(member.id))
        assertEquals(1, countOf("social_account", member.id))
        assertTrue(countOf("refresh_token", member.id) > 0)
        assertEquals(200, api.get(AuthMemberTestController.PATH, member.bearer).status)
    }

    private fun withdrawnAt(memberId: Long): LocalDateTime? =
        jdbc.queryForObject("SELECT withdrawn_at FROM member WHERE id = ?", LocalDateTime::class.java, memberId)

    private fun memberTables(): List<String> = jdbc.queryForList(
        "SELECT table_name FROM information_schema.columns WHERE table_schema = DATABASE() AND column_name = 'member_id' ORDER BY table_name",
        String::class.java,
    ).filterNotNull()

    private fun countOf(table: String, memberId: Long): Int =
        jdbc.queryForObject("SELECT COUNT(*) FROM $table WHERE member_id = ?", Int::class.java, memberId)!!

    private fun count(table: String): Int = jdbc.queryForObject("SELECT COUNT(*) FROM $table", Int::class.java)!!

    private fun insertMission() {
        jdbc.update(
            "INSERT INTO mission (id, element, title, description, is_active, created_at) VALUES (1, 'FIRE', '산책', '10분 걷기', TRUE, NOW())",
        )
    }

    /** 소원, 개운법, 돌의 ID는 회원 ID와 같게 둔다 */
    private fun insertRecords(id: Long) {
        insertAnalysis(id)
        jdbc.update(
            "INSERT INTO saju_profile (member_id, claimed_analysis_id, current_analysis_id, created_at, updated_at) VALUES (?, ?, ?, NOW(), NOW())",
            id, id, id,
        )
        jdbc.update(
            "INSERT INTO daily_fortune (member_id, fortune_date, day_ganji, time_scores, advice_title, advice_body, good_point, " +
                "caution_point, calculation_engine, created_at, updated_at) " +
                "VALUES (?, '2026-12-29', '갑자', '{}', '조언', '내용', '장점', '주의', 'test', NOW(), NOW())",
            id,
        )
        jdbc.update(
            "INSERT INTO wish (id, member_id, content, status, started_on, element, created_at, updated_at) " +
                "VALUES (?, ?, '행복하기', 'ACTIVE', '2026-12-29', 'FIRE', NOW(), NOW())",
            id, id,
        )
        jdbc.update(
            "INSERT INTO daily_mission (id, member_id, wish_id, mission_id, mission_date, foundation_element, draw_no, status, completed_at, created_at) " +
                "VALUES (?, ?, ?, 1, '2026-12-29', 'FIRE', 1, 'COMPLETED', NOW(), NOW())",
            id, id, id,
        )
        jdbc.update("INSERT INTO mission_record (daily_mission_id, content, created_at) VALUES (?, '실천 완료', NOW())", id)
        jdbc.update(
            "INSERT INTO stone (id, wish_id, member_id, daily_mission_id, type, element, asset_no, status, stone_date, granted_at, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, 'MISSION', 'FIRE', 1, 'RECEIVED', '2026-12-29', NOW(), NOW(), NOW())",
            id, id, id, id,
        )
    }

    private fun insertAnalysis(memberId: Long?) {
        jdbc.update(
            "INSERT INTO saju_analysis (request_key, member_id, status, attempt, target_year, input_snapshot, started_at, created_at, updated_at) " +
                "VALUES (UUID(), ?, 'FAILED', 1, 2027, '{}', NOW(), NOW(), NOW())",
            memberId,
        )
    }

    companion object {
        @JvmStatic
        fun fakeKakaoLoginClient(): SocialLoginClient = FakeSocialLoginClient(SocialProvider.KAKAO)

        @JvmStatic
        fun fakeNaverLoginClient(): SocialLoginClient = FakeSocialLoginClient(SocialProvider.NAVER)
    }
}
