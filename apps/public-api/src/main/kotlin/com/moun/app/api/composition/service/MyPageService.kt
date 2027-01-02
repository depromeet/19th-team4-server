package com.moun.app.api.composition.service

import com.moun.app.api.auth.service.SocialAccountReader
import com.moun.app.api.composition.dto.MyPageResponse
import com.moun.app.api.composition.dto.MyPageSajuResponse
import com.moun.app.api.saju.profile.service.SajuProfileReader
import com.moun.app.api.stone.service.StoneQueryService
import com.moun.app.api.wish.service.WishService
import org.springframework.stereotype.Service

@Service
class MyPageService(
    private val socialAccountReader: SocialAccountReader,
    private val sajuProfileReader: SajuProfileReader,
    private val stoneQueryService: StoneQueryService,
    private val wishService: WishService,
) {
    fun get(memberId: Long): MyPageResponse = MyPageResponse(
        provider = socialAccountReader.getProvider(memberId),
        saju = sajuProfileReader.findByMemberId(memberId)?.let(MyPageSajuResponse::of),
        stackedStoneCount = stoneQueryService.countStacked(memberId),
        fulfilledWishCount = wishService.countFulfilled(memberId),
        longestStreakDays = longestMissionStoneStreak(stoneQueryService.listMissionDates(memberId)),
    )
}
