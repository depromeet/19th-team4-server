package com.moun.app.domain.stone.entity

import com.moun.app.domain.common.entity.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import java.time.LocalDate
import java.time.LocalDateTime

@Entity
class Stone private constructor(
    val wishId: Long,
    val memberId: Long,
    @Column(length = 20)
    val element: String,
    val stoneDate: LocalDate,
    val grantedAt: LocalDateTime,
) : BaseTimeEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    val dailyMissionId: Long? = null

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    val type: StoneType = StoneType.FOUNDATION

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    val status: StoneStatus = StoneStatus.STACKED

    val stackOrder: Int = 0
    val stackedAt: LocalDateTime = grantedAt

    companion object {
        fun foundation(wishId: Long, memberId: Long, element: String, date: LocalDate, placedAt: LocalDateTime): Stone =
            Stone(wishId, memberId, element, date, placedAt)
    }
}
