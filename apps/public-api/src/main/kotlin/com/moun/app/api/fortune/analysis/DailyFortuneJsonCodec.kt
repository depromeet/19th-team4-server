package com.moun.app.api.fortune.analysis

import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.domain.fortune.entity.DailyFortune
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.NullNode
import tools.jackson.module.kotlin.kotlinModule
import tools.jackson.module.kotlin.readValue

/**
 * `daily_fortune`의 JSON 칸과 타입 사이를 오가는 곳. JSON 트리는 여기서만 다룬다.
 *
 * 웹 응답용 `JsonMapper`의 설정이 저장 모양을 바꾸지 않게 자기 mapper를 쓴다.
 */
object DailyFortuneJsonCodec {

    private val mapper: JsonMapper = JsonMapper.builder()
        .addModule(kotlinModule())
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .build()

    /** LLM_V1의 `time_scores`: 구간 이름과 점수의 맵 */
    fun writeTimeScores(scores: Map<String, Int>): String = mapper.writeValueAsString(scores)

    fun readTimeScores(fortune: DailyFortune): Map<String, Int> = mapper.readValue(fortune.timeScores)

    /**
     * ENGINE_V2 운세가 적는 JSON 칸
     *
     * @param rawEngineResponse 엔진 응답 원문(봉투 전체)
     */
    fun engineColumns(analysis: DailySajuAnalysis, rawEngineResponse: String): EngineColumns {
        val raw = mapper.readTree(rawEngineResponse)
        val version = checkNotNull(analysis.version) { "엔진 판이 없는 분석" }
        val snapshot = EngineSnapshot(
            version = EngineSnapshot.Version(checkNotNull(version.question) { "엔진 질문 유형이 없는 분석" }, version.knowledgeBaseVersion),
            raw = raw,
        )
        return EngineColumns(
            // 시간대 점수 칸은 운세 형식과 상관없이 늘 채운다. 응답은 원문에서 다시 만든다
            timeScores = mapper.writeValueAsString(raw.path("results").get("time_scores") ?: NullNode.instance),
            engineResult = mapper.writeValueAsString(snapshot),
        )
    }

    /** ENGINE_V2 운세의 분석. 보관한 원문을 엔진 클라이언트로 다시 읽어 옮긴다 */
    fun readAnalysis(fortune: DailyFortune): DailySajuAnalysis {
        val snapshot = mapper.readValue<EngineSnapshot>(checkNotNull(fortune.engineResult) { "엔진 원문이 없는 ENGINE_V2 운세" })
        return DailySajuAnalysis.from(EngineToday.parse(mapper.writeValueAsString(snapshot.raw)))
    }

    class EngineColumns(val timeScores: String, val engineResult: String)
}
