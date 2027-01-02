package com.moun.app.api.stone.service

import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.mission.event.DailyMissionCompleted
import com.moun.app.domain.stone.entity.Stone
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.entity.StoneType
import com.moun.app.domain.stone.repository.StoneRepository
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime

@Component
class DailyMissionCompletedListener(
    private val stoneRepository: StoneRepository,
    private val assetPicker: MissionAssetPicker,
    private val clock: Clock,
) {
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    fun onDailyMissionCompleted(event: DailyMissionCompleted) {
        if (stoneRepository.findByDailyMissionIdAndMemberId(event.dailyMissionId, event.memberId) != null) {
            return
        }

        val foundation = stoneRepository.findByWishIdAndMemberIdAndType(event.wishId, event.memberId, StoneType.FOUNDATION)
        // 최근 세 돌을 먼저 고른다. 번호가 없거나 같은 이미지가 여러 번 나와도 네 번째 돌은 제외하지 않는다.
        val recent = stoneRepository.findTop3ByWishIdAndStatusOrderByStackOrderDesc(event.wishId, StoneStatus.STACKED)
            .mapNotNull { it.image }.toSet()
        stoneRepository.save(
            Stone.mission(
                dailyMissionId = event.dailyMissionId,
                wishId = event.wishId,
                memberId = event.memberId,
                element = event.element,
                image = assetPicker.pick(foundation?.dayStem, recent),
                date = event.date,
                grantedAt = LocalDateTime.ofInstant(clock.instant(), BusinessDay.ZONE),
            ),
        )
    }
}
