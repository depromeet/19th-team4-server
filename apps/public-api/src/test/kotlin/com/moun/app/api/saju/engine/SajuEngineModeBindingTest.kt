package com.moun.app.api.saju.engine

import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.bind.Binder
import org.springframework.boot.context.properties.source.ConfigurationPropertySources
import org.springframework.core.env.MapPropertySource
import org.springframework.core.env.StandardEnvironment
import org.springframework.core.env.SystemEnvironmentPropertySource
import kotlin.test.assertEquals

class SajuEngineModeBindingTest {

    @Test
    fun `엔진 클라이언트 구현을 고르는 환경 변수는 분석 경로 스위치에 붙지 않는다`() {
        // 배포 설정은 SAJU_ENGINE_MODE=http를 준다. 경로 스위치가 이 값을 읽으면 앱이 뜨지 않는다
        val mode = bind(
            env = mapOf("SAJU_ENGINE_MODE" to "http"),
            properties = mapOf("${SajuEngineMode.PREFIX}.mode" to "ontology"),
        )

        assertEquals(SajuEngineMode.Mode.ONTOLOGY, mode.mode)
    }

    @Test
    fun `경로 스위치가 없으면 사주 엔진 경로다`() {
        val mode = bind(env = mapOf("SAJU_ENGINE_MODE" to "stub"), properties = emptyMap())

        assertEquals(SajuEngineMode.Mode.ONTOLOGY, mode.mode)
    }

    private fun bind(env: Map<String, Any>, properties: Map<String, Any>): SajuEngineMode {
        val environment = StandardEnvironment()
        environment.propertySources.apply {
            remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME)
            remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME)
            // 실제 앱처럼 환경 변수가 설정 파일 값보다 앞선다
            addLast(SystemEnvironmentPropertySource(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, env))
            addLast(MapPropertySource("application", properties))
        }
        ConfigurationPropertySources.attach(environment)
        return Binder.get(environment)
            .bind(SajuEngineMode.PREFIX, SajuEngineMode::class.java)
            .orElseGet { SajuEngineMode() }
    }
}
