package com.moun.app.api.saju.engine

import com.moun.app.api.saju.analysis.dto.PillarResult
import com.moun.app.api.saju.analysis.dto.PillarsResult
import com.moun.app.api.saju.analysis.service.ReportScreen
import com.moun.app.api.saju.analysis.service.StoredEngineAnalysis
import com.moun.app.api.saju.calculation.rule.RulePillarCalculator
import com.moun.app.client.sajuontology.EngineReport
import com.moun.app.client.sajuontology.SajuEngineClient
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.SajuInput
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper

/**
 * 사주 엔진의 결과 리포트로 분석 결과(ENGINE_V2)를 만든다. LLM은 부르지 않는다.
 *
 * 기둥과 일간은 엔진이 주지 않아 서버 규칙([RulePillarCalculator])으로 계산한다.
 * 완료하기 전에 결과 화면이 그리는 숫자 칸과 추천 소원 셋을 확인한다. 하나라도 비면 분석을 실패로 닫아 회원이 다시 시도하게 한다.
 * 엔진 예외는 잡지 않는다. 어떤 엔진 실패든 분석은 실패다.
 */
@Component
class EngineSajuAnalysisProducer(
    private val client: SajuEngineClient,
    private val pillarCalculator: RulePillarCalculator,
    private val jsonMapper: JsonMapper,
) {
    fun produce(input: SajuInput, targetYear: Int, concern: ConcernCategory?): StoredEngineAnalysis {
        // 엔진은 분야가 있어야 추천 소원 셋을 낸다. 새 분석은 분야가 필수라 없으면 예전 요청이다
        val category = concern ?: throw EngineResultException(REPORT, "input.concern_category", "고민 분야 없음")
        val report = client.report(EngineRequests.report(input, targetYear, category))

        val calculated = pillarCalculator.calculate(input.toBirthInput())
        val pillars = PillarsResult(
            year = PillarResult.of(calculated.year),
            month = PillarResult.of(calculated.month),
            day = PillarResult.of(calculated.day),
            hour = calculated.hour?.let(PillarResult::of),
        )
        // 이름 없이 검사한다. 호칭은 숫자 칸과 소원 수에 영향이 없다
        val screen = ReportScreen(report, pillars, pillarCalculator.engineId, targetYear, address = "")
        val missing = screen.missingRequired()
        if (missing.isNotEmpty()) throw EngineResultException(report.version.question, missing.joinToString(), "비어 있음")
        if (report.recommendedWishes.size != WISHES) {
            throw EngineResultException(report.version.question, "recommended_wishes", "소원 ${report.recommendedWishes.size}개")
        }
        if (report.version.channel != RELEASE_CHANNEL) {
            log.warn("사주 엔진 지식 채널이 release가 아닙니다: question={}, channel={}", report.version.question, report.version.channel)
        }

        return StoredEngineAnalysis(
            version = version(report),
            pillars = pillars,
            pillarEngine = pillarCalculator.engineId,
            wishes = screen.recommendedWishTexts(),
            raw = jsonMapper.readTree(report.raw),
        )
    }

    private fun version(report: EngineReport) = StoredEngineAnalysis.Version(
        question = report.version.question,
        knowledgeBaseVersion = report.version.knowledgeBaseVersion,
        structureHash = report.version.structureHash,
        assetHash = report.version.assetHash,
        wongukFormat = report.version.wongukFormat,
    )

    companion object {
        const val RELEASE_CHANNEL = "release"
        private const val REPORT = "saju.report"
        private const val WISHES = 3
        private val log = LoggerFactory.getLogger(EngineSajuAnalysisProducer::class.java)
    }
}
