package com.moun.app.api.fortune.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("fortune")
class FortuneProperties(
    val generationTimeout: Duration = Duration.ofSeconds(15),
) {
    init {
        require(generationTimeout > Duration.ZERO) { "fortune.generation-timeout은 양수여야 합니다." }
    }
}
