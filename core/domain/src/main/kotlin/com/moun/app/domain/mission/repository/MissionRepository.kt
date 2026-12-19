package com.moun.app.domain.mission.repository

import com.moun.app.domain.mission.entity.Mission
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.time.LocalDateTime

interface MissionRepository : JpaRepository<Mission, Long> {
    fun findByElementAndIsActiveTrueOrderByCode(element: FiveElement): List<Mission>

    @Query("select count(m) as size, max(m.updatedAt) as lastUpdated from Mission m")
    fun poolVersion(): PoolVersion

    interface PoolVersion {
        val size: Long
        val lastUpdated: LocalDateTime?
    }
}
