package com.moun.app.api.saju.profile.service

import com.moun.app.api.saju.analysis.service.StoredAnalysisReader
import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.domain.saju.error.SajuErrorCode
import com.moun.app.domain.saju.repository.SajuAnalysisRepository
import com.moun.app.domain.saju.repository.SajuProfileRepository
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Service

@Service
class SajuProfileReader(
    private val profiles: SajuProfileRepository,
    private val analyses: SajuAnalysisRepository,
    private val results: StoredAnalysisReader,
) {
    fun findByMemberId(memberId: Long): SajuProfileView? {
        val profile = profiles.findById(memberId).orElse(null) ?: return null
        val analysis = analyses.findById(profile.currentAnalysisId).orElseThrow()
        check(analysis.memberId == memberId && analysis.status == AnalysisStatus.COMPLETED)
        val stored = checkNotNull(results.read(analysis))
        return SajuProfileView(memberId, analysis.requestKey, analysis.inputSnapshot, analysis.concernCategory, stored)
    }

    fun requireByMemberId(memberId: Long): SajuProfileView =
        findByMemberId(memberId) ?: throw DomainException(SajuErrorCode.SAJU_PROFILE_NOT_FOUND)
}
