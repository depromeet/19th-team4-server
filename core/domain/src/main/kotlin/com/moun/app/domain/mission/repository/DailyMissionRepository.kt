package com.moun.app.domain.mission.repository

import com.moun.app.domain.mission.entity.DailyMission
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.Instant
import java.time.LocalDate

interface DailyMissionRepository : JpaRepository<DailyMission, Long> {
    fun findFirstByMemberIdAndMissionDateOrderByDrawNoDesc(memberId: Long, missionDate: LocalDate): DailyMission?

    fun findByMemberIdAndMissionDateBetween(memberId: Long, from: LocalDate, through: LocalDate): List<DailyMission>

    fun findByIdAndMemberId(id: Long, memberId: Long): DailyMission?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from DailyMission m where m.id = :id and m.memberId = :memberId")
    fun findOwnedForUpdate(id: Long, memberId: Long): DailyMission?

    @Query(
        """
        select coalesce(m.snapshot.title, mission.title) from DailyMission m
        left join Mission mission on mission.id = m.missionId
        where m.memberId = :memberId and m.missionDate >= :from and m.missionDate <= :through
        """,
    )
    fun findRecentMissionTitles(memberId: Long, from: LocalDate, through: LocalDate): List<String>

    @Modifying
    @Query(
        """
        update DailyMission m
        set m.status = com.moun.app.domain.mission.entity.DailyMissionStatus.COMPLETED, m.completedAt = :completedAt
        where m.id = :id and m.memberId = :memberId and m.missionDate = :missionDate
            and m.status = com.moun.app.domain.mission.entity.DailyMissionStatus.ASSIGNED
        """,
    )
    fun completeAssigned(id: Long, memberId: Long, missionDate: LocalDate, completedAt: Instant): Int

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM DailyMission m WHERE m.memberId = :memberId")
    fun deleteByMemberId(memberId: Long): Int
}
