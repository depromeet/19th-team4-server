package com.moun.app.api.composition.onboarding

import com.moun.app.api.common.security.AuthMember
import com.moun.app.api.wish.service.WishService
import org.springframework.stereotype.Service

@Service
class OnboardingService(
    private val wishService: WishService,
) {
    fun read(member: AuthMember, hasSajuProfile: Boolean): OnboardingStatus =
        OnboardingStatus(hasSajuProfile, wishService.findActive(member.id) != null)
}

data class OnboardingStatus(
    val hasSajuProfile: Boolean,
    val hasActiveWish: Boolean,
)
