package com.moun.app.client.sajuontology

import com.sun.net.httpserver.HttpServer
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode
import java.net.InetSocketAddress
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * 테스트용 가짜 엔진. 실제 HTTP로 받고 경로마다 정해 둔 응답을 돌려준다.
 * 실제 엔진을 띄우지 않고 클라이언트의 요청 봉투, 응답 읽기, 다시 부르기, 시간 초과를 확인한다.
 *
 * 응답 예시는 엔진 저장소의 계약 예시(contracts/examples)를 복사해 둔 것이다. 복사한 커밋은 `engine/SOURCE.txt`에 있다.
 */
class FakeEngine : AutoCloseable {

    data class Reply(val status: Int, val body: String, val delay: Duration = Duration.ZERO)

    data class Recorded(val method: String, val path: String, val body: String, val requestId: String?)

    private val replies = ConcurrentHashMap<String, (body: JsonNode?) -> Reply>()
    val requests: MutableList<Recorded> = CopyOnWriteArrayList()

    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            exchange.use {
                val path = it.requestURI.path
                val body = it.requestBody.readAllBytes().decodeToString()
                requests += Recorded(it.requestMethod, path, body, it.requestHeaders.getFirst("x-request-id"))
                val reply = replies[path]?.invoke(body.takeIf(String::isNotBlank)?.let(mapper::readTree))
                    ?: Reply(404, """{"error":{"code":"not_found","message":"없음","retryable":false}}""")
                if (!reply.delay.isZero) Thread.sleep(reply.delay.toMillis())
                val bytes = reply.body.encodeToByteArray()
                it.responseHeaders.add("Content-Type", "application/json")
                it.sendResponseHeaders(reply.status, bytes.size.toLong())
                it.responseBody.write(bytes)
            }
        }
        // 응답을 붙잡는 처리기가 다른 요청을 막지 않게 요청마다 스레드를 쓴다
        executor = Executors.newVirtualThreadPerTaskExecutor()
        start()
    }

    val baseUrl: String get() = "http://127.0.0.1:${server.address.port}"

    fun reply(path: String, reply: Reply) {
        replies[path] = { reply }
    }

    /** 요청 본문을 보고 응답을 만든다. 요청마다 다른 답이 필요할 때 쓴다 */
    fun respond(path: String, handler: (body: JsonNode?) -> Reply) {
        replies[path] = handler
    }

    /** 엔진 저장소의 계약 예시(contracts/examples) 하나의 response를 그대로 돌려준다 */
    fun replyExample(path: String, example: String, status: Int = 200) {
        reply(path, Reply(status, mapper.writeValueAsString(example(example).get("response"))))
    }

    /** 마지막 요청 본문 */
    fun lastBody(): JsonNode = bodyOf(requests.last())

    fun bodyOf(recorded: Recorded): JsonNode = mapper.readTree(recorded.body)

    override fun close() {
        server.stop(0)
    }

    companion object {
        val mapper: JsonMapper = JsonMapper.builder().build()

        /** 계약 예시 하나(`request`, `response`) */
        fun example(name: String): ObjectNode {
            val stream = requireNotNull(FakeEngine::class.java.getResourceAsStream("/engine/$name")) { "$name 예시가 없습니다" }
            return stream.use { mapper.readTree(it) as ObjectNode }
        }

        /** 계약 예시 하나의 응답 봉투 원문 */
        fun response(name: String): String = mapper.writeValueAsString(example(name).get("response"))
    }
}
