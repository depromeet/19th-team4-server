package com.moun.app.infra.ai

import org.junit.jupiter.api.Test
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicChatProperties
import org.springframework.boot.context.properties.bind.Binder
import org.springframework.boot.context.properties.source.ConfigurationPropertySources
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver
import org.springframework.boot.convert.ApplicationConversionService
import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.core.env.StandardEnvironment
import org.springframework.core.io.ClassPathResource
import kotlin.test.assertEquals

/**
 * ai.yml의 속성 이름이 Spring AI가 실제로 읽는 이름인지 확인한다.
 * 이름을 잘못 써도 앱은 뜨고 기본값으로 호출하므로, 설정 클래스에 묶어 값을 본다.
 */
class AiConfigTest {

    @Test
    fun `ai yml의 모델과 최대 출력 토큰과 effort가 Anthropic 설정에 들어간다`() {
        val environment = StandardEnvironment()
        // 개발자 PC의 LLM_MODEL 같은 환경변수에 결과가 흔들리지 않게 뺀다
        environment.propertySources.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME)
        YamlPropertySourceLoader().load("ai.yml", ClassPathResource("ai.yml"))
            .forEach { environment.propertySources.addFirst(it) }

        val conversion = ApplicationConversionService()
        conversion.addConverter(AnthropicOutputConfigConverter())
        val properties = Binder(
            ConfigurationPropertySources.get(environment), PropertySourcesPlaceholdersResolver(environment), conversion,
        )
            .bind(AnthropicChatProperties.CONFIG_PREFIX, AnthropicChatProperties::class.java)
            .get()

        assertEquals("claude-sonnet-5-6", properties.model)
        assertEquals(8000, properties.maxTokens)
        assertEquals("low", properties.toOptions().outputConfig!!.effort().orElseThrow().asString())
    }
}
