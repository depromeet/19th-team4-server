package com.moun.app.api.common.security

import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.context.properties.bind.validation.BindValidationException
import org.springframework.boot.test.context.assertj.AssertableApplicationContext
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.validation.FieldError
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

class AccessTokenPropertiesTest {
    private val runner = ApplicationContextRunner()
        .withUserConfiguration(Config::class.java)
        .withPropertyValues("auth.access-token.ttl=30m")

    @Test
    fun `서명 키가 비어 있으면 앱이 뜨지 않는다`() {
        runner.withPropertyValues("auth.access-token.secret=").run { context ->
            assertEquals(setOf("secret"), invalidFields(context))
        }
    }

    @Test
    fun `서명 키가 256비트보다 짧으면 앱이 뜨지 않는다`() {
        runner.withPropertyValues("auth.access-token.secret=${secretOf(31)}").run { context ->
            assertEquals(setOf("secretValid"), invalidFields(context))
        }
    }

    @Test
    fun `서명 키가 Base64가 아니면 앱이 뜨지 않는다`() {
        runner.withPropertyValues("auth.access-token.secret=not-base64!").run { context ->
            assertEquals(setOf("secretValid"), invalidFields(context))
        }
    }

    @Test
    fun `256비트 키는 Base64를 풀어 쓴다`() {
        runner.withPropertyValues("auth.access-token.secret=${secretOf(32)}").run { context ->
            assertEquals(32, context.getBean(AccessTokenProperties::class.java).key.size)
        }
    }

    private fun secretOf(bytes: Int) = Base64.getEncoder().encodeToString(ByteArray(bytes) { it.toByte() })

    private fun invalidFields(context: AssertableApplicationContext): Set<String> {
        val failure = assertNotNull(context.startupFailure)
        val cause = assertIs<BindValidationException>(generateSequence(failure) { it.cause }.last())
        return cause.validationErrors.allErrors.map { (it as FieldError).field }.toSet()
    }

    @EnableConfigurationProperties(AccessTokenProperties::class)
    class Config
}
