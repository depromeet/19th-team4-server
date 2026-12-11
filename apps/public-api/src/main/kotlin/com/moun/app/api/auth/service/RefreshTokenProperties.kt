package com.moun.app.api.auth.service

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("auth.refresh-token")
class RefreshTokenProperties(
    val ttl: Duration,
)
