package com.moun.app.api.common.config

import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.context.properties.bind.validation.BindValidationException
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.validation.FieldError
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

class CorsPropertiesTest {
    private val runner = ApplicationContextRunner().withUserConfiguration(Config::class.java)

    @Test
    fun `허용할 origin이 비어 있으면 앱이 뜨지 않는다`() {
        runner.withPropertyValues("cors.allowed-origins=").run { context ->
            val failure = assertNotNull(context.startupFailure)
            val cause = assertIs<BindValidationException>(generateSequence(failure) { it.cause }.last())
            assertEquals(listOf("allowedOrigins"), cause.validationErrors.allErrors.map { (it as FieldError).field })
        }
    }

    @Test
    fun `쉼표로 여러 origin을 받는다`() {
        runner.withPropertyValues("cors.allowed-origins=https://a.example,https://b.example").run { context ->
            assertEquals(listOf("https://a.example", "https://b.example"), context.getBean(CorsProperties::class.java).allowedOrigins)
        }
    }

    @EnableConfigurationProperties(CorsProperties::class)
    class Config
}
