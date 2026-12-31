package com.moun.app.domain.mission.repository

import com.moun.app.domain.mission.entity.MissionRecord
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface MissionRecordRepository : JpaRepository<MissionRecord, Long> {
    fun findByDailyMissionId(dailyMissionId: Long): MissionRecord?

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        """
        DELETE FROM MissionRecord r
        WHERE r.dailyMissionId IN (SELECT m.id FROM DailyMission m WHERE m.memberId = :memberId)
        """,
    )
    fun deleteByMemberId(memberId: Long): Int
}
