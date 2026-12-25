package com.moun.app.api.mission.service

import com.moun.app.api.fortune.writer.WishLinkTextSource
import com.moun.app.api.mission.config.MissionProperties
import com.moun.app.domain.mission.repository.MissionRepository
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.LocalDateTime

@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = ["mission.pool-enabled"], havingValue = "true")
@EnableScheduling
class MissionPoolChangeWatcher(
    private val missions: MissionRepository,
    private val properties: MissionProperties,
    private val writer: ObjectProvider<WishLinkTextSource>,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private var previous: Pair<Long, LocalDateTime?>? = null

    @Scheduled(fixedDelayString = "\${mission.pool.watch-interval:1m}")
    fun checkPool() {
        try {
            val version = missions.poolVersion().let { it.size to it.lastUpdated }
            if (version == previous) return
            val days = properties.recentExcludeDays + 1L
            val minimum = days * (properties.redraw.maxPerDay + 1L)
            for (element in FiveElement.entries) {
                val active = missions.findByElementAndIsActiveTrueOrderByCode(element)
                val eligible = active.filter(MissionReasonTemplates::supports)
                if (active.size != eligible.size) log.warn("{} 미션에 사주 이유 틀이 없는 조합이 있습니다", element)
                if (eligible.size < minimum) log.warn("{} 미션 {}개, 권장 최소 {}개", element, eligible.size, minimum)
                for (tone in listOf("CALM", "ACTIVE")) {
                    val count = eligible.count { it.tone == tone || it.tone == "ANY" }
                    if (count < days) log.warn("{} {} 미션 {}개, 권장 최소 {}개", element, tone, count, days)
                }
            }
            writer.ifAvailable?.poolLoaded()
            previous = version
        } catch (failure: Exception) {
            log.warn("미션 풀 변경 확인 실패", failure)
        }
    }
}
