package com.moun.app.domain.mission.repository

import com.moun.app.domain.mission.entity.MissionRecord
import org.springframework.data.jpa.repository.JpaRepository

interface MissionRecordRepository : JpaRepository<MissionRecord, Long> {
    fun findByDailyMissionId(dailyMissionId: Long): MissionRecord?
}
