package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.FakeInterpretationClient
import com.moun.app.api.saju.analysis.config.SajuAnalysisProperties
import com.moun.app.api.saju.calculation.SajuCalculation
import com.moun.app.api.saju.engine.EngineSajuAnalysisProducer
import com.moun.app.api.saju.engine.SajuEngineMode
import com.moun.app.client.sajuontology.SajuEngineClient
import com.moun.app.api.saju.calculation.rule.RulePillarCalculator
import com.moun.app.client.sajuontology.EngineReport
import com.moun.app.client.sajuontology.EngineReportRequest
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.EngineTodayRequest
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.DailyFlowCalculator
import com.moun.app.domain.saju.calculation.port.FlowScoreCalculator
import com.moun.app.domain.saju.calculation.port.PillarCalculator
import com.moun.app.domain.saju.calculation.port.YearFlow
import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.domain.saju.entity.ResultFormat
import com.moun.app.domain.saju.error.SajuErrorCode
import com.moun.app.domain.saju.input.BirthDate
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInput
import com.moun.app.domain.saju.repository.SajuAnalysisRepository
import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.DomainException
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.jdbc.core.JdbcTemplate
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * 조건부 UPDATE가 핵심이라 실제 DB를 쓰고, 계산 포트만 가짜로 바꾼다. 서비스는 테스트마다 설정을 바꿔 직접 만든다.
 */
@SpringBootTest
@ImportTestcontainers(MySqlTestContainer::class)
class SajuAnalysisServiceTest {
    @Autowired
    lateinit var completion: SajuAnalysisCompletion

    @Autowired
    lateinit var repository: SajuAnalysisRepository

    @Autowired
    lateinit var memberRepository: MemberRepository

    @Autowired
    lateinit var jdbcTemplate: JdbcTemplate

    @Autowired
    lateinit var jsonMapper: JsonMapper

    private val clock = MutableClock(Instant.parse("2026-12-11T03:00:00Z"))
    private val pillars = FakePillarCalculator()
    private val flow = FakeFlowCalculator()
    private val closeables = mutableListOf<AutoCloseable>()

    @AfterEach
    fun tearDown() {
        pillars.release()
        closeables.forEach(AutoCloseable::close)
    }

    @Test
    fun `새 요청 키면 분석을 시작하고, 음력은 양력으로 바꿔 계산한 값을 저장한다`() {
        val service = service()
        val key = newKey()

        val requested = service.request(key, input(calendarType = CalendarType.LUNAR), ConcernCategory.CAREER)

        assertEquals(AnalysisStatus.PENDING, requested.status)
        val completed = awaitDone(service, key)
        assertEquals(AnalysisStatus.COMPLETED, completed.status)
        // 음력 2001-01-18 = 양력 2001-02-10
        assertEquals(LocalDate.of(2001, 2, 10), pillars.inputs.single().solarDate)

        assertEquals(ResultFormat.LLM_V1, completed.resultFormat)
        val calculation = checkNotNull(completed.result).calculation
        assertEquals(mapOf("pillars" to "fake-pillars:v1", "flow" to "fake-flow:v1"), calculation.engines)
        assertEquals("임", calculation.dayMaster.korean)
        assertNull(calculation.pillars.hour)
        assertEquals(2026, calculation.pastYear.year)
        assertEquals(2027, calculation.targetYear.year)
        assertEquals(12, calculation.targetYear.bestMonth)
        assertEquals(1, calculation.targetYear.lowestMonth)
        assertEquals(ConcernCategory.CAREER, repository.findByRequestKey(key)!!.concernCategory)
    }

    @Test
    fun `계산 중에 같은 키로 다시 요청하면 지금 상태를 돌려주고 다시 계산하지 않는다`() {
        val service = service()
        val key = newKey()
        pillars.block()

        service.request(key, input(), null)
        pillars.awaitStarted()
        val again = service.request(key, input(), null)

        assertEquals(AnalysisStatus.PENDING, again.status)
        pillars.release()
        assertEquals(AnalysisStatus.COMPLETED, awaitDone(service, key).status)
        assertEquals(1, pillars.inputs.size)
    }

    @Test
    fun `끝난 분석을 같은 키로 다시 요청하면 결과를 그대로 돌려준다`() {
        val service = service()
        val key = newKey()
        service.request(key, input(), null)
        val completed = awaitDone(service, key)

        val again = service.request(key, input(), null)

        assertEquals(completed, again)
        assertEquals(1, pillars.inputs.size)
    }

