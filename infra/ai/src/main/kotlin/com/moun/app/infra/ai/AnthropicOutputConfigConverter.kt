package com.moun.app.infra.ai

import com.anthropic.models.messages.OutputConfig
import org.springframework.boot.context.properties.ConfigurationPropertiesBinding
import org.springframework.core.convert.converter.Converter
import org.springframework.stereotype.Component

/** Anthropic SDK의 불변 출력 옵션을 설정 파일의 effort 값으로 만든다. */
@Component
@ConfigurationPropertiesBinding
class AnthropicOutputConfigConverter : Converter<String, OutputConfig> {
    override fun convert(source: String): OutputConfig =
        OutputConfig.builder().effort(OutputConfig.Effort.of(source)).build()
}
