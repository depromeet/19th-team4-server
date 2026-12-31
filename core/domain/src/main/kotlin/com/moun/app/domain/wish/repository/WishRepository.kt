package com.moun.app.domain.wish.repository

import com.moun.app.domain.wish.entity.Wish
import com.moun.app.domain.wish.entity.WishStatus
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface WishRepository : JpaRepository<Wish, Long> {
    fun findByActiveMemberId(memberId: Long): Wish?

    fun countByMemberIdAndStatus(memberId: Long, status: WishStatus): Long

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select wish from Wish wish where wish.id = :id")
    fun findByIdForUpdate(id: Long): Wish?

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Wish w WHERE w.memberId = :memberId")
    fun deleteByMemberId(memberId: Long): Int
}
