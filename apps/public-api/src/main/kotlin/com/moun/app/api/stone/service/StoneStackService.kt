package com.moun.app.api.stone.service

import com.moun.app.api.stone.dto.StoneResponse
import com.moun.app.api.stone.dto.StoneStackResponse
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.stone.entity.StoneMilestone
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.error.StoneErrorCode
import com.moun.app.domain.stone.repository.StoneMilestoneRepository
import com.moun.app.domain.stone.repository.StoneRepository
import com.moun.app.domain.wish.repository.WishRepository
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime

@Service
class StoneStackService(
    private val stones: StoneRepository,
    private val milestones: StoneMilestoneRepository,
    private val wishes: WishRepository,
    private val assetUrls: StoneAssetUrls,
    private val clock: Clock,
) {
    @Transactional
    fun stack(id: Long, memberId: Long): StoneStackResponse {
        val stone = stones.findOwnedForUpdate(id, memberId)
            ?: throw DomainException(StoneErrorCode.STONE_NOT_FOUND)
        val wish = wishes.findByIdForUpdate(stone.wishId)
        if (wish?.memberId != memberId) {
            throw DomainException(StoneErrorCode.STONE_NOT_FOUND)
        }

        // MySQL의 일관 읽기는 소원 잠금 후 시작한다. 순서와 누적 높이는 같은 시점의 값이다.
        val tower = stones.findTowerSummary(stone.wishId)
        val beforeMm = checkNotNull(tower.heightMm) { "쌓인 돌의 높이 보정이 필요합니다" }
        if (stone.status == StoneStatus.STACKED) {
            return StoneStackResponse(StoneResponse.from(stone, assetUrls), beforeMm, null)
        }

        stone.stack((tower.lastOrder ?: 0) + 1, LocalDateTime.ofInstant(clock.instant(), BusinessDay.ZONE))
        val afterMm = beforeMm + checkNotNull(stone.heightMm)
        val milestone = StoneMilestone.achievedBy(stone, afterMm)
        if (milestone != null) milestones.save(milestone)
        return StoneStackResponse(StoneResponse.from(stone, assetUrls), afterMm, milestone?.thresholdMm)
    }
}
