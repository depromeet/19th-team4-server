package com.moun.app.api.composition.service

import com.moun.app.client.sociallogin.SocialLoginClients
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.domain.auth.repository.SocialAccountRepository
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class WithdrawalService(
    private val members: MemberRepository,
    private val accounts: SocialAccountRepository,
    private val clients: SocialLoginClients,
) {
    @Transactional
    fun withdraw(memberId: Long) {
        val member = members.findByIdForUpdate(memberId)
            ?: throw DomainException(CommonErrorCode.INVALID_ACCESS_TOKEN)

        for (account in accounts.findAllByMemberId(memberId)) {
            clients.get(SocialProvider.valueOf(account.provider)).unlink(account.providerUserId)
        }
        members.delete(member)
    }
}
