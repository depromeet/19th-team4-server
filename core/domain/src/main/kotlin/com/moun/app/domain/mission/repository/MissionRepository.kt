package com.moun.app.domain.mission.repository

import com.moun.app.domain.mission.entity.Mission
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.time.LocalDateTime

interface MissionRepository : JpaRepository<Mission, Long> {
    @Query("select m from Mission m where m.element = :element and m.isActive = true and m.code is not null order by m.code")
    fun findByElementAndIsActiveTrueOrderByCode(element: FiveElement): List<Mission>

    @Query("select count(m) as size, max(m.updatedAt) as lastUpdated from Mission m where m.code is not null")
    fun poolVersion(): PoolVersion

    interface PoolVersion {
        val size: Long
        val lastUpdated: LocalDateTime?
    }
}
