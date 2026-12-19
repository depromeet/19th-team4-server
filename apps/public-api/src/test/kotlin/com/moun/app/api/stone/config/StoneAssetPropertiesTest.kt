package com.moun.app.api.stone.config

import com.moun.app.api.stone.service.StoneAssetUrls
import com.moun.app.domain.stone.entity.StoneType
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
    fun `설정이 없으면 미션돌 107장과 최근 10개 피하기, 주춧돌 일간마다 10장, 주소 없음이다`() {
        runner.run { context ->
            val properties = context.getBean(StoneAssetProperties::class.java)
            assertEquals(1, properties.mission.version)
            assertEquals(107, properties.mission.count)
            assertEquals(10, properties.mission.recent)
            assertEquals(1, properties.foundation.version)
            assertEquals(10, properties.foundation.perStem)
            assertEquals("", properties.baseUrl)
            assertNull(StoneAssetUrls(properties).of(StoneType.MISSION, 1))
        }
    }

    @Test
    fun `주소 끝의 슬래시를 빼고 돌 종류와 버전, 번호로 WebP URL을 만들며 번호가 없으면 null이다`() {
        runner.withPropertyValues(
            "stone.asset.mission.version=3",
            "stone.asset.foundation.version=2",
            "stone.asset.base-url=https://assets.example/",
        ).run { context ->
            val urls = StoneAssetUrls(context.getBean(StoneAssetProperties::class.java))
            assertEquals("https://assets.example/stones/mission/v3/47.webp", urls.of(StoneType.MISSION, 47))
            assertEquals("https://assets.example/stones/foundation/v2/23.webp", urls.of(StoneType.FOUNDATION, 23))
            assertNull(urls.of(StoneType.FOUNDATION, null))
        }
    }

    @Test
    fun `잘못된 값이면 앱이 뜨지 않는다`() {
        for (property in listOf(
            "stone.asset.mission.version=0",
            "stone.asset.mission.count=0",
            "stone.asset.mission.recent=-1",
            "stone.asset.foundation.version=0",
            "stone.asset.foundation.per-stem=0",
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
