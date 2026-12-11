package com.moun.app.api.stone.service

import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.mission.event.DailyMissionCompleted
import com.moun.app.domain.stone.entity.Stone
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
    private val clock: Clock,
) {
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    fun onDailyMissionCompleted(event: DailyMissionCompleted) {
        if (stoneRepository.findByDailyMissionIdAndMemberId(event.dailyMissionId, event.memberId) != null) {
            return
        }

        stoneRepository.save(
            Stone.mission(
                dailyMissionId = event.dailyMissionId,
                wishId = event.wishId,
                memberId = event.memberId,
                element = event.element,
                date = event.date,
                grantedAt = LocalDateTime.ofInstant(clock.instant(), BusinessDay.ZONE),
            ),
        )
    }
}
