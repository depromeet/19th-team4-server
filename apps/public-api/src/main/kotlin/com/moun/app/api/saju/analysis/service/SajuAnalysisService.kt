package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.config.SajuAnalysisProperties
import com.moun.app.api.saju.analysis.dto.SajuAnalysisView
import com.moun.app.api.saju.analysis.dto.WishSuggestions
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.domain.saju.entity.SajuAnalysis
import com.moun.app.domain.saju.error.SajuErrorCode
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.SajuInput
import com.moun.app.domain.saju.input.SajuInputSnapshot
import com.moun.app.domain.saju.repository.SajuAnalysisRepository
import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.DomainException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.LocalDateTime

/**
 * 로그인 전 사주 분석을 요청하고 조회한다.
 *
 * 요청 키 하나에 분석 하나다. 같은 키로 다시 요청하면 새로 만들지 않고 지금 상태를 돌려주며,
 * 실패했거나 멈춘(오래된 PENDING) 분석만 처음 저장한 입력으로 다시 시작한다.
 *
 * 실행 스레드가 행을 읽을 수 있도록 메서드 전체를 트랜잭션으로 묶지 않는다. 저장소 호출마다 바로 커밋된다.
 */
@Service
class SajuAnalysisService(
    private val repository: SajuAnalysisRepository,
    private val executor: SajuAnalysisExecutor,
    private val runner: SajuAnalysisRunner,
    private val properties: SajuAnalysisProperties,
    private val clock: Clock,
    private val businessDay: BusinessDay,
    private val results: StoredAnalysisReader,
) {
    /**
     * 같은 키로 다른 입력이 와도 처음 입력으로 계속한다. 입력을 바꾸려면 새 키로 요청한다.
     */
    fun request(requestKey: String, input: SajuInput, concernCategory: ConcernCategory?): SajuAnalysisView {
        validate(input)

        val created = repository.findByRequestKey(requestKey) == null && create(requestKey, input, concernCategory)
        val analysis = findVisible(requestKey)
        if (created) return start(analysis)

        val now = now()
        if (repository.restart(requestKey, now, now.minus(properties.staleAfter)) == 1) {
            return start(findVisible(requestKey))
        }
        return view(analysis)
    }

    fun get(requestKey: String): SajuAnalysisView = view(findVisible(requestKey))

    fun wishSuggestions(requestKey: String): WishSuggestions? {
        val analysis = findVisible(requestKey)
        if (analysis.status != AnalysisStatus.COMPLETED) {
            throw DomainException(SajuErrorCode.SAJU_ANALYSIS_NOT_COMPLETED)
        }
        return results.read(analysis)?.screen(analysis.inputSnapshot.name)?.wishSuggestions
    }

    internal fun validate(input: SajuInput) {
        if (input.solarBirthDate.isAfter(businessDay.today())) {
            throw DomainException(CommonErrorCode.INVALID_INPUT, "생년월일이 오늘보다 뒤입니다.")
        }
    }

    internal fun newAnalysis(requestKey: String, input: SajuInput, concernCategory: ConcernCategory?, memberId: Long? = null) =
        SajuAnalysis(requestKey, concernCategory, properties.targetYear, SajuInputSnapshot.of(input), now(), memberId = memberId)

    /** @return 이 요청이 만들었으면 true, 같은 키로 동시에 온 다른 요청이 먼저 만들었으면 false */
    private fun create(requestKey: String, input: SajuInput, concernCategory: ConcernCategory?): Boolean =
        try {
            val analysis = newAnalysis(requestKey, input, concernCategory)
            repository.saveAndFlush(analysis)
            true
        } catch (e: DataIntegrityViolationException) {
            false
        }

    internal fun start(analysis: SajuAnalysis): SajuAnalysisView {
        val id = analysis.id
        val attempt = analysis.attempt
        if (executor.submit { runner.run(id, attempt) }) {
            return SajuAnalysisView(analysis.requestKey, AnalysisStatus.PENDING, null, null)
        }
        // 다 차서 받지 못했다. 같은 키로 다시 요청하면 다시 시작한다
        repository.fail(id, attempt, now())
        return SajuAnalysisView(analysis.requestKey, AnalysisStatus.FAILED, null, null)
    }

    /** 회원이 가져간 분석은 로그인 전 요청 키로 볼 수 없다 */
    private fun findVisible(requestKey: String): SajuAnalysis =
        repository.findByRequestKey(requestKey)?.takeIf { it.memberId == null }
            ?: throw DomainException(SajuErrorCode.SAJU_ANALYSIS_NOT_FOUND)

    internal fun view(analysis: SajuAnalysis): SajuAnalysisView {
        val stored = results.read(analysis)
        return SajuAnalysisView(
            requestKey = analysis.requestKey,
            status = analysis.status,
            resultFormat = stored?.format,
            // 호칭은 저장한 원문에 넣지 않고 응답을 만들 때 채운다
            result = stored?.screen(analysis.inputSnapshot.name),
        )
    }

    private fun now(): LocalDateTime = LocalDateTime.now(clock)
}
