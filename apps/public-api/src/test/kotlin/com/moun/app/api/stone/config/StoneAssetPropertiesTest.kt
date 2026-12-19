package com.moun.app.api.stone.config

import com.moun.app.api.stone.service.StoneAssetUrls
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class StoneAssetPropertiesTest {
    private val runner = ApplicationContextRunner().withUserConfiguration(Config::class.java)

    @Test
    fun `설정이 없으면 버전 1, 이미지 107장, 최근 10개 피하기, 주소 없음이다`() {
        runner.run { context ->
            val properties = context.getBean(StoneAssetProperties::class.java)
            assertEquals(1, properties.version)
            assertEquals(107, properties.count)
            assertEquals(10, properties.recent)
            assertEquals("", properties.baseUrl)
            assertNull(StoneAssetUrls(properties).of(1))
        }
    }

    @Test
    fun `주소 끝의 슬래시를 빼고 버전과 번호로 URL을 만들며 번호가 없으면 null이다`() {
        runner.withPropertyValues(
            "stone.asset.version=3",
            "stone.asset.base-url=https://assets.example/",
        ).run { context ->
            val urls = StoneAssetUrls(context.getBean(StoneAssetProperties::class.java))
            assertEquals("https://assets.example/stones/v3/47.png", urls.of(47))
            assertNull(urls.of(null))
        }
    }

    @Test
    fun `잘못된 값이면 앱이 뜨지 않는다`() {
        for (property in listOf(
            "stone.asset.version=0",
            "stone.asset.count=0",
            "stone.asset.recent=-1",
            "stone.asset.base-url=http://assets.example",
        )) {
            runner.withPropertyValues(property).run { context ->
                val failure = assertNotNull(context.startupFailure, property)
                assertIs<IllegalArgumentException>(generateSequence<Throwable>(failure) { it.cause }.last(), property)
            }
        }
    }

    @EnableConfigurationProperties(StoneAssetProperties::class)
    class Config
}
