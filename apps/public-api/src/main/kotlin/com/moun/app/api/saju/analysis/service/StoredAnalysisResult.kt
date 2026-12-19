package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.dto.LlmV1Result
import com.moun.app.api.saju.analysis.dto.PillarsResult
import com.moun.app.api.saju.analysis.dto.SajuAnalysisResult
import com.moun.app.api.saju.engine.EngineVocabulary
import com.moun.app.client.sajuontology.EngineReport
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.entity.ResultFormat
import com.moun.app.domain.saju.entity.SajuAnalysis
import org.springframework.stereotype.Component
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

/**
 * 저장한 분석 결과. 모양은 지금 설정이 아니라 저장할 때 남긴 [ResultFormat]이 정한다.
 * 그래서 경로를 바꾼 뒤에도 이미 만든 결과를 읽을 수 있다. 응답은 형식과 상관없이 늘 결과 화면 모양이다.
 */
sealed interface StoredAnalysisResult {
    val format: ResultFormat

    /** 소원과 돌의 기운. 엔진이 주춧돌을 보류했으면 null이다 */
    val foundationElement: FiveElement?

    /** 결과 화면. 호칭을 채워 조회할 때마다 다시 짠다 */
    fun screen(name: String): SajuAnalysisResult

    class Llm(val result: LlmV1Result) : StoredAnalysisResult {
        override val format = ResultFormat.LLM_V1

        // LLM 경로는 부족한 기운을 소원의 기운으로 썼다
        override val foundationElement: FiveElement get() = result.calculation.lackingElement

        // LLM 결과는 호칭을 넣어 만든 문장이라 이름이 필요 없다
        override fun screen(name: String): SajuAnalysisResult = LlmV1Screen.of(result)
    }

    class Engine(val stored: StoredEngineAnalysis, val report: EngineReport, private val targetYear: Int) : StoredAnalysisResult {
        override val format = ResultFormat.ENGINE_V2

        override val foundationElement: FiveElement? get() = EngineVocabulary.element(report.cornerstone)

        override fun screen(name: String): SajuAnalysisResult =
            ReportScreen(report, stored.pillars, stored.pillarEngine, targetYear, FormOfAddress.of(name), stored.wishes).result()
    }
}

/**
 * ENGINE_V2로 `saju_analysis.result`에 저장하는 모양. 엔진 응답 원문과 판 정보, 서버가 계산한 기둥, 분석 때 고른 소원 글을 둔다.
 * 원문에는 이름이 없고 호칭은 응답을 만들 때 채운다.
 *
 * @property version 원문이 나온 판. 저장본은 다시 계산하지 않으므로 문의가 오면 이 판으로 거슬러 본다
 * @property pillarEngine 기둥을 계산한 규칙(예: `rule:v1`)
 * @property wishes 추천 소원 글. 원문의 문장보다 먼저 쓴다
 * @property raw 엔진 응답 원문(봉투 전체)
 */
data class StoredEngineAnalysis(
    val format: ResultFormat = ResultFormat.ENGINE_V2,
    val version: Version,
    val pillars: PillarsResult,
    val pillarEngine: String,
    val wishes: List<String>,
    val raw: JsonNode,
) {
    data class Version(
        val question: String,
        val knowledgeBaseVersion: String?,
        val structureHash: String?,
        val assetHash: String?,
        val wongukFormat: String?,
    )
}

@Component
class StoredAnalysisReader(
    private val jsonMapper: JsonMapper,
) {
    /** 끝나지 않아 결과가 없으면 null */
    fun read(analysis: SajuAnalysis): StoredAnalysisResult? =
        analysis.result?.let { read(analysis.resultFormat, it, analysis.targetYear) }

    fun read(format: ResultFormat, result: String, targetYear: Int): StoredAnalysisResult = when (format) {
        ResultFormat.LLM_V1 -> StoredAnalysisResult.Llm(jsonMapper.readValue(result, LlmV1Result::class.java))
        ResultFormat.ENGINE_V2 -> {
            val stored = jsonMapper.readValue(result, StoredEngineAnalysis::class.java)
            StoredAnalysisResult.Engine(stored, EngineReport.parse(jsonMapper.writeValueAsString(stored.raw)), targetYear)
        }
    }
}
