package com.moun.app.api.member.withdrawal.service

import com.moun.app.api.auth.service.SocialAccountUnlinker
import com.moun.app.api.member.withdrawal.dto.WithdrawalRequest
import com.moun.app.client.sociallogin.SocialCredential
import com.moun.app.domain.auth.repository.RefreshTokenRepository
import com.moun.app.domain.auth.repository.SocialAccountRepository
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.LocalDateTime

@Service
class WithdrawalService(
    private val socialAccountUnlinker: SocialAccountUnlinker,
    private val memberRepository: MemberRepository,
    private val socialAccountRepository: SocialAccountRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val memberRecordEraser: MemberRecordEraser,
    private val clock: Clock,
    transactionManager: PlatformTransactionManager,
) {
    // 기본 격리 수준에서는 지우는 행의 옆 범위까지 잠겨 다른 회원의 저장이 탈퇴가 끝날 때까지 기다린다
    private val transaction = TransactionTemplate(transactionManager).apply {
        isolationLevel = TransactionDefinition.ISOLATION_READ_COMMITTED
    }

    fun withdraw(memberId: Long, request: WithdrawalRequest) {
        // 벤더 응답을 기다리는 동안 DB 커넥션과 회원 행 잠금을 잡지 않도록 트랜잭션 밖에서 부른다
        socialAccountUnlinker.unlink(
            memberId,
            request.provider,
            SocialCredential.AuthorizationCode(request.code, request.redirectUri, request.state),
        )
        transaction.executeWithoutResult {
            val member = memberRepository.findActiveByIdForUpdate(memberId)
                ?: throw DomainException(CommonErrorCode.INVALID_ACCESS_TOKEN, "이미 탈퇴한 회원")
            member.withdraw(LocalDateTime.now(clock))
            socialAccountRepository.deleteByMemberId(memberId)
            refreshTokenRepository.deleteByMemberId(memberId)
            memberRecordEraser.erase(memberId)
        }
    }
}
