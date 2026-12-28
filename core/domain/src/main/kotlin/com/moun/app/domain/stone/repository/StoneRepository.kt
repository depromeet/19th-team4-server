package com.moun.app.domain.stone.repository

import com.moun.app.domain.stone.entity.Stone
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.entity.StoneType
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Limit
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.LocalDate

interface StoneRepository : JpaRepository<Stone, Long> {
    fun findByWishIdAndMemberIdAndType(wishId: Long, memberId: Long, type: StoneType): Stone?
    fun findByDailyMissionIdAndMemberId(dailyMissionId: Long, memberId: Long): Stone?

    fun findByIdAndMemberId(id: Long, memberId: Long): Stone?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select stone from Stone stone where stone.id = :id and stone.memberId = :memberId")
    fun findOwnedForUpdate(id: Long, memberId: Long): Stone?

    @Query("select max(stone.stackOrder) from Stone stone where stone.wishId = :wishId")
    fun findMaxStackOrder(wishId: Long): Int?

    @Query(
        """
        select stone from Stone stone
        where stone.wishId = :wishId and stone.memberId = :memberId
        order by case when stone.stackOrder is null then 1 else 0 end, stone.stackOrder, stone.id
        """,
    )
    fun findForWishInStackOrder(wishId: Long, memberId: Long): List<Stone>

    @Query(
        """
        select stone.assetNo from Stone stone
        where stone.wishId = :wishId
          and stone.type = com.moun.app.domain.stone.entity.StoneType.MISSION
          and stone.assetNo is not null
        order by stone.id desc
        """,
    )
    fun findRecentAssetNosByWishId(wishId: Long, limit: Limit): List<Int>

    fun countByMemberIdAndStatus(memberId: Long, status: StoneStatus): Long

    @Query(
        """
        select stone.stoneDate from Stone stone
        where stone.memberId = :memberId and stone.type = :type
        order by stone.stoneDate
        """,
    )
    fun findDatesByMemberIdAndType(memberId: Long, type: StoneType): List<LocalDate>

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Stone s WHERE s.memberId = :memberId")
    fun deleteByMemberId(memberId: Long): Int
}
