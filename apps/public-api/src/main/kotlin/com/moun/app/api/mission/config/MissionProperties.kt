package com.moun.app.api.mission.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("mission")
data class MissionProperties(
    val recentExcludeDays: Int = 7,
) {
    init {
        require(recentExcludeDays >= 0)
    }
}
