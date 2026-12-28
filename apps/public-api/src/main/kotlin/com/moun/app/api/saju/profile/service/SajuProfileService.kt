package com.moun.app.api.saju.profile.service

import com.moun.app.api.saju.analysis.config.SajuAnalysisProperties
import com.moun.app.api.saju.analysis.dto.SajuAnalysisView
import com.moun.app.api.saju.analysis.service.SajuAnalysisService
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.domain.saju.entity.SajuAnalysis
import com.moun.app.domain.saju.entity.SajuProfile
import com.moun.app.domain.saju.error.SajuErrorCode
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.SajuInput
import com.moun.app.domain.saju.repository.SajuAnalysisRepository
import com.moun.app.domain.saju.repository.SajuProfileRepository
import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.DomainException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionOperations
import java.time.Clock
import java.time.LocalDateTime

@Service
class SajuProfileService(
    private val members: MemberRepository,
    private val analyses: SajuAnalysisRepository,
    private val profiles: SajuProfileRepository,
    private val analysisService: SajuAnalysisService,
    private val reader: SajuProfileReader,
    private val properties: SajuAnalysisProperties,
    private val transaction: TransactionOperations,
    private val clock: Clock,
) {
    fun claim(memberId: Long, requestKey: String): SajuProfileView = checkNotNull(transaction.execute {
        lockMember(memberId)
        val analysis = analyses.findByRequestKeyForUpdate(requestKey)
            ?: throw DomainException(SajuErrorCode.SAJU_ANALYSIS_NOT_FOUND)
        if (analysis.memberId != null && analysis.memberId != memberId) {
            throw DomainException(SajuErrorCode.SAJU_ANALYSIS_ALREADY_CLAIMED)
        }

        val profile = profiles.findById(memberId).orElse(null)
        if (profile?.claimedAnalysisId == analysis.id) return@execute reader.requireByMemberId(memberId)
        if (profile != null) throw DomainException(SajuErrorCode.SAJU_PROFILE_ALREADY_EXISTS)
        if (analysis.status != AnalysisStatus.COMPLETED) {
            throw DomainException(SajuErrorCode.SAJU_ANALYSIS_NOT_COMPLETED)
        }
        if (analyses.claim(analysis.id, memberId, LocalDateTime.now(clock)) != 1) {
            throw DomainException(SajuErrorCode.SAJU_ANALYSIS_ALREADY_CLAIMED)
        }

        profiles.saveAndFlush(SajuProfile(memberId, analysis.id, analysis.id))
        reader.requireByMemberId(memberId)
    })

    fun edit(memberId: Long, requestKey: String, input: SajuInput, concernCategory: ConcernCategory?): SajuAnalysisView {
        analysisService.validate(input)
        val edit = try {
            checkNotNull(transaction.execute { prepareEdit(memberId, requestKey, input, concernCategory) })
        } catch (e: DataIntegrityViolationException) {
            // 동시에 다른 회원 또는 공개 요청이 같은 새 키를 저장했으면 소유권을 노출하지 않는다.
            val existing = analyses.findByRequestKey(requestKey) ?: throw e
            if (existing.memberId != memberId) throw DomainException(SajuErrorCode.SAJU_ANALYSIS_NOT_FOUND)
            throw e
        }
        // 트랜잭션이 커밋된 이후에만 별도 스레드에서 행을 읽는다.
        return if (edit.start) analysisService.start(edit.analysis) else analysisService.view(edit.analysis)
    }

    private fun prepareEdit(memberId: Long, requestKey: String, input: SajuInput, concernCategory: ConcernCategory?): Edit {
        lockMember(memberId)
        val profile = profiles.findById(memberId).orElse(null)
            ?: throw DomainException(SajuErrorCode.SAJU_PROFILE_NOT_FOUND)
        val existing = analyses.findByRequestKey(requestKey)
        val now = LocalDateTime.now(clock)
        if (existing != null) {
            if (existing.memberId != memberId || existing.id == profile.claimedAnalysisId) {
                throw DomainException(SajuErrorCode.SAJU_ANALYSIS_NOT_FOUND)
            }
            if (existing.id == profile.latestEditId &&
                analyses.restartOwned(existing.id, memberId, now, now.minus(properties.staleAfter)) == 1
            ) {
                return Edit(analyses.findById(existing.id).orElseThrow(), start = true)
            }
            return Edit(existing, start = false)
        }

        val analysis = analyses.saveAndFlush(analysisService.newAnalysis(requestKey, input, concernCategory, memberId))
        check(profiles.selectEdit(memberId, analysis.id, now) == 1)
        return Edit(analysis, start = true)
    }

    private fun lockMember(memberId: Long) {
        if (members.findActiveByIdForUpdate(memberId) == null) throw DomainException(CommonErrorCode.INVALID_ACCESS_TOKEN)
    }

    private data class Edit(val analysis: SajuAnalysis, val start: Boolean)
}
