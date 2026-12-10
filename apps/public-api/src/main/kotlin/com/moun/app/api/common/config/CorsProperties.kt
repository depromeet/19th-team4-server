package com.moun.app.api.common.config

import jakarta.validation.constraints.NotEmpty
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated

@ConfigurationProperties("cors")
@Validated
class CorsProperties(
    @field:NotEmpty
    val allowedOrigins: List<String>,
)
