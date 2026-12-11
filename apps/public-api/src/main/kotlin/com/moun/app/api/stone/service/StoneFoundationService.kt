package com.moun.app.api.stone.service

import com.moun.app.api.stone.dto.StoneResponse
import com.moun.app.domain.stone.entity.StoneType
import com.moun.app.domain.stone.error.StoneErrorCode
import com.moun.app.domain.stone.repository.StoneRepository
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class StoneFoundationService(private val stoneRepository: StoneRepository) {
    @Transactional(readOnly = true)
    fun getFoundation(wishId: Long, memberId: Long): StoneResponse {
        val stone = stoneRepository.findByWishIdAndMemberIdAndType(wishId, memberId, StoneType.FOUNDATION)
            ?: throw DomainException(StoneErrorCode.STONE_NOT_FOUND)

        return StoneResponse(
            id = stone.id,
            wishId = stone.wishId,
            type = stone.type,
            status = stone.status,
            stackOrder = stone.stackOrder,
            element = stone.element,
            stoneDate = stone.stoneDate,
            dailyMissionId = stone.dailyMissionId,
        )
    }
}
