package com.moun.app.domain.stone.entity

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import java.time.LocalDateTime

/** 같은 소원에서 이 높이를 처음 통과한 돌과 배치 시각. */
@Entity
class StoneMilestone private constructor(
    val wishId: Long,
    val thresholdMm: Int,
    val stoneId: Long,
    val achievedAt: LocalDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    companion object {
        // stone_milestone의 CHECK(chk_stone_milestone_threshold)가 받는 값과 같아야 한다
        internal val THRESHOLDS_MM = listOf(200, 500, 1000, 1800, 3000, 5000)

        fun achievedBy(stone: Stone, towerHeightMm: Long): StoneMilestone? {
            check(stone.status == StoneStatus.STACKED)
            val beforeMm = towerHeightMm - checkNotNull(stone.heightMm)
            val threshold = crossedThreshold(beforeMm, towerHeightMm) ?: return null
            return StoneMilestone(stone.wishId, threshold, stone.id, checkNotNull(stone.stackedAt))
        }

        // 한 돌은 최대 30mm여서 한 번에 두 단계를 넘지 않는다.
        internal fun crossedThreshold(beforeMm: Long, afterMm: Long): Int? =
            THRESHOLDS_MM.firstOrNull { beforeMm < it && it <= afterMm }
    }
}
