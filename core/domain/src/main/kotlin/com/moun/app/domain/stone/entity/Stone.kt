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
    /** 이미지 에셋 번호(1부터). 돌 이미지 목록([StoneAsset])의 번호이고 미션돌과 주춧돌은 번호가 따로다. 고를 이미지가 없으면 null이다 */
    val assetNo: Int?,
    val stoneDate: LocalDate,
    val grantedAt: LocalDateTime,
    val dailyMissionId: Long?,
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    val type: StoneType,
    status: StoneStatus,
    stackOrder: Int?,
    stackedAt: LocalDateTime?,
) : BaseTimeEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    var status: StoneStatus = status
        protected set

    var stackOrder: Int? = stackOrder
        protected set

    var stackedAt: LocalDateTime? = stackedAt
        protected set

    fun stack(order: Int, placedAt: LocalDateTime) {
        check(status == StoneStatus.RECEIVED)
        require(order > 0)
        status = StoneStatus.STACKED
        stackOrder = order
        stackedAt = placedAt
    }

    companion object {
        fun foundation(
            wishId: Long,
            memberId: Long,
            element: String,
            assetNo: Int?,
            date: LocalDate,
            placedAt: LocalDateTime,
        ): Stone {
            require(assetNo == null || assetNo >= 1)
            return Stone(
                wishId, memberId, element, assetNo, date, placedAt, null, StoneType.FOUNDATION, StoneStatus.STACKED, 0,
                placedAt,
            )
        }

        fun mission(
            dailyMissionId: Long,
            wishId: Long,
            memberId: Long,
            element: String,
            assetNo: Int?,
            date: LocalDate,
            grantedAt: LocalDateTime,
        ): Stone {
            require(assetNo == null || assetNo >= 1)
            return Stone(
                wishId, memberId, element, assetNo, date, grantedAt, dailyMissionId, StoneType.MISSION, StoneStatus.RECEIVED,
                null, null,
            )
        }
    }
}
