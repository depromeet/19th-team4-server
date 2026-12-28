package com.moun.app.infra.ai

import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.ai.anthropic.AnthropicChatModel
import org.springframework.ai.anthropic.AnthropicChatOptions
import java.time.Duration
import kotlin.test.assertEquals

/**
 * 실제 Claude를 불러 JSON 응답을 타입으로 읽는지 확인한다. 비용이 들어 기본 실행에서 빠진다.
 *
 * ```
 * ANTHROPIC_API_KEY=... ./gradlew :infra:ai:test -PllmTests --tests '*LlmTest'
 * ```
 */
@Tag("llm")
class SpringAiLlmClientLlmTest {

    data class Sum(val result: Int)

    @Test
    fun `Claude 응답을 타입으로 읽는다`() {
        val apiKey = System.getenv("ANTHROPIC_API_KEY")
        assumeTrue(!apiKey.isNullOrBlank(), "ANTHROPIC_API_KEY가 없어 건너뜁니다")

        val model = AnthropicChatModel.builder()
            .options(
                AnthropicChatOptions.builder()
                    .apiKey(apiKey)
                    .model(System.getenv("LLM_MODEL") ?: "claude-sonnet-5-6")
                    .maxTokens(2000)
                    .build(),
            )
            .build()
        val client = SpringAiLlmClient(model)

        val sum: Sum = client.generate(
            LlmRequest(
                purpose = "test.sum",
                system = "주어진 두 수를 더해 result에 담는다.",
                user = "17 + 25",
                timeout = Duration.ofSeconds(30),
            ),
        )

        assertEquals(42, sum.result)
        client.destroy()
    }
}