    @Test
    fun `실패한 분석은 같은 키로 다시 요청하면 다시 시작한다`() {
        val service = service()
        val key = newKey()
        flow.failing = true
        service.request(key, input(), null)
        assertEquals(AnalysisStatus.FAILED, awaitDone(service, key).status)

        flow.failing = false
        assertEquals(AnalysisStatus.PENDING, service.request(key, input(), null).status)

        assertEquals(AnalysisStatus.COMPLETED, awaitDone(service, key).status)
        assertEquals(2, repository.findByRequestKey(key)!!.attempt)
    }

    @Test
    fun `오래된 PENDING은 같은 키로 다시 요청하면 다시 시작한다`() {
        val service = service()
        val key = newKey()
        pillars.blockFirstOnly()
        service.request(key, input(), null)
        pillars.awaitStarted()

        clock.advance(Duration.ofSeconds(61))
        assertEquals(AnalysisStatus.PENDING, service.request(key, input(), null).status)

        assertEquals(AnalysisStatus.COMPLETED, awaitDone(service, key).status)
        assertEquals(2, repository.findByRequestKey(key)!!.attempt)
    }

    @Test
    fun `계산이 실패하면 FAILED로 둔다`() {
        val service = service()
        val key = newKey()
        flow.failing = true

        service.request(key, input(), null)

        assertEquals(AnalysisStatus.FAILED, awaitDone(service, key).status)
    }

    @Test
    fun `제한 시간 안에 끝나지 않으면 FAILED로 둔다`() {
        val service = service()
        val key = newKey()
        pillars.block()

        service.request(key, input(), null)

        assertEquals(AnalysisStatus.FAILED, awaitDone(service, key).status)
    }

    @Test
    fun `실행기가 가득 차면 바로 FAILED로 둔다`() {
        val service = service(concurrency = 1, queueCapacity = 1)
        pillars.block()
        service.request(newKey(), input(), null)
        pillars.awaitStarted()
        service.request(newKey(), input(), null)
        val key = newKey()

        val rejected = service.request(key, input(), null)

        assertEquals(AnalysisStatus.FAILED, rejected.status)
        assertEquals(AnalysisStatus.FAILED, repository.findByRequestKey(key)!!.status)
    }

    @Test
    fun `같은 새 키로 동시에 요청해도 분석은 하나만 만들고 한 번만 계산한다`() {
        val service = service()
        val key = newKey()
        val ready = CountDownLatch(1)
        val threads = Executors.newFixedThreadPool(4)

        val futures = List(4) { threads.submit { ready.await(); service.request(key, input(), null) } }
        ready.countDown()
        futures.forEach { it.get(5, TimeUnit.SECONDS) }
        threads.shutdown()

        assertEquals(AnalysisStatus.COMPLETED, awaitDone(service, key).status)
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM saju_analysis WHERE request_key = ?", Int::class.java, key))
        assertEquals(1, pillars.inputs.size)
    }

    @Test
    fun `같은 키로 다른 입력이 와도 처음 입력으로 계산한다`() {
        val service = service()
        val key = newKey()
        flow.failing = true
        service.request(key, input(birthDate = "2001-01-18"), null)
        awaitDone(service, key)

        flow.failing = false
        service.request(key, input(birthDate = "1990-05-05"), null)
        awaitDone(service, key)

        assertEquals(listOf(LocalDate.of(2001, 1, 18), LocalDate.of(2001, 1, 18)), pillars.inputs.map { it.solarDate })
    }

    @Test
    fun `회원이 가져간 분석은 요청 키로 찾을 수 없다`() {
        val service = service()
        val key = newKey()
        service.request(key, input(), null)
        awaitDone(service, key)
        val member = memberRepository.save(Member())
        jdbcTemplate.update("UPDATE saju_analysis SET member_id = ? WHERE request_key = ?", member.id, key)

        assertErrorCode(SajuErrorCode.SAJU_ANALYSIS_NOT_FOUND) { service.get(key) }
        assertErrorCode(SajuErrorCode.SAJU_ANALYSIS_NOT_FOUND) { service.request(key, input(), null) }
    }

    @Test
    fun `없는 요청 키는 찾을 수 없다`() {
        assertErrorCode(SajuErrorCode.SAJU_ANALYSIS_NOT_FOUND) { service().get(newKey()) }
    }

