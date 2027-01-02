package com.moun.app.domain.fortune.repository

import com.moun.app.domain.fortune.entity.DailyFortune
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.LocalDate

interface DailyFortuneRepository : JpaRepository<DailyFortune, Long> {
    fun findByMemberIdAndFortuneDate(memberId: Long, fortuneDate: LocalDate): DailyFortune?

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM DailyFortune f WHERE f.memberId = :memberId")
    fun deleteByMemberId(memberId: Long): Int
}
