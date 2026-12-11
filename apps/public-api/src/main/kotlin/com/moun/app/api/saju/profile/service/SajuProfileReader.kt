package com.moun.app.api.saju.profile.service

import com.moun.app.api.saju.analysis.dto.SajuAnalysisResult
import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.domain.saju.error.SajuErrorCode
import com.moun.app.domain.saju.repository.SajuAnalysisRepository
import com.moun.app.domain.saju.repository.SajuProfileRepository
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Service
import tools.jackson.databind.json.JsonMapper

@Service
class SajuProfileReader(
    private val profiles: SajuProfileRepository,
    private val analyses: SajuAnalysisRepository,
    private val jsonMapper: JsonMapper,
) {
    fun findByMemberId(memberId: Long): SajuProfileView? {
        val profile = profiles.findById(memberId).orElse(null) ?: return null
        val analysis = analyses.findById(profile.currentAnalysisId).orElseThrow()
        check(analysis.memberId == memberId && analysis.status == AnalysisStatus.COMPLETED)
        val input = analysis.inputSnapshot
        val result = jsonMapper.readValue(checkNotNull(analysis.result), SajuAnalysisResult::class.java)
        return SajuProfileView(
            memberId, analysis.requestKey, input.name, input.gender, input.birthDate, input.calendarType,
            input.leapMonth, input.birthTime, analysis.concernCategory, result,
        )
    }

    fun requireByMemberId(memberId: Long): SajuProfileView =
        findByMemberId(memberId) ?: throw DomainException(SajuErrorCode.SAJU_PROFILE_NOT_FOUND)
}
