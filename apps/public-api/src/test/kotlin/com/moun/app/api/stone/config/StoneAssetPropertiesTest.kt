package com.moun.app.api.stone.config

import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

class StoneAssetPropertiesTest {
    private val runner = ApplicationContextRunner().withUserConfiguration(Config::class.java)

    @Test
    fun `설정이 없으면 최근 미션돌 10개를 피하고 주소가 없다`() {
        runner.run { context ->
            val properties = context.getBean(StoneAssetProperties::class.java)
            assertEquals(10, properties.recent)
            assertEquals("", properties.baseUrl)
        }
    }

    @Test
    fun `주소의 앞뒤 공백과 끝의 슬래시를 뺀다`() {
        runner.withPropertyValues("stone.asset.base-url= https://assets.example/ ").run { context ->
            assertEquals("https://assets.example", context.getBean(StoneAssetProperties::class.java).baseUrl)
        }
    }

    @Test
    fun `잘못된 값이면 앱이 뜨지 않는다`() {
        for (property in listOf("stone.asset.recent=-1", "stone.asset.base-url=http://assets.example")) {
            runner.withPropertyValues(property).run { context ->
                val failure = assertNotNull(context.startupFailure, property)
                assertIs<IllegalArgumentException>(generateSequence<Throwable>(failure) { it.cause }.last(), property)
            }
        }
    }

    @EnableConfigurationProperties(StoneAssetProperties::class)
    class Config
}
