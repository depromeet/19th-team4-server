package com.moun.app.infra.ai

import org.slf4j.LoggerFactory
import org.springframework.ai.chat.client.AdvisorParams
import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.model.ChatModel
import org.springframework.beans.factory.DisposableBean
import org.springframework.stereotype.Component
import tools.jackson.core.JacksonException
import java.time.Duration
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Spring AI로 [LlmClient]를 구현한다. 어떤 제공사를 쓸지는 의존성에 넣은 starter와 설정(ai.yml)이 정한다.
 *
 * - 응답 형식: 제공사가 JSON 스키마 강제를 지원하면 그것을 쓰고, 아니면 Spring AI가 프롬프트에 형식 지시를 붙인다.
 * - 시간 제한: 호출을 가상 스레드에서 돌리고, [LlmRequest.timeout]이 지나면 기다리기를 멈추고 작업 취소(인터럽트)를 요청한 뒤
 *   [LlmTimeoutException]을 던진다. 이미 보낸 HTTP 요청과 SDK의 재시도는 인터럽트에 반응할 때까지 계속될 수 있다.
 *   남은 시간이 없으면 요청을 보내지 않는다.
 * - 로그: 목적, 걸린 시간, 결과만 남긴다. 프롬프트와 응답 본문은 남기지 않는다.
 */
@Component
class SpringAiLlmClient(
    chatModel: ChatModel,
) : LlmClient, DisposableBean {

    private val log = LoggerFactory.getLogger(javaClass)
    private val chatClient = ChatClient.create(chatModel)
    private val executor = Executors.newVirtualThreadPerTaskExecutor()

    override fun <T : Any> generate(request: LlmRequest, responseType: Class<T>): T {
        val startedAt = System.nanoTime()
        // 보낸 뒤 취소하면 비용만 들고 결과는 버려지므로, 남은 시간이 없으면 보내지 않는다
        if (request.timeout <= Duration.ZERO) {
            throw failed(request, startedAt, LlmTimeoutException(request.purpose, request.timeout))
        }
        val future = executor.submit<T?> { call(request, responseType) }
        try {
            val result = future.get(request.timeout.toMillis(), TimeUnit.MILLISECONDS)
                ?: throw LlmResponseException(request.purpose, "empty")
            log.info("LLM 호출 성공: purpose={}, elapsedMs={}", request.purpose, elapsedMs(startedAt))
            return result
        } catch (e: TimeoutException) {
            future.cancel(true)
            throw failed(request, startedAt, LlmTimeoutException(request.purpose, request.timeout))
        } catch (e: InterruptedException) {
            future.cancel(true)
            Thread.currentThread().interrupt()
            throw failed(request, startedAt, LlmCallException(request.purpose, e))
        } catch (e: ExecutionException) {
            throw failed(request, startedAt, translate(request, e.cause ?: e))
        } catch (e: LlmException) {
            throw failed(request, startedAt, e)
        }
    }

    private fun <T : Any> call(request: LlmRequest, responseType: Class<T>): T? =
        chatClient.prompt()
            .advisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
            .system(request.system)
            .user(request.user)
            .call()
            .entity(responseType)

    private fun translate(request: LlmRequest, error: Throwable): LlmException =
        if (error.causeChain().any { it is JacksonException }) {
            // JSON 파싱 예외 메시지에는 응답 일부가 들어 있어 원인으로 붙이지 않는다
            LlmResponseException(request.purpose, "invalid_json")
        } else {
            LlmCallException(request.purpose, error)
        }

    private fun failed(request: LlmRequest, startedAt: Long, error: LlmException): LlmException {
        log.warn(
            "LLM 호출 실패: purpose={}, elapsedMs={}, type={}",
            request.purpose,
            elapsedMs(startedAt),
            error.javaClass.simpleName,
        )
        return error
    }

    private fun elapsedMs(startedAt: Long): Long = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)

    private fun Throwable.causeChain(): Sequence<Throwable> = generateSequence(this) { it.cause }

    override fun destroy() {
        executor.shutdownNow()
    }
}
