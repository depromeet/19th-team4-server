package com.moun.app.api.stone.service

import com.moun.app.api.stone.dto.StoneResponse
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.error.StoneErrorCode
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
    private val wishes: WishRepository,
    private val assetUrls: StoneAssetUrls,
    private val clock: Clock,
) {
    @Transactional
    fun stack(id: Long, memberId: Long): StoneResponse {
        val stone = stones.findOwnedForUpdate(id, memberId)
            ?: throw DomainException(StoneErrorCode.STONE_NOT_FOUND)
        if (stone.status == StoneStatus.STACKED) {
            return StoneResponse.from(stone, assetUrls)
        }

        val wish = wishes.findByIdForUpdate(stone.wishId)
        if (wish?.memberId != memberId) {
            throw DomainException(StoneErrorCode.STONE_NOT_FOUND)
        }

        // MySQL의 일관 읽기 스냅샷은 소원 행을 잠근 뒤 순서를 조회할 때 시작한다.
        val nextOrder = (stones.findMaxStackOrder(stone.wishId) ?: 0) + 1
        stone.stack(nextOrder, LocalDateTime.ofInstant(clock.instant(), BusinessDay.ZONE))
        return StoneResponse.from(stone, assetUrls)
    }
}
