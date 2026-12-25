package com.moun.app.api.mission.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("mission")
data class MissionProperties(
    val poolEnabled: Boolean = false,
    val recentExcludeDays: Int = if (poolEnabled) 14 else 7,
    val keySource: String = "stub",
    val keyTimeout: java.time.Duration = java.time.Duration.ofSeconds(3),
    val redraw: Redraw = Redraw(),
) {
    data class Redraw(val maxPerDay: Int = 1)

    init {
        require(keySource in setOf("stub", "engine"))
        require(keyTimeout.isPositive)
        require(redraw.maxPerDay >= 0)
        require(recentExcludeDays >= 0)
    }
}
