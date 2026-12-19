package com.moun.app.client.sajuontology

import com.moun.app.client.sajuontology.config.SajuEngineProperties
import com.moun.app.client.sajuontology.error.EngineException
import com.moun.app.client.sajuontology.error.EngineFailureException
import com.moun.app.client.sajuontology.error.EngineRejectedException
import com.moun.app.client.sajuontology.error.EngineUnavailableException
import com.moun.app.client.sajuontology.json.EngineJson
import com.moun.app.client.sajuontology.json.EngineRequestWriter
import com.moun.app.client.sajuontology.json.child
import com.moun.app.client.sajuontology.json.string
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import tools.jackson.core.JacksonException
import tools.jackson.databind.node.ObjectNode
import java.net.http.HttpClient
import java.time.Duration
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

/**
 * 사주 엔진을 HTTP로 부른다.
 *
 * - 결과 리포트와 오늘은 한도가 달라 RestClient를 따로 둔다. 연결과 읽기에 같은 한도를 건다.
 * - 동시에 보내는 요청 수에 상한을 둔다. 자리를 기다리는 시간도 한도 안에 든다.
 * - 503, 시간 초과, 연결 실패만 [SajuEngineProperties.retryCount]번 다시 부른다. 400은 요청을 잘못 만든 것이고,
 *   500은 엔진 결함이라 다시 불러도 같다. 부른 쪽이 시간을 넘겨 끊은(인터럽트) 호출은 다시 부르지 않는다.
 * - 로그에는 요청 ID, 상태, 오류 코드, 시도 차례만 남긴다. 요청·응답 본문에는 생년월일이 있을 수 있다.
 */
