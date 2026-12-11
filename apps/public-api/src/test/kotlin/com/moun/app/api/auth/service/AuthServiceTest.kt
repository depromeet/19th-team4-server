package com.moun.app.api.auth.service

import com.moun.app.api.auth.FakeSocialLoginClient
import com.moun.app.api.auth.dto.LoginRequest
import com.moun.app.client.sociallogin.SocialLoginClients
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.domain.auth.entity.RefreshToken
import com.moun.app.domain.auth.entity.SocialAccount
import com.moun.app.domain.auth.repository.RefreshTokenRepository
import com.moun.app.domain.auth.repository.SocialAccountRepository
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.junit.jupiter.api.Test
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.support.TransactionOperations
import java.time.Duration
import kotlin.test.assertEquals

class AuthServiceTest {
    private val memberRepository = mockk<MemberRepository>()
    private val socialAccountRepository = mockk<SocialAccountRepository>()
    private val refreshTokenRepository = mockk<RefreshTokenRepository>()
    private val accessTokenIssuer = mockk<AccessTokenIssuer>()
    private val refreshTokenIssuer = RefreshTokenIssuer(RefreshTokenProperties(Duration.ofDays(14)))
    private val service = AuthService(
        SocialLoginClients(SocialProvider.entries.map(::FakeSocialLoginClient)),
        memberRepository,
        socialAccountRepository,
        refreshTokenRepository,
        accessTokenIssuer,
        refreshTokenIssuer,
        TransactionOperations.withoutTransaction(),
    )

    @Test
    fun `첫 로그인이 동시에 와서 unique 제약에 막히면 먼저 만들어진 회원으로 로그인한다`() {
        every { socialAccountRepository.findByProviderAndProviderUserId("KAKAO", "user-1") } returnsMany
            listOf(null, SocialAccount(memberId = 7, provider = "KAKAO", providerUserId = "user-1"))
        every { memberRepository.save(any<Member>()) } returns Member(id = 8)
        every { socialAccountRepository.save(any<SocialAccount>()) } throws DataIntegrityViolationException("duplicate")
        val savedRefreshToken = slot<RefreshToken>()
        every { refreshTokenRepository.save(capture(savedRefreshToken)) } answers { savedRefreshToken.captured }
        every { accessTokenIssuer.issue(7) } returns "access-token-of-7"

        val response = service.login(LoginRequest(SocialProvider.KAKAO, "code", "redirect-uri", "state"))

        assertEquals("access-token-of-7", response.accessToken)
        assertEquals(7, savedRefreshToken.captured.memberId)
        assertEquals(refreshTokenIssuer.hash(response.refreshToken), savedRefreshToken.captured.tokenHash)
    }
}
