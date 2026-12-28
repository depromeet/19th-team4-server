package com.moun.app.domain.stone.entity

import com.moun.app.domain.common.entity.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

@Entity
class Stone private constructor(
    val wishId: Long,
    val memberId: Long,
    @Column(length = 20)
    val element: String,
    @Embedded
    val image: StoneImage?,
    /** 소원 시작 당시의 일간. 주춧돌에만 보관한다. */
    @Column(length = 20)
    val dayStem: String?,
    val stoneDate: LocalDate,
    val grantedAt: LocalDateTime,
    val dailyMissionId: Long?,
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    val type: StoneType,
    status: StoneStatus,
    stackOrder: Int?,
    stackedAt: LocalDateTime?,
    heightMm: Int?,
    horizontalOffsetPercent: Int?,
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

    var heightMm: Int? = heightMm
        protected set

    var horizontalOffsetPercent: Int? = horizontalOffsetPercent
        protected set

    fun stack(order: Int, placedAt: LocalDateTime, random: Random = Random.Default) {
        check(status == StoneStatus.RECEIVED)
        require(order > 0)
        heightMm = HEIGHT_MM.random(random)
        val offset = OFFSET_PERCENT.random(random)
        horizontalOffsetPercent = if (random.nextBoolean()) offset else -offset
        status = StoneStatus.STACKED
        stackOrder = order
        stackedAt = placedAt
    }

    companion object {
        private val HEIGHT_MM = 25..30
        private val OFFSET_PERCENT = 1..8

        fun foundation(
            wishId: Long,
            memberId: Long,
            element: String,
            assetNo: Int?,
            date: LocalDate,
            placedAt: LocalDateTime,
            dayStem: String? = null,
            random: Random = Random.Default,
        ): Stone {
            return Stone(
                wishId, memberId, element, assetNo?.let { StoneImage(StoneType.FOUNDATION, it) }, dayStem,
                date, placedAt, null, StoneType.FOUNDATION, StoneStatus.STACKED,
                stackOrder = 0, stackedAt = placedAt, heightMm = HEIGHT_MM.random(random), horizontalOffsetPercent = 0,
            )
        }

        fun mission(
            dailyMissionId: Long,
            wishId: Long,
            memberId: Long,
            element: String,
            image: StoneImage?,
            date: LocalDate,
            grantedAt: LocalDateTime,
        ): Stone = Stone(
            wishId, memberId, element, image, null, date, grantedAt, dailyMissionId,
            StoneType.MISSION, StoneStatus.RECEIVED,
            stackOrder = null, stackedAt = null, heightMm = null, horizontalOffsetPercent = null,
        )
    }
}
