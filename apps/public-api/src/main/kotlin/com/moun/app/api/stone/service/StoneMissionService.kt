package com.moun.app.api.stone.service

import com.moun.app.api.stone.dto.StoneResponse
import com.moun.app.domain.stone.error.StoneErrorCode
import com.moun.app.domain.stone.repository.StoneRepository
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class StoneMissionService(
    private val stoneRepository: StoneRepository,
    private val assetUrls: StoneAssetUrls,
) {
    @Transactional(readOnly = true)
    fun getByDailyMissionId(dailyMissionId: Long, memberId: Long): StoneResponse {
        val stone = stoneRepository.findByDailyMissionIdAndMemberId(dailyMissionId, memberId)
            ?: throw DomainException(StoneErrorCode.STONE_NOT_FOUND)
        return StoneResponse.from(stone, assetUrls)
    }
}
