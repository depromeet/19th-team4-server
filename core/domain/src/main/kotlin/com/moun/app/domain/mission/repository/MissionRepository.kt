package com.moun.app.domain.mission.repository

import com.moun.app.domain.mission.entity.Mission
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import org.springframework.data.jpa.repository.JpaRepository

interface MissionRepository : JpaRepository<Mission, Long> {
    fun findAllByElementAndIsActiveTrue(element: FiveElement): List<Mission>
}
