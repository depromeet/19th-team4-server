package com.moun.app.api.stone.service

import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.stone.entity.Stone
import com.moun.app.domain.stone.entity.StoneType
import com.moun.app.domain.stone.repository.StoneRepository
import com.moun.app.domain.wish.event.WishStarted
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime

@Component
class WishStartedListener(
    private val stoneRepository: StoneRepository,
    private val assetPicker: FoundationAssetPicker,
    private val clock: Clock,
) {
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    fun onWishStarted(event: WishStarted) {
        if (stoneRepository.findByWishIdAndMemberIdAndType(event.wishId, event.memberId, StoneType.FOUNDATION) != null) {
            return
        }

        val placedAt = LocalDateTime.ofInstant(clock.instant(), BusinessDay.ZONE)
        stoneRepository.save(
            Stone.foundation(
                wishId = event.wishId,
                memberId = event.memberId,
                element = event.element,
                assetNo = assetPicker.pick(event.dayStem),
                date = event.date,
                placedAt = placedAt,
                dayStem = event.dayStem,
            ),
        )
    }
}
