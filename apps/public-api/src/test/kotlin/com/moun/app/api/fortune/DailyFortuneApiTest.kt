package com.moun.app.api.fortune

import com.moun.app.api.auth.service.AccessTokenIssuer
import com.moun.app.api.fortune.service.DailyFortuneService
import com.moun.app.api.saju.calculation.llm.dailyFlowAnswer
import com.moun.app.api.saju.profile.service.SajuProfileReader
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
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.test.context.bean.override.convention.TestBean
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.json.JsonMapper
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ImportTestcontainers(MySqlTestContainer::class)
class DailyFortuneApiTest {
    @LocalServerPort private var port: Int = 0
    @Autowired private lateinit var jsonMapper: JsonMapper
    @Autowired private lateinit var dataSource: DataSource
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
        DatabaseCleaner(dataSource).clean()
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
        assertEquals(70, stored.timeScores["아침"])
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
        fortunes.saveAndFlush(DailyFortune(member.id, date, SajuTables.dayPillar(date).toString(), scores, text, "llm:v2"))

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
        val fixture = Mockito.mock(SajuProfileReader::class.java, Mockito.RETURNS_DEEP_STUBS)
        val profile = fixture.requireByMemberId(member.id)
        val pillars = profile.calculation.pillars
        Mockito.`when`(pillars.year.stem).thenReturn(HeavenlyStem.IM)
        Mockito.`when`(pillars.year.branch).thenReturn(EarthlyBranch.SIN)
        Mockito.`when`(pillars.month.stem).thenReturn(HeavenlyStem.JEONG)
        Mockito.`when`(pillars.month.branch).thenReturn(EarthlyBranch.MI)
        Mockito.`when`(pillars.day.stem).thenReturn(HeavenlyStem.JEONG)
        Mockito.`when`(pillars.day.branch).thenReturn(EarthlyBranch.YU)
        Mockito.`when`(pillars.hour).thenReturn(null)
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

        override fun <T : Any> generate(request: LlmRequest, responseType: Class<T>): T {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive())
            assertTrue(request.timeout > Duration.ZERO && request.timeout <= Duration.ofSeconds(15))
            val call = calls.incrementAndGet()
            firstCalls?.let {
                it.countDown()
                check(it.await(10, TimeUnit.SECONDS)) { "경쟁 요청이 생성에 진입하지 않았습니다." }
            }
            if (timeoutFirst && call == 1) throw LlmTimeoutException(request.purpose, request.timeout)
            return responseType.cast(dailyFlowAnswer("운세 $call"))
        }

        fun reset() {
            calls.set(0)
            firstCalls = null
            timeoutFirst = false
        }
    }

    companion object {
        private val BEFORE_MIDNIGHT = Instant.parse("2027-03-01T14:59:59Z")
        @JvmStatic fun testClock(): Clock = TestClock()
        @JvmStatic fun testLlm(): LlmClient = TestLlm()
    }
}
