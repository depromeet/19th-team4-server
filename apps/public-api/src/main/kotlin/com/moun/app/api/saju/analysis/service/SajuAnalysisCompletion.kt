package com.moun.app.api.saju.analysis.service

import com.moun.app.domain.saju.entity.ResultFormat
import com.moun.app.domain.saju.repository.SajuAnalysisRepository
import com.moun.app.domain.saju.repository.SajuProfileRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class SajuAnalysisCompletion(
    private val analyses: SajuAnalysisRepository,
    private val profiles: SajuProfileRepository,
) {
    @Transactional
    fun complete(id: Long, attempt: Int, memberId: Long?, result: String, format: ResultFormat, now: LocalDateTime): Boolean {
        if (analyses.complete(id, attempt, result, now, format) == 0) return false
        if (memberId != null) profiles.publishEdit(memberId, id, now)
        return true
    }
}
