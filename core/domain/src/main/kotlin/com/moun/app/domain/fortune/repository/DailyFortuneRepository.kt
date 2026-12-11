package com.moun.app.domain.fortune.repository

import com.moun.app.domain.fortune.entity.DailyFortune
import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDate

interface DailyFortuneRepository : JpaRepository<DailyFortune, Long> {
    fun findByMemberIdAndFortuneDate(memberId: Long, fortuneDate: LocalDate): DailyFortune?
}
