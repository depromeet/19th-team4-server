package com.moun.app.api.auth.service

import com.moun.app.client.sociallogin.SocialCredential
import com.moun.app.client.sociallogin.SocialLoginClients
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.error.InvalidSocialCredentialException
import com.moun.app.client.sociallogin.error.SocialAccountMismatchException
import com.moun.app.client.sociallogin.error.SocialProviderException
import com.moun.app.domain.auth.error.AuthErrorCode
import com.moun.app.domain.auth.repository.SocialAccountRepository
import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Component

@Component
class SocialAccountUnlinker(
    private val socialLoginClients: SocialLoginClients,
    private val socialAccountRepository: SocialAccountRepository,
) {
    fun unlink(memberId: Long, provider: SocialProvider, credential: SocialCredential) {
        val account = socialAccountRepository.findByMemberId(memberId)
            ?: throw DomainException(CommonErrorCode.INVALID_ACCESS_TOKEN, "이미 탈퇴한 회원")
        if (account.provider != provider.name) {
            throw DomainException(AuthErrorCode.AUTH_SOCIAL_ACCOUNT_MISMATCH, "가입한 벤더와 다른 벤더: $provider")
        }
        try {
            socialLoginClients.get(provider).unlink(credential, account.providerUserId)
        } catch (e: InvalidSocialCredentialException) {
            throw e.toDomainException(AuthErrorCode.AUTH_SOCIAL_CODE_REJECTED)
        } catch (e: SocialAccountMismatchException) {
            throw e.toDomainException(AuthErrorCode.AUTH_SOCIAL_ACCOUNT_MISMATCH)
        } catch (e: SocialProviderException) {
            throw e.toDomainException(AuthErrorCode.AUTH_SOCIAL_UNLINK_FAILED)
        }
    }

    private fun RuntimeException.toDomainException(errorCode: AuthErrorCode) =
        DomainException(errorCode, message ?: errorCode.message, this)
}
