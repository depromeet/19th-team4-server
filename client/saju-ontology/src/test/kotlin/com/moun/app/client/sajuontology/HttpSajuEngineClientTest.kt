package com.moun.app.client.sajuontology

import com.moun.app.client.sajuontology.FakeEngine.Reply
import com.moun.app.client.sajuontology.config.SajuEngineProperties
import com.moun.app.client.sajuontology.error.EngineFailureException
import com.moun.app.client.sajuontology.error.EngineRejectedException
import com.moun.app.client.sajuontology.error.EngineUnavailableException
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.web.client.RestClient
import tools.jackson.databind.node.ObjectNode
import java.net.ServerSocket
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HttpSajuEngineClientTest {

    private val engine = FakeEngine()
    private val client = client(engine.baseUrl)

    @AfterEach
    fun tearDown() {
        engine.close()
    }

    @Test
    fun `계약 예시와 같은 요청 봉투를 주 버전을 고정해 보내고 요청 ID 헤더를 단다`() {
        engine.reply(EVALUATE, Reply(200, FakeEngine.response("saju-report-career.json")))
        val birth = EngineBirth("1976-01-15", LocalTime.of(16, 30), EngineCalendar.SOLAR, false, EngineSex.MALE)

        client.report(EngineReportRequest("request-1", 2027, birth, "career"))

        val expected = FakeEngine.example("saju-report-career.json").get("request") as ObjectNode
        expected.put("question", "saju.report@2")
        assertEquals(expected, engine.lastBody())
        assertEquals("request-1", engine.requests.last().requestId)
    }

    @Test
    fun `음력은 윤달 여부를 싣고 시각을 모르면 unknown을 보낸다`() {
        engine.reply(EVALUATE, Reply(200, FakeEngine.response("saju-report-lunar.json")))
        val lunar = EngineBirth("1999-03-21", LocalTime.of(5, 45), EngineCalendar.LUNAR, false, EngineSex.MALE)

        client.report(EngineReportRequest("request-1", 2027, lunar, "study"))

        val expected = FakeEngine.example("saju-report-lunar.json").get("request") as ObjectNode
        expected.put("question", "saju.report@2")
        assertEquals(expected, engine.lastBody())

        engine.reply(EVALUATE, Reply(200, FakeEngine.response("saju-today-time-unknown.json")))
        val unknown = EngineBirth("2010-08-27", null, EngineCalendar.SOLAR, true, EngineSex.FEMALE)
        client.today(EngineTodayRequest("request-2", LocalDate.of(2027, 3, 5), unknown, "health"))

        val birth = engine.lastBody()["subjects"][0]["birth"]
        assertEquals("unknown", birth["time"].asString())
        assertFalse(birth.has("leap_month"), "양력이면 윤달 칸을 싣지 않는다")
        assertFalse(birth.has("jeolip_side"))
        assertEquals("saju.today@1", engine.lastBody()["question"].asString())
        assertEquals("2027-03-05", engine.lastBody()["time_scope"]["date"].asString())
        assertFalse(engine.lastBody().has("options"))
    }

    @Test
    fun `서비스 기준 옵션은 켰을 때만 싣는다`() {
        engine.reply(EVALUATE, Reply(200, FakeEngine.response("saju-today.json")))
        val on = client(engine.baseUrl, serviceStandard = true)

        on.today(EngineTodayRequest("request-1", LocalDate.of(2027, 3, 5), BIRTH, "career"))

        assertTrue(engine.lastBody()["options"]["service_standard"].asBoolean())
        assertFalse(engine.lastBody()["input"].has("timezone"))
    }

    @Test
    fun `결과 리포트의 판 정보와 제품이 읽는 칸을 읽고 원문을 그대로 둔다`() {
        val raw = FakeEngine.response("saju-report-career.json")
        engine.reply(EVALUATE, Reply(200, raw))

        val report = client.report(reportRequest())

        assertEquals(raw, report.raw)
        assertEquals("saju.report@2.3.0", report.version.question)
        assertEquals("development-2bba41a6213f", report.version.knowledgeBaseVersion)
        assertEquals("55d98ff82100", report.version.assetHash)
        assertEquals("four-pillars", report.version.wongukFormat)
        assertEquals(76, report.hero?.flowScore)
        assertEquals(12, report.hero?.goodMonth?.representativeMonth)
        assertEquals("sanggwan", report.hero?.gemstone?.sipsin)
        assertEquals(EngineOhaeng.SU, report.cornerstone)
        assertEquals(12, report.thisYear?.monthBars?.size)
        assertEquals(listOf(8, 9), report.lastYear?.heavyPeriod?.months)
        assertEquals(listOf("sang", "ha"), report.thisYear?.halves?.map { it.half })
        assertEquals(EngineOhaeng.HWA, report.lastYear?.seunStemOhaeng)
        assertEquals(listOf("strength", "strength", "weakness"), report.innateSelf?.dispositions?.map { it.line })
        assertEquals("opening", report.concern?.periods?.first()?.label?.localName)
        assertNull(report.concern?.goodFor, "서비스 기준 옵션을 끈 응답에는 좋은 것 목록이 없다")
        assertEquals(listOf(3, 2, 2, 1, 0), report.lackingEnergy?.distribution?.map { it.count })
        assertEquals(listOf(1, 2, 3), report.recommendedWishes.map { it.displayOrder })
        assertEquals("가고 싶은 회사에 들어가기", report.sentences.text("wish.outcome"))
        assertEquals(mapOf("ilgan" to "byeong", "introduction-form" to "causal"), report.sentences.of("innate_self.introduction").single().selectedBy)
    }

    @Test
    fun `보류 칸은 null이고 까닭을 읽는다`() {
        engine.reply(EVALUATE, Reply(200, FakeEngine.response("saju-report-jeolip-question.json")))

        val report = client.report(reportRequest())

        assertNull(report.hero?.goodMonth)
        assertEquals("ilgan", report.hero?.gemstone?.derivedFrom)
        assertNull(report.hero?.gemstone?.sipsin)
        assertEquals(listOf("hero.gemstone", "innate_self.dispositions", "innate_self.others_view", "hero.good_month"), report.onHold.map { it.field })
        assertTrue(report.onHold.first().partial)
        assertEquals("three-pillars-basis", report.notices.single().id)
    }

    @Test
    fun `오늘의 일진, 시간대 점수, 행운, 미션 열쇠, 재료를 읽는다`() {
        engine.reply(EVALUATE, Reply(200, FakeEngine.response("saju-today.json")))

        val today = client.today(EngineTodayRequest("request-1", LocalDate.of(2027, 3, 5), BIRTH, "career"))

        assertEquals("saju.today@1.1.0", today.version.question)
        assertEquals(LocalDate.of(2027, 3, 5), today.iljin?.date)
        assertEquals("ganji:cheongan/gye", today.iljin?.cheongan?.character?.id)
        assertEquals(EngineOhaeng.SU, today.iljin?.cheongan?.ohaeng)
        assertEquals(84, today.timeScores?.dayBaseScore)
        assertEquals(12, today.timeScores?.sijin?.size)
        assertEquals(5, today.timeScores?.dayParts?.size)
        assertEquals("north", today.luck?.direction)
        assertEquals("notebook", today.goodToCarry?.item)
        assertEquals(EngineOhaeng.SU, today.missionKey?.energy)
        assertEquals("active", today.missionKey?.dayTendency)
        assertEquals("iljin.cheongan", today.materials.first().id)
        assertEquals("수첩", today.sentences.text("good_to_carry.item"))
    }

    @Test
    fun `엔진이 더한 모르는 칸과 어휘 값은 무시하고 읽는다`() {
        val response = FakeEngine.example("saju-today.json").get("response") as ObjectNode
        (response["results"] as ObjectNode).put("new_field", "x")
        (response["results"]["luck"] as ObjectNode).putObject("ohaeng").put("id", "ganji:ohaeng/unknown").put("label", "?")
        engine.reply(EVALUATE, Reply(200, FakeEngine.mapper.writeValueAsString(response)))

        val today = client.today(EngineTodayRequest("request-1", LocalDate.of(2027, 3, 5), BIRTH, "career"))

        assertNull(today.luck?.ohaeng)
        assertEquals("north", today.luck?.direction)
    }

    @Test
    fun `입력 오류(400)는 코드를 싣고 다시 부르지 않으며 오류 문장을 메시지에 담지 않는다`() {
        engine.reply(EVALUATE, Reply(400, FakeEngine.mapper.writeValueAsString(FakeEngine.example("error-date-invalid.json")["response"])))

        val error = assertFailsWith<EngineRejectedException> { client.report(reportRequest()) }

        assertEquals("input.date_invalid", error.code)
        assertFalse("존재하지 않는" in error.message.orEmpty())
        assertFalse("1990" in error.message.orEmpty())
        assertEquals(1, engine.requests.size)
    }

    @ParameterizedTest
    @ValueSource(ints = [404, 409, 413, 500, 502])
    fun `503이 아닌 실패 상태는 다시 부르지 않고 실패로 던진다`(status: Int) {
        engine.reply(EVALUATE, Reply(status, """{"error":{"code":"internal","message":"x","retryable":true}}"""))

        assertFailsWith<EngineFailureException> { client.report(reportRequest()) }

        assertEquals(1, engine.requests.size)
    }

    @Test
    fun `503은 한 번 다시 부르고 그다음 성공하면 쓴다`() {
        val calls = AtomicInteger()
        engine.respond(EVALUATE) {
            if (calls.incrementAndGet() == 1) Reply(503, SNAPSHOT_FAILURE) else Reply(200, FakeEngine.response("saju-report.json"))
        }

        val report = client.report(reportRequest())

        assertEquals(91, report.hero?.flowScore)
        assertEquals(2, engine.requests.size)
        assertEquals(engine.requests[0].requestId, engine.requests[1].requestId)
    }

    @Test
    fun `503이 이어지면 한 번만 다시 부르고 사용할 수 없음으로 던진다`() {
        engine.reply(EVALUATE, Reply(503, SNAPSHOT_FAILURE))

        assertFailsWith<EngineUnavailableException> { client.report(reportRequest()) }

        assertEquals(2, engine.requests.size)
    }

    @Test
    fun `읽기 시간을 넘기면 한 번 다시 부르고 사용할 수 없음으로 던진다`() {
        engine.reply(EVALUATE, Reply(200, FakeEngine.response("saju-today.json"), delay = Duration.ofMillis(800)))
        val short = client(engine.baseUrl, readTimeout = Duration.ofMillis(200))

        assertFailsWith<EngineUnavailableException> {
            short.today(EngineTodayRequest("request-1", LocalDate.of(2027, 3, 5), BIRTH, "career"))
        }

        assertEquals(2, engine.requests.size)
    }

    @Test
    fun `결과 리포트는 오늘보다 긴 한도를 쓴다`() {
        engine.reply(EVALUATE, Reply(200, FakeEngine.response("saju-report.json"), delay = Duration.ofMillis(500)))
        val split = client(engine.baseUrl, readTimeout = Duration.ofMillis(200), reportTimeout = Duration.ofSeconds(3))

        assertEquals(91, split.report(reportRequest()).hero?.flowScore)
        assertEquals(1, engine.requests.size)
    }

    @Test
    fun `엔진에 닿지 못하면 한 번 다시 부르고 사용할 수 없음으로 던진다`() {
        val closedPort = ServerSocket(0).use { it.localPort }

        assertFailsWith<EngineUnavailableException> { client("http://127.0.0.1:$closedPort").report(reportRequest()) }
    }

    @Test
    fun `JSON이 아니거나 고정한 주 버전과 다른 판이면 실패로 던진다`() {
        engine.reply(EVALUATE, Reply(200, "<html>"))
        assertFailsWith<EngineFailureException> { client.report(reportRequest()) }

        val response = FakeEngine.example("saju-report.json").get("response") as ObjectNode
        (response["metadata"] as ObjectNode).put("question", "saju.report@3.0.0")
        engine.reply(EVALUATE, Reply(200, FakeEngine.mapper.writeValueAsString(response)))
        assertFailsWith<EngineFailureException> { client.report(reportRequest()) }

        engine.reply(EVALUATE, Reply(200, FakeEngine.response("saju-today.json")))
        assertFailsWith<EngineFailureException>("오늘 응답은 결과 리포트로 쓰지 않는다") { client.report(reportRequest()) }
    }

    @Test
    fun `부른 쪽이 기다리다 인터럽트하면 다시 부르지 않고 사용할 수 없음으로 끝낸다`() {
        val release = CountDownLatch(1)
        engine.respond(EVALUATE) {
            release.await(5, TimeUnit.SECONDS)
            Reply(200, FakeEngine.response("saju-report.json"))
        }
        val failure = AtomicReference<Throwable?>()
        val caller = Thread.ofVirtual().start {
            try {
                client.report(reportRequest())
            } catch (e: Throwable) {
                failure.set(e)
            }
        }
        try {
            while (engine.requests.isEmpty()) Thread.sleep(10)

            caller.interrupt()
            caller.join(2_000)

            assertIs<EngineUnavailableException>(failure.get())
            assertEquals(1, engine.requests.size)
        } finally {
            release.countDown()
        }
    }

    @Test
    fun `동시 호출 상한을 넘으면 엔진에 보내지 않고 자리를 기다리다 사용할 수 없음으로 끝난다`() {
        val release = CountDownLatch(1)
        engine.respond(EVALUATE) {
            release.await(5, TimeUnit.SECONDS)
            Reply(200, FakeEngine.response("saju-report.json"))
        }
        val single = client(engine.baseUrl, readTimeout = Duration.ofMillis(200), maxConcurrent = 1)
        val executor = Executors.newVirtualThreadPerTaskExecutor()
        try {
            val holding = executor.submit<EngineReport> { single.report(reportRequest()) }
            while (engine.requests.isEmpty()) Thread.sleep(10)

            assertFailsWith<EngineUnavailableException> {
                single.today(EngineTodayRequest("request-2", LocalDate.of(2027, 3, 5), BIRTH, "career"))
            }

            assertEquals(1, engine.requests.size)
            release.countDown()
            holding.get(5, TimeUnit.SECONDS)
        } finally {
            release.countDown()
            executor.shutdownNow()
        }
    }

    private fun client(
        baseUrl: String,
        readTimeout: Duration = Duration.ofSeconds(3),
        reportTimeout: Duration = Duration.ofSeconds(5),
        maxConcurrent: Int = 4,
        serviceStandard: Boolean = false,
    ) = HttpSajuEngineClient.create(
        RestClient.builder(),
        SajuEngineProperties(
            mode = SajuEngineProperties.Mode.HTTP,
            baseUrl = baseUrl,
            readTimeout = readTimeout,
            reportTimeout = reportTimeout,
            maxConcurrent = maxConcurrent,
            retryBackoff = Duration.ofMillis(10),
            serviceStandard = serviceStandard,
        ),
    )

    private companion object {
        const val EVALUATE = "/v1/evaluate"
        const val SNAPSHOT_FAILURE = """{"error":{"code":"internal","message":"스냅샷 없음","retryable":true},"metadata":{"api":"v1"}}"""
        val BIRTH = EngineBirth("1990-01-01", LocalTime.of(10, 0), EngineCalendar.SOLAR, false, EngineSex.FEMALE)

        fun reportRequest() = EngineReportRequest("request-1", 2027, BIRTH, "wealth")
    }
}
