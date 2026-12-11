package com.moun.app.api.auth.service

import com.moun.app.api.auth.dto.LoginRequest
import com.moun.app.api.auth.dto.LogoutRequest
import com.moun.app.api.auth.dto.RefreshRequest
import com.moun.app.api.auth.dto.TokenResponse
import com.moun.app.client.sociallogin.SocialCredential
import com.moun.app.client.sociallogin.SocialLoginClients
import com.moun.app.client.sociallogin.SocialUser
import com.moun.app.client.sociallogin.error.InvalidSocialCredentialException
import com.moun.app.domain.auth.entity.RefreshToken
import com.moun.app.domain.auth.entity.SocialAccount
import com.moun.app.domain.auth.error.AuthErrorCode
import com.moun.app.domain.auth.repository.RefreshTokenRepository
import com.moun.app.domain.auth.repository.SocialAccountRepository
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.support.error.DomainException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionOperations
import java.time.LocalDateTime

@Service
class AuthService(
    private val socialLoginClients: SocialLoginClients,
    private val memberRepository: MemberRepository,
    private val socialAccountRepository: SocialAccountRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val accessTokenIssuer: AccessTokenIssuer,
    private val refreshTokenIssuer: RefreshTokenIssuer,
    private val transaction: TransactionOperations,
) {
    fun login(request: LoginRequest): TokenResponse {
        val socialUser = authenticate(request)
        val refreshToken = refreshTokenIssuer.issue(LocalDateTime.now())
        val memberId = try {
            transaction.execute {
                (findMemberId(socialUser) ?: createMember(socialUser)).also { saveRefreshToken(it, refreshToken) }
            }
        } catch (e: DataIntegrityViolationException) {
            // 같은 계정의 첫 로그인이 동시에 와서 unique 제약에 막힌 쪽은 먼저 만들어진 회원으로 로그인한다
            transaction.execute { findMemberId(socialUser)?.also { saveRefreshToken(it, refreshToken) } } ?: throw e
        }
        return TokenResponse(accessTokenIssuer.issue(memberId), refreshToken.value)
    }

    fun refresh(request: RefreshRequest): TokenResponse {
        val now = LocalDateTime.now()
        val currentHash = refreshTokenIssuer.hash(request.refreshToken)
        val next = refreshTokenIssuer.issue(now)
        val memberId = transaction.execute {
            val current = refreshTokenRepository.findByTokenHash(currentHash)
            if (current == null || !current.expiresAt.isAfter(now)) {
                throw DomainException(AuthErrorCode.AUTH_REFRESH_TOKEN_INVALID, "없거나 만료된 Refresh Token")
            }
            // 같은 토큰으로 재발급이 동시에 오면 해시가 그대로인 쪽만 교체에 성공한다
            if (refreshTokenRepository.rotate(currentHash, next.hash, next.expiresAt, now) == 0) {
                throw DomainException(AuthErrorCode.AUTH_REFRESH_TOKEN_INVALID, "이미 교체된 Refresh Token")
            }
            current.memberId
        }
        return TokenResponse(accessTokenIssuer.issue(memberId), next.value)
    }

    fun logout(request: LogoutRequest) {
        refreshTokenRepository.deleteByTokenHash(refreshTokenIssuer.hash(request.refreshToken))
    }

    private fun authenticate(request: LoginRequest): SocialUser =
        try {
            socialLoginClients.get(request.provider).authenticate(
                SocialCredential.AuthorizationCode(request.code, request.redirectUri, request.state),
            )
        } catch (e: InvalidSocialCredentialException) {
            val errorCode = AuthErrorCode.AUTH_SOCIAL_LOGIN_FAILED
            throw DomainException(errorCode, e.message ?: errorCode.message, e)
        }

    private fun findMemberId(user: SocialUser): Long? =
        socialAccountRepository.findByProviderAndProviderUserId(user.provider.name, user.providerUserId)?.memberId

    private fun createMember(user: SocialUser): Long {
        val member = memberRepository.save(Member())
        socialAccountRepository.save(SocialAccount(member.id, user.provider.name, user.providerUserId))
        return member.id
    }

    private fun saveRefreshToken(memberId: Long, refreshToken: IssuedRefreshToken) {
        refreshTokenRepository.save(RefreshToken(memberId, refreshToken.hash, refreshToken.expiresAt))
    }
}
