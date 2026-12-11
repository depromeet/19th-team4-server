package com.moun.app.infra.ai

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.ai.chat.messages.AssistantMessage
import org.springframework.ai.chat.model.ChatModel
import org.springframework.ai.chat.model.ChatResponse
import org.springframework.ai.chat.model.Generation
import org.springframework.ai.chat.prompt.Prompt
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import java.time.Duration
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpringAiLlmClientTest {

    data class Answer(val name: String, val score: Int)

    private class FakeChatModel(private val reply: (Prompt) -> String) : ChatModel {
        var lastPrompt: Prompt? = null

        override fun call(prompt: Prompt): ChatResponse {
            lastPrompt = prompt
            return ChatResponse(listOf(Generation(AssistantMessage(reply(prompt)))))
        }
    }

    private val clients = mutableListOf<SpringAiLlmClient>()

    private fun client(model: ChatModel) = SpringAiLlmClient(model).also { clients += it }

    @AfterEach
    fun tearDown() = clients.forEach { it.destroy() }

    private fun request(user: String = "1990-06-15 10:00 출생", timeout: Duration = Duration.ofSeconds(5)) =
        LlmRequest(purpose = "test.answer", system = "규칙을 지켜 답한다", user = user, timeout = timeout)

    @Test
    fun `응답 JSON을 지정한 타입으로 읽는다`() {
        val model = FakeChatModel { """{"name": "갑자", "score": 72}""" }

        val answer: Answer = client(model).generate(request())

        assertEquals(Answer("갑자", 72), answer)
    }

    @Test
    fun `system과 user 내용을 함께 보낸다`() {
        val model = FakeChatModel { """{"name": "갑자", "score": 72}""" }

        client(model).generate<Answer>(request())

        val contents = model.lastPrompt!!.instructions.joinToString("\n") { it.text.orEmpty() }
        assertContains(contents, "규칙을 지켜 답한다")
        assertContains(contents, "1990-06-15 10:00 출생")
    }

    @Test
    fun `JSON이 아니면 응답 본문을 남기지 않고 LlmResponseException을 던진다`() {
        val model = FakeChatModel { "개인정보가 담긴 응답 문장" }

        val error = assertThrows<LlmResponseException> { client(model).generate<Answer>(request()) }

        assertEquals("test.answer", error.purpose)
        assertFalse(error.stackTraceToString().contains("개인정보가 담긴 응답 문장"))
    }

    @Test
    @ExtendWith(OutputCaptureExtension::class)
    fun `응답을 읽지 못해도 로그에 프롬프트와 응답 본문이 남지 않는다`(output: CapturedOutput) {
        val model = FakeChatModel { "개인정보가 담긴 응답 문장" }

        assertThrows<LlmResponseException> { client(model).generate<Answer>(request(user = "1990-06-15 10:00 출생")) }

        assertContains(output.all, "LLM 호출 실패: purpose=test.answer")
        assertFalse(output.all.contains("개인정보가 담긴 응답 문장"))
        assertFalse(output.all.contains("1990-06-15"))
    }

    @Test
    fun `남은 시간이 없으면 요청을 보내지 않고 LlmTimeoutException을 던진다`() {
        var called = false
        val model = FakeChatModel { called = true; """{"name":"갑자","score":70}""" }

        assertThrows<LlmTimeoutException> { client(model).generate<Answer>(request(timeout = Duration.ZERO)) }
        assertFalse(called)
    }

    @Test
    fun `필수 필드가 빠지면 LlmResponseException을 던진다`() {
        val model = FakeChatModel { """{"name": "갑자"}""" }

        assertThrows<LlmResponseException> { client(model).generate<Answer>(request()) }
    }

    @Test
    fun `시간 안에 응답이 없으면 LlmTimeoutException을 던지고 기다리지 않는다`() {
        val model = FakeChatModel {
            Thread.sleep(5_000)
            """{"name": "갑자", "score": 72}"""
        }

        val startedAt = System.nanoTime()
        assertThrows<LlmTimeoutException> { client(model).generate<Answer>(request(timeout = Duration.ofMillis(200))) }

        assertTrue(Duration.ofNanos(System.nanoTime() - startedAt) < Duration.ofSeconds(2))
    }

    @Test
    fun `호출이 실패하면 LlmCallException을 던진다`() {
        val model = FakeChatModel { throw IllegalStateException("rate limited") }

        val error = assertThrows<LlmCallException> { client(model).generate<Answer>(request()) }

        assertEquals("test.answer", error.purpose)
    }

    @Test
    fun `호출 실패 예외에 제공사 오류 메시지를 원인으로 붙이지 않는다`() {
        // 제공사 오류 메시지에 사용자 입력이 인용돼도 로그에 남지 않아야 한다
        val model = FakeChatModel { throw IllegalStateException("invalid request: 1990-06-15 10:00 출생") }

        val error = assertThrows<LlmCallException> { client(model).generate<Answer>(request()) }

        assertNull(error.cause)
        assertContains(error.message.orEmpty(), "IllegalStateException")
        assertFalse(error.stackTraceToString().contains("1990-06-15"))
    }

    @Test
    fun `요청을 문자열로 바꿔도 프롬프트가 나오지 않는다`() {
        val text = request(user = "고민: 이직").toString()

        assertFalse(text.contains("이직"))
        assertContains(text, "test.answer")
    }
}
