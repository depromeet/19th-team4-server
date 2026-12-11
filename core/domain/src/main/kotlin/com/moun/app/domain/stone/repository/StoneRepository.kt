package com.moun.app.domain.stone.repository

import com.moun.app.domain.stone.entity.Stone
import com.moun.app.domain.stone.entity.StoneType
import org.springframework.data.jpa.repository.JpaRepository

interface StoneRepository : JpaRepository<Stone, Long> {
    fun findByWishIdAndMemberIdAndType(wishId: Long, memberId: Long, type: StoneType): Stone?
    fun findByDailyMissionIdAndMemberId(dailyMissionId: Long, memberId: Long): Stone?
}
