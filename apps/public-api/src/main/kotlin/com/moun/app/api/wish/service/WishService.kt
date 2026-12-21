package com.moun.app.api.wish.service

import com.moun.app.api.saju.profile.service.SajuProfileReader
import com.moun.app.api.wish.config.WishProperties
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.wish.entity.Wish
import com.moun.app.domain.wish.entity.WishStatus
import com.moun.app.domain.wish.error.WishErrorCode
import com.moun.app.domain.wish.event.WishStarted
import com.moun.app.domain.wish.repository.WishRepository
import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.DomainException
import org.springframework.context.ApplicationEventPublisher
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate

@Service
class WishService(
    private val repository: WishRepository,
    private val properties: WishProperties,
    private val businessDay: BusinessDay,
    private val events: ApplicationEventPublisher,
    private val profiles: SajuProfileReader,
    transactionManager: PlatformTransactionManager,
) {
    private val transaction = TransactionTemplate(transactionManager).apply {
        propagationBehavior = TransactionDefinition.PROPAGATION_REQUIRES_NEW
    }

    fun start(memberId: Long, content: String): WishView {
        val normalized = content.trim()
        if (normalized.codePointCount(0, normalized.length) !in 1..properties.contentMaxLength) {
            // 길이 제한 변경 전에 등록한 활성 소원도 같은 요청으로 재조회할 수 있다.
            return findActive(memberId)?.takeIf { it.content == normalized }
                ?: throw DomainException(CommonErrorCode.INVALID_INPUT)
        }

        return try {
            requireNotNull(transaction.execute {
                findActive(memberId)?.let { return@execute it.requireSameContent(normalized) }
                // 엔진이 주춧돌 기운을 보류하면 소원의 기운을 정할 수 없다
                val profile = profiles.requireByMemberId(memberId)
                val element = profile.foundationElement
                    ?: throw DomainException(CommonErrorCode.INVALID_INPUT, "주춧돌의 기운을 정하려면 출생 시각을 확인해 주세요.")
                val wish = insert(Wish(memberId, normalized, businessDay.today(), element)).toView()
                val dayStem = profile.calculation.pillars.day.stem.name
                events.publishEvent(WishStarted(wish.id, wish.memberId, wish.element, wish.startedOn, dayStem))
                wish
            })
        } catch (e: WishInsertFailed) {
            // 새 트랜잭션에서 먼저 커밋된 소원을 읽는다.
            val active = transaction.execute { findActive(memberId) } ?: throw e.failure
            active.requireSameContent(normalized)
        }
    }

    fun findActive(memberId: Long): WishView? = repository.findByActiveMemberId(memberId)?.toView()

    fun countFulfilled(memberId: Long): Long = repository.countByMemberIdAndStatus(memberId, WishStatus.FULFILLED)

    private fun insert(wish: Wish): Wish =
        try {
            repository.saveAndFlush(wish)
        } catch (e: DataIntegrityViolationException) {
            // 이벤트 리스너의 오류는 소원 INSERT 경합 복구 대상이 아니다.
            throw WishInsertFailed(e)
        }

    private fun WishView.requireSameContent(content: String): WishView {
        if (this.content != content) {
            throw DomainException(WishErrorCode.WISH_ALREADY_EXISTS)
        }
        return this
    }

    private fun Wish.toView(): WishView = WishView(id, memberId, content, startedOn, element.name)

    private class WishInsertFailed(val failure: DataIntegrityViolationException) : RuntimeException(failure)
}
