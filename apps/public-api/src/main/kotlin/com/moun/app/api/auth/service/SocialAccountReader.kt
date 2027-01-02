package com.moun.app.api.auth.service

import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.domain.auth.repository.SocialAccountRepository
import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Component

@Component
class SocialAccountReader(
    private val socialAccountRepository: SocialAccountRepository,
) {
    fun getProvider(memberId: Long): SocialProvider {
        val account = socialAccountRepository.findByMemberId(memberId)
            ?: throw DomainException(CommonErrorCode.INVALID_ACCESS_TOKEN, "이미 탈퇴한 회원")
        return SocialProvider.valueOf(account.provider)
    }
}
