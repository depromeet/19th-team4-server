package com.moun.app.api.stone.service

import com.moun.app.api.mission.service.DailyMissionQueryService
import com.moun.app.api.stone.dto.StoneDetailResponse
import com.moun.app.api.stone.dto.StoneResponse
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.entity.StoneType
import com.moun.app.domain.stone.error.StoneErrorCode
import com.moun.app.domain.stone.repository.StoneRepository
import com.moun.app.domain.wish.repository.WishRepository
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

@Service
@Transactional(readOnly = true)
class StoneQueryService(
    private val stones: StoneRepository,
    private val wishes: WishRepository,
    private val dailyMissions: DailyMissionQueryService,
    private val assetUrls: StoneAssetUrls,
) {
    fun getDetail(id: Long, memberId: Long): StoneDetailResponse {
        val stone = stones.findByIdAndMemberId(id, memberId)
            ?: throw DomainException(StoneErrorCode.STONE_NOT_FOUND)

        return when (stone.type) {
            StoneType.FOUNDATION -> {
                val wish = wishes.findById(stone.wishId).orElse(null)
                if (wish?.memberId != memberId) {
                    throw DomainException(StoneErrorCode.STONE_NOT_FOUND)
                }
                StoneDetailResponse.Foundation(
                    date = stone.stoneDate,
                    content = wish.content,
                    heightMm = stone.heightMm,
                    horizontalOffsetPercent = stone.horizontalOffsetPercent,
                    assetType = stone.image?.type,
                    assetNo = stone.image?.number,
                    assetUrl = assetUrls.of(stone),
                )
            }
            StoneType.MISSION -> {
                val mission = dailyMissions.getRecord(checkNotNull(stone.dailyMissionId), memberId)
                StoneDetailResponse.Mission(
                    date = stone.stoneDate,
                    name = mission.name,
                    record = mission.record,
                    heightMm = stone.heightMm,
                    horizontalOffsetPercent = stone.horizontalOffsetPercent,
                    assetType = stone.image?.type,
                    assetNo = stone.image?.number,
                    assetUrl = assetUrls.of(stone),
                )
            }
        }
    }

    fun listForWish(wishId: Long, memberId: Long): List<StoneResponse> =
        stones.findForWishInStackOrder(wishId, memberId).map { StoneResponse.from(it, assetUrls) }

    fun countStacked(memberId: Long): Long = stones.countByMemberIdAndStatus(memberId, StoneStatus.STACKED)

    fun listMissionDates(memberId: Long): List<LocalDate> = stones.findDatesByMemberIdAndType(memberId, StoneType.MISSION)
}
