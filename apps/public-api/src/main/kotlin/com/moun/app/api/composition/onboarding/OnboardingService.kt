package com.moun.app.api.composition.onboarding

import com.moun.app.api.saju.profile.service.SajuProfileReader
import com.moun.app.api.wish.service.WishService
import org.springframework.stereotype.Service

@Service
class OnboardingService(
    private val wishService: WishService,
    private val profiles: SajuProfileReader,
) {
    fun read(memberId: Long): OnboardingStatus = OnboardingStatus(
        hasSajuProfile = profiles.findByMemberId(memberId) != null,
        hasActiveWish = wishService.findActive(memberId) != null,
    )
}

data class OnboardingStatus(
    val hasSajuProfile: Boolean,
    val hasActiveWish: Boolean,
)
