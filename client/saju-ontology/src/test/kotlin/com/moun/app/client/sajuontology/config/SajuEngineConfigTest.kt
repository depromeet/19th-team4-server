package com.moun.app.client.sajuontology.config

import com.moun.app.client.sajuontology.SajuEngineClient
import com.moun.app.client.sajuontology.StubSajuEngineClient
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.web.client.RestClient
import kotlin.test.assertContains
import kotlin.test.assertIs
import kotlin.test.assertNotNull

class SajuEngineConfigTest {

    private val runner = ApplicationContextRunner()
        .withBean(RestClient.Builder::class.java, { RestClient.builder() })
        .withUserConfiguration(SajuEngineConfig::class.java)

    @Test
    fun `설정이 없으면 stub을 쓴다`() {
        runner.run { context ->
            assertIs<StubSajuEngineClient>(context.getBean(SajuEngineClient::class.java))
        }
    }

    @Test
    fun `http이면 주소로 HTTP 구현을 쓴다`() {
        runner.withPropertyValues("saju-engine.mode=http", "saju-engine.base-url=http://127.0.0.1:8788").run { context ->
            assertNotNull(context.getBean(SajuEngineClient::class.java))
            assertContains(context.getBean(SajuEngineClient::class.java).javaClass.simpleName, "Http")
        }
    }

    @Test
    fun `운영 프로필에서 stub이면 뜨지 않는다`() {
        runner.withPropertyValues("spring.profiles.active=prod").run { context ->
            assertContains(rootMessage(context.startupFailure), "stub")
        }
    }

    @Test
    fun `http인데 주소가 비어 있으면 뜨지 않는다`() {
        runner.withPropertyValues("spring.profiles.active=prod", "saju-engine.mode=http").run { context ->
            assertContains(rootMessage(context.startupFailure), "base-url")
        }
    }

    private fun rootMessage(error: Throwable?): String =
        generateSequence(assertNotNull(error)) { it.cause }.last().message.orEmpty()
}