internal class HttpSajuEngineClient(
    private val todayClient: RestClient,
    private val reportClient: RestClient,
    private val properties: SajuEngineProperties,
) : SajuEngineClient {
    private val permits = Semaphore(properties.maxConcurrent, true)

    override fun today(request: EngineTodayRequest): EngineToday {
        val body = EngineRequestWriter.today(request, properties.serviceStandard)
        val raw = call(todayClient, EngineRequestWriter.TODAY_QUESTION, request.requestId, body, properties.readTimeout)
        val today = read(request.requestId) { EngineToday.parse(raw) }
        checkMajor(EngineRequestWriter.TODAY_QUESTION, today.version.question, request.requestId)
        return today
    }

    override fun report(request: EngineReportRequest): EngineReport {
        val body = EngineRequestWriter.report(request, properties.serviceStandard)
        val raw = call(reportClient, EngineRequestWriter.REPORT_QUESTION, request.requestId, body, properties.reportTimeout)
        val report = read(request.requestId) { EngineReport.parse(raw) }
        checkMajor(EngineRequestWriter.REPORT_QUESTION, report.version.question, request.requestId)
        return report
    }

    private fun call(client: RestClient, question: String, requestId: String, body: ObjectNode, timeout: Duration): String {
        val payload = EngineJson.mapper.writeValueAsBytes(body)
        var attempt = 1
        while (true) {
            val started = System.nanoTime()
            val outcome = try {
                withPermit(timeout) { send(client, payload, requestId) }
            } catch (e: Interrupted) {
                log.warn("사주 엔진 호출을 부른 쪽이 끊었습니다: question={}, requestId={}, attempt={}", question, requestId, attempt)
                throw EngineUnavailableException("사주 엔진 호출이 끊겼습니다: requestId=$requestId", e.cause)
            }
            when (outcome) {
                is Outcome.Success -> {
                    log.debug("사주 엔진 응답: question={}, requestId={}, attempt={}, elapsedMs={}", question, requestId, attempt, elapsedMs(started))
                    return outcome.body
                }
                is Outcome.Failed -> {
                    log.warn(
                        "사주 엔진 호출 실패: question={}, requestId={}, status={}, code={}, attempt={}, elapsedMs={}",
                        question, requestId, outcome.status, outcome.code, attempt, elapsedMs(started),
                    )
                    if (!outcome.retryable) throw outcome.exception(requestId)
                    if (attempt > properties.retryCount || Thread.currentThread().isInterrupted) throw outcome.exception(requestId)
                    if (!sleep(properties.retryBackoff)) throw outcome.exception(requestId)
                    attempt++
                }
            }
        }
    }

    private fun send(client: RestClient, payload: ByteArray, requestId: String): Outcome = try {
        client.post()
            .uri(EVALUATE_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .header(REQUEST_ID_HEADER, requestId)
            .body(payload)
            .exchange { _, response ->
                val status = response.statusCode.value()
                val text = response.body.readAllBytes().toString(Charsets.UTF_8)
                if (response.statusCode.is2xxSuccessful) Outcome.Success(text) else failure(status, text)
            }
    } catch (e: ResourceAccessException) {
        // 부른 쪽이 시간을 넘겨 끊었다. 다시 보내면 이미 끝난 일이 자리를 더 쥔다
        if (Thread.currentThread().isInterrupted || generateSequence<Throwable>(e) { it.cause }.any { it is InterruptedException }) {
            throw Interrupted(e)
        }
        Outcome.Failed(null, null, retryable = true, cause = e)
    } catch (e: RestClientException) {
        Outcome.Failed(null, null, retryable = false, cause = e)
    }

    private fun failure(status: Int, body: String): Outcome.Failed {
        // 오류 본문이 없거나 깨졌어도(프록시 오류 등) 상태로 가른다
        val code = try {
            EngineJson.mapper.readTree(body).child("error").string("code")
        } catch (e: JacksonException) {
            null
        }
        return Outcome.Failed(status, code, retryable = status == SERVICE_UNAVAILABLE)
    }

    private fun withPermit(timeout: Duration, block: () -> Outcome): Outcome {
        val acquired = try {
            permits.tryAcquire(timeout.toNanos(), TimeUnit.NANOSECONDS)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw Interrupted(e)
        }
        // 자리를 얻지 못한 것은 엔진이 바쁜 것이라 시간 초과와 같게 다룬다
        if (!acquired) return Outcome.Failed(null, null, retryable = true)
        try {
            return block()
        } finally {
            permits.release()
        }
    }

    private inline fun <T> read(requestId: String, parse: () -> T): T = try {
        parse()
    } catch (e: IllegalArgumentException) {
        throw EngineFailureException("사주 엔진 응답을 읽을 수 없습니다: requestId=$requestId", e)
    }

    private fun checkMajor(question: String, answered: String, requestId: String) {
        // 주 버전이 다르면 칸 이름이 바뀌었을 수 있어 쓰지 않는다
        if (!answered.startsWith("$question.") && answered != question) {
            throw EngineFailureException("사주 엔진이 고정한 주 버전과 다른 판으로 답했습니다: question=$answered, requestId=$requestId")
        }
    }

    private fun sleep(duration: Duration): Boolean = try {
        Thread.sleep(duration)
        true
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        false
    }

    private fun elapsedMs(started: Long): Long = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)

    private sealed interface Outcome {
        class Success(val body: String) : Outcome

        /**
         * @property status HTTP 상태. 닿지 못했거나 자리를 얻지 못했으면 null
         * @property code 엔진 오류 코드
         */
        class Failed(val status: Int?, val code: String?, val retryable: Boolean, val cause: Throwable? = null) : Outcome {
            fun exception(requestId: String): EngineException {
                val message = "사주 엔진 호출 실패: requestId=$requestId, status=$status, code=$code"
                return when {
                    retryable -> EngineUnavailableException(message, cause)
                    status == BAD_REQUEST -> EngineRejectedException(code, message)
                    else -> EngineFailureException(message, cause)
                }
            }
        }
    }

    private class Interrupted(cause: Throwable) : RuntimeException(cause)

    companion object {
        private val log = LoggerFactory.getLogger(HttpSajuEngineClient::class.java)

        private const val EVALUATE_PATH = "/v1/evaluate"
        private const val REQUEST_ID_HEADER = "x-request-id"
        private const val BAD_REQUEST = 400
        private const val SERVICE_UNAVAILABLE = 503

        fun create(builder: RestClient.Builder, properties: SajuEngineProperties): HttpSajuEngineClient {
            val baseUrl = checkNotNull(properties.baseUrl?.takeIf { it.isNotBlank() }) { "saju-engine.base-url이 비어 있습니다" }
            fun restClient(timeout: Duration): RestClient {
                val httpClient = HttpClient.newBuilder().connectTimeout(timeout).build()
                return builder.clone()
                    .baseUrl(baseUrl)
                    .requestFactory(JdkClientHttpRequestFactory(httpClient).apply { setReadTimeout(timeout) })
                    .build()
            }
            return HttpSajuEngineClient(restClient(properties.readTimeout), restClient(properties.reportTimeout), properties)
        }
    }
}