    @Test
    fun `생년월일이 오늘보다 뒤면 거절한다`() {
        val service = service()
        val key = newKey()

        assertErrorCode(CommonErrorCode.INVALID_INPUT) { service.request(key, input(birthDate = "2026-12-12"), null) }
        assertNull(repository.findByRequestKey(key))
    }

    private fun service(concurrency: Int = 2, queueCapacity: Int = 2): SajuAnalysisService {
        val properties = SajuAnalysisProperties(
            concurrency = concurrency,
            queueCapacity = queueCapacity,
            timeout = Duration.ofSeconds(1),
            shutdownWait = Duration.ofMillis(100),
        )
        val calculation = SajuCalculation(pillars, flow, UnusedDailyFlowCalculator)
        val interpretation = SajuInterpretation(FakeInterpretationClient(), jsonMapper, properties)
        val mode = SajuEngineMode(SajuEngineMode.Mode.LLM)
        // llm 설정에서는 엔진을 부르지 않는다. 불렀다면 실패한다
        val engine = EngineSajuAnalysisProducer(UnusedEngineClient, RulePillarCalculator(), jsonMapper)
        val runner = SajuAnalysisRunner(repository, calculation, properties, clock, jsonMapper, interpretation, completion, mode, engine)
        val executor = SajuAnalysisExecutor(properties)
        closeables += executor
        closeables += runner
        closeables += interpretation
        return SajuAnalysisService(repository, executor, runner, properties, clock, BusinessDay(clock), StoredAnalysisReader(jsonMapper))
    }

    private fun awaitDone(service: SajuAnalysisService, key: String) =
        generateSequence { service.get(key) }
            .onEach { Thread.sleep(20) }
            .take(250)
            .first { it.status != AnalysisStatus.PENDING }

    private fun assertErrorCode(expected: Any, block: () -> Unit) {
        assertEquals(expected, assertThrows<DomainException>(block).errorCode)
    }

    private fun newKey() = UUID.randomUUID().toString()

    private fun input(
        birthDate: String = "2001-01-18",
        calendarType: CalendarType = CalendarType.SOLAR,
        birthTime: LocalTime? = null,
    ) = SajuInput("김하늘", Gender.FEMALE, BirthDate.parse(birthDate), calendarType, false, birthTime)

    private class MutableClock(@Volatile private var now: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("Asia/Seoul")
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = now
        fun advance(duration: Duration) {
            now = now.plus(duration)
        }
    }

    /** 받은 입력을 모으고, 원하면 풀어 줄 때까지 계산을 막는다 */
    private class FakePillarCalculator : PillarCalculator {
        override val engineId = "fake-pillars:v1"
        val inputs = CopyOnWriteArrayList<BirthInput>()
        private val gate = CountDownLatch(1)
        private val started = CountDownLatch(1)
        private val blockedCalls = AtomicInteger(0)

        fun block() = blockedCalls.set(Int.MAX_VALUE)

        fun blockFirstOnly() = blockedCalls.set(1)

        fun awaitStarted() = check(started.await(2, TimeUnit.SECONDS)) { "계산이 시작되지 않았습니다" }

        fun release() = gate.countDown()

        override fun calculate(input: BirthInput): FourPillars {
            inputs += input
            started.countDown()
            if (blockedCalls.getAndDecrement() > 0) gate.await()
            return PILLARS
        }
    }

    private class FakeFlowCalculator : FlowScoreCalculator {
        override val engineId = "fake-flow:v1"

        @Volatile
        var failing = false

        override fun calculate(pillars: FourPillars, year: Int): YearFlow {
            check(!failing) { "흐름 계산 실패" }
            return YearFlow(year, 70, List(12) { 40 + it })
        }
    }

    private object UnusedDailyFlowCalculator : DailyFlowCalculator {
        override val engineId = "unused"
        override fun calculate(pillars: FourPillars, date: LocalDate, dayPillar: Pillar, timeout: Duration) = error("쓰지 않는다")
    }

    companion object {
        private val PILLARS = FourPillars(Pillar.parse("신사"), Pillar.parse("기축"), Pillar.parse("임신"), null)
    }
}

private object UnusedEngineClient : SajuEngineClient {
    override fun today(request: EngineTodayRequest): EngineToday = error("llm 설정에서 엔진을 불렀습니다")
    override fun report(request: EngineReportRequest): EngineReport = error("llm 설정에서 엔진을 불렀습니다")
}
