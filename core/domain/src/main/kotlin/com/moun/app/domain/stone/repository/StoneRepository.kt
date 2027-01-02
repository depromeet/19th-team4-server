package com.moun.app.domain.stone.repository

import com.moun.app.domain.stone.entity.Stone
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.entity.StoneType
import jakarta.persistence.LockModeType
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

    // SUM은 NULL을 무시하므로 미보정 돌이 있는 탑은 높이를 반환하지 않는다.
    @Query(
        """
        select max(s.stackOrder) as lastOrder,
               case when count(s) = count(s.heightMm) then coalesce(sum(s.heightMm), 0L) else null end as heightMm
        from Stone s
        where s.wishId = :wishId and s.status = com.moun.app.domain.stone.entity.StoneStatus.STACKED
        """,
    )
    fun findTowerSummary(wishId: Long): TowerSummary

    interface TowerSummary {
        val lastOrder: Int?
        val heightMm: Long?
    }

    @Query(
        """
        select stone from Stone stone
        where stone.wishId = :wishId and stone.memberId = :memberId
        order by case when stone.stackOrder is null then 1 else 0 end, stone.stackOrder, stone.id
        """,
    )
    fun findForWishInStackOrder(wishId: Long, memberId: Long): List<Stone>

    fun findTop3ByWishIdAndStatusOrderByStackOrderDesc(wishId: Long, status: StoneStatus): List<Stone>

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
