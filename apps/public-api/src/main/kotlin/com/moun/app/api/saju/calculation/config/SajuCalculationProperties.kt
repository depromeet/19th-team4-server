package com.moun.app.api.saju.calculation.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * @property timeout LLM 계산 하나(한 해의 흐름, 하루의 흐름)에 쓸 수 있는 시간. 다시 부르는 시간까지 포함한다
 */
@ConfigurationProperties("saju.calculation")
class SajuCalculationProperties(
    val timeout: Duration = Duration.ofSeconds(6),
)
