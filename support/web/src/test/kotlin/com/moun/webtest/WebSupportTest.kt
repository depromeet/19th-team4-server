package com.moun.webtest

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebSupportTest {

    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jsonMapper: JsonMapper

    private val client = HttpClient.newHttpClient()

    private data class Result(val status: Int, val body: JsonNode, val raw: String, val headers: HttpResponse<String>)

    private fun call(method: String, path: String, json: String? = null, accept: String? = null): Result {
        val publisher = json?.let { HttpRequest.BodyPublishers.ofString(it) } ?: HttpRequest.BodyPublishers.noBody()
        val builder = HttpRequest.newBuilder(URI.create("http://localhost:$port$path"))
            .method(method, publisher)
            .header("Content-Type", "application/json")
        accept?.let { builder.header("Accept", it) }
        val request = builder.build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        return Result(response.statusCode(), jsonMapper.readTree(response.body()), response.body(), response)
    }

    private fun assertError(result: Result, status: Int, code: String) {
        assertEquals(status, result.status, result.raw)
        assertEquals(status, result.body["status"].asInt(), result.raw)
        assertEquals(code, result.body["code"].asString(), result.raw)
        assertTrue(result.body["message"].asString().isNotBlank())
    }

    private fun fields(result: Result): List<String> {
        val errors = result.body["errors"] ?: return emptyList()
        return (0 until errors.size()).map { errors[it]["field"].asString() }
    }

    // ── 성공 응답 ──

    @Test
    fun `성공 응답은 status와 data로 감싸고 날짜와 시각 형식을 맞춘다`() {
        val result = call("GET", "/test/ok")

        assertEquals(200, result.status)
        assertEquals(200, result.body["status"].asInt())
        val data = result.body["data"]
        assertEquals("2026-12-10", data["date"].asString())
        assertEquals("09:00", data["time"].asString())
        assertEquals("2026-12-10T09:00:00+09:00", data["instant"].asString())
        assertEquals("2026-12-10T09:00:00+09:00", data["offsetDateTime"].asString())
        assertEquals("FOUNDATION", data["kind"].asString())
        assertTrue(data.has("nothing") && data["nothing"].isNull)
        assertFalse(result.body.has("code"))
        assertFalse(result.body.has("message"))
    }

    @Test
    fun `created는 HTTP 201이고 요청의 모르는 필드는 무시하며 시각은 HH_mm_ss도 받는다`() {
        val result = call(
            "POST",
            "/test/created",
            """{"name":"모운","profile":{"birthDate":"2000-01-01"},"time":"09:30:00","unknown":1}""",
        )

        assertEquals(201, result.status, result.raw)
        assertEquals(201, result.body["status"].asInt())
        assertEquals("09:30", result.body["data"]["time"].asString())
    }

    @Test
    fun `내용이 없는 성공은 200과 data null이다`() {
        val result = call("DELETE", "/test/empty")

        assertEquals(200, result.status)
        assertTrue(result.body.has("data") && result.body["data"].isNull)
    }

    // ── DomainException ──

    @Test
    fun `DomainException은 ErrorType에 맞는 status와 코드로 응답하고 예외 메시지는 내보내지 않는다`() {
        val expected = mapOf(
            TestErrorCode.TEST_INVALID to 400,
            TestErrorCode.TEST_UNAUTHENTICATED to 401,
            TestErrorCode.TEST_FORBIDDEN to 403,
            TestErrorCode.TEST_NOT_FOUND to 404,
            TestErrorCode.TEST_CONFLICT to 409,
            TestErrorCode.TEST_INTERNAL to 500,
            TestErrorCode.TEST_UNAVAILABLE to 503,
        )
        expected.forEach { (code, status) ->
            val result = call("GET", "/test/domain/${code.name}")

            assertError(result, status, code.code)
            assertEquals(code.message, result.body["message"].asString())
            assertFalse(result.raw.contains("디버깅"), result.raw)
            assertFalse(result.body.has("errors"))
        }
    }

    // ── 요청 형식 오류 ──

    @Test
    fun `body 검증에 실패하면 400 INVALID_INPUT과 중첩 필드 경로를 준다`() {
        val result = call("POST", "/test/created", """{"name":"","profile":{"birthDate":" "}}""")

        assertError(result, 400, "INVALID_INPUT")
        assertEquals(setOf("name", "profile.birthDate"), fields(result).toSet())
        assertFalse(result.raw.contains("rejected"), result.raw)
    }

    @Test
    fun `Kotlin non-null 필드가 없으면 그 필드를 필수 값으로 알려 준다`() {
        val result = call("POST", "/test/created", """{"profile":{"birthDate":"2000-01-01"}}""")

        assertError(result, 400, "INVALID_INPUT")
        assertEquals(listOf("name"), fields(result))
        assertEquals("필수 값입니다.", result.body["errors"][0]["reason"].asString())
    }

    @Test
    fun `중첩된 필드의 타입이 틀리면 그 경로를 알려 준다`() {
        val result = call("POST", "/test/created", """{"name":"모운","profile":{"birthDate":"x"},"time":"아홉시"}""")

        assertError(result, 400, "INVALID_INPUT")
        assertEquals(listOf("time"), fields(result))
        assertFalse(result.raw.contains("아홉시"), result.raw)
    }

    @Test
    fun `JSON 문법이 틀리면 400 INVALID_INPUT이다`() {
        val result = call("POST", "/test/created", """{"name":""")

        assertError(result, 400, "INVALID_INPUT")
    }

    @Test
    fun `쿼리 값의 타입이 틀리거나 없으면 400 INVALID_INPUT과 그 이름을 준다`() {
        assertEquals(listOf("count"), fields(call("GET", "/test/param?count=abc")))
        assertEquals(listOf("count"), fields(call("GET", "/test/param")))
        assertError(call("GET", "/test/param"), 400, "INVALID_INPUT")
    }

    @Test
    fun `경로 값 검증에 실패하면 400 INVALID_INPUT과 그 이름을 준다`() {
        val result = call("GET", "/test/path/-1")

        assertError(result, 400, "INVALID_INPUT")
        assertEquals(listOf("id"), fields(result))
    }

    @Test
    fun `이름을 따로 지정한 쿼리 값의 검증 실패는 요청에 쓴 이름으로 알려 준다`() {
        val result = call("GET", "/test/alias?page=0")

        assertError(result, 400, "INVALID_INPUT")
        assertEquals(listOf("page"), fields(result))
    }

    @Test
    fun `쿼리 값을 객체로 받다 변환에 실패해도 요청 값과 타입 이름을 내보내지 않는다`() {
        val result = call("GET", "/test/model?count=secret123")

        assertError(result, 400, "INVALID_INPUT")
        assertEquals(listOf("count"), fields(result))
        assertEquals("형식이 올바르지 않습니다.", result.body["errors"][0]["reason"].asString())
        assertFalse(result.raw.contains("secret123") || result.raw.contains("java."), result.raw)
    }

    @Test
    fun `쿼리 값을 객체로 받을 때 검증 실패는 제약 메시지를 쓴다`() {
        val result = call("GET", "/test/model?count=0")

        assertEquals("양수여야 합니다.", result.body["errors"][0]["reason"].asString())
    }

    @Test
    fun `지원하지 않는 메서드는 405와 INVALID_INPUT이고 Allow 헤더를 유지한다`() {
        val result = call("POST", "/test/ok", "{}")

        assertError(result, 405, "INVALID_INPUT")
        assertTrue(result.headers.headers().firstValue("Allow").isPresent)
    }

    // ── Swagger 문서 인터페이스 ──

    @Test
    fun `문서 인터페이스를 구현한 Controller도 파라미터 제약을 검사한다`() {
        val invalid = call("GET", "/test/docs/0")

        assertError(invalid, 400, "INVALID_INPUT")
        assertEquals(listOf("id"), fields(invalid))
        assertEquals(200, call("GET", "/test/docs/1").status)
    }

    @Test
    fun `문서 인터페이스의 설명이 API 문서에 나오고 에러 응답은 ApiErrorResponse 스키마다`() {
        val operation = call("GET", "/v3/api-docs").body["paths"]["/test/docs/{id}"]["get"]

        assertEquals("문서 인터페이스 테스트", operation["summary"].asString())
        assertEquals(
            "#/components/schemas/ApiErrorResponse",
            operation["responses"]["400"]["content"]["*/*"]["schema"]["\$ref"].asString(),
        )
    }

    // ── 404, 500 ──

    @Test
    fun `없는 경로는 404 NOT_FOUND다`() {
        assertError(call("GET", "/no-such-path"), 404, "NOT_FOUND")
    }

    @Test
    fun `예상하지 못한 예외와 require 실패는 500 INTERNAL_ERROR이고 내부 정보를 내보내지 않는다`() {
        listOf("/test/boom", "/test/require").forEach { path ->
            val result = call("GET", path)

            assertError(result, 500, "INTERNAL_ERROR")
            assertFalse(result.raw.contains("SELECT") || result.raw.contains("전제"), result.raw)
            assertFalse(result.raw.contains("Exception"), result.raw)
        }
    }

    // ── Controller 밖 ──

    @Test
    fun `필터가 ApiErrorResponseWriter로 쓴 응답도 같은 형식이다`() {
        val result = call("GET", "/filter/writer")

        assertError(result, 401, "TEST_UNAUTHENTICATED")
        assertTrue(result.headers.headers().firstValue("Content-Type").get().startsWith("application/json"))
    }

    @Test
    fun `필터에서 던진 DomainException은 그 코드로 응답한다`() {
        val result = call("GET", "/filter/domain")

        assertError(result, 401, "TEST_UNAUTHENTICATED")
        assertFalse(result.raw.contains("디버깅"), result.raw)
    }

    @Test
    fun `필터에서 던진 예상하지 못한 예외는 500 INTERNAL_ERROR다`() {
        val result = call("GET", "/filter/boom")

        assertError(result, 500, "INTERNAL_ERROR")
        assertFalse(result.raw.contains("내부 정보"), result.raw)
    }

    // ── Accept 헤더 ──

    @Test
    fun `Accept가 JSON이 아니어도 에러 응답은 JSON으로 쓴다`() {
        val cases = listOf(
            "/test/domain/TEST_CONFLICT" to 409,
            "/test/boom" to 500,
            "/test/param?count=abc" to 400,
            "/no-such-path" to 404,
            "/filter/domain" to 401,
            "/filter/boom" to 500,
        )
        cases.forEach { (path, status) ->
            val result = call("GET", path, accept = "application/xml")

            assertEquals(status, result.status, "$path ${result.raw}")
            assertTrue(result.headers.headers().firstValue("Content-Type").get().startsWith("application/json"), path)
            assertEquals(status, result.body["status"].asInt(), path)
        }
    }

    @Test
    fun `응답할 수 없는 Accept면 406 INVALID_INPUT을 JSON으로 준다`() {
        val result = call("GET", "/test/ok", accept = "application/xml")

        assertError(result, 406, "INVALID_INPUT")
        assertTrue(result.headers.headers().firstValue("Content-Type").get().startsWith("application/json"))
    }

    // ── Swagger ──

    @Test
    fun `API 문서에 에러 응답 스키마와 Bearer 보안 스키마가 있다`() {
        val result = call("GET", "/v3/api-docs")

        assertEquals(200, result.status)
        assertTrue(result.body["components"]["schemas"].has("ApiErrorResponse"), result.raw)
        assertTrue(result.body["components"]["securitySchemes"].has("bearerAuth"), result.raw)
    }
}
