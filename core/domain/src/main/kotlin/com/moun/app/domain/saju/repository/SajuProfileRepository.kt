package com.moun.app.domain.saju.repository

import com.moun.app.domain.saju.entity.SajuProfile
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.LocalDateTime

interface SajuProfileRepository : JpaRepository<SajuProfile, Long> {
    @Modifying
    @Query(
        "UPDATE SajuProfile p SET p.latestEditId = :analysisId, p.updatedAt = :now WHERE p.memberId = :memberId",
    )
    fun selectEdit(memberId: Long, analysisId: Long, now: LocalDateTime): Int

    @Modifying
    @Query(
        "UPDATE SajuProfile p SET p.currentAnalysisId = :analysisId, p.updatedAt = :now " +
            "WHERE p.memberId = :memberId AND p.latestEditId = :analysisId",
    )
    fun publishEdit(memberId: Long, analysisId: Long, now: LocalDateTime): Int

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM SajuProfile p WHERE p.memberId = :memberId")
    fun deleteByMemberId(memberId: Long): Int
}
