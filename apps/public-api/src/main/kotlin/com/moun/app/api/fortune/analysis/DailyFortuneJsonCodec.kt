package com.moun.app.api.fortune.analysis

import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.domain.fortune.entity.DailyFortune
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.kotlinModule
import tools.jackson.module.kotlin.readValue

/**
 * `daily_fortune`의 JSON 칸과 타입 사이를 오가는 곳. JSON 트리는 여기서만 다룬다.
 *
 * ENGINE_V2는 만들 때 그날의 분석([DailySajuAnalysis])을 `analysis` 칸에 굳히고, 읽을 때 그 칸만 쓴다.
 * 엔진 응답 원문은 판과 함께 `engine_snapshot` 칸에 떠 두고([EngineSnapshot]) 보관만 한다.
 * `analysis` 칸이 빈 옛 행은 보관한 원문을 엔진 클라이언트로 다시 읽어, 만들 때와 똑같이 옮긴다.
 *
 * 웹 응답용 `JsonMapper`의 설정이 저장 모양을 바꾸지 않게 자기 mapper를 쓴다. 모르는 필드는 무시한다.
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
        val version = checkNotNull(analysis.version) { "엔진 판이 없는 분석" }
        val snapshot = EngineSnapshot(
            version = EngineSnapshot.Version(checkNotNull(version.question) { "엔진 질문 유형이 없는 분석" }, version.knowledgeBaseVersion),
            raw = mapper.readTree(rawEngineResponse),
        )
        return EngineColumns(
            analysis = mapper.writeValueAsString(analysis),
            engineSnapshot = mapper.writeValueAsString(snapshot),
            // NOT NULL 칸이라 빈 객체를 적는다. 이 칸은 LLM_V1의 구간 점수 맵만 뜻한다
            timeScores = EMPTY_OBJECT,
        )
    }

    /** ENGINE_V2 운세의 분석. `analysis` 칸이 있으면 그것만 쓰고, 빈 옛 행은 보관한 원문에서 다시 옮긴다 */
    fun readAnalysis(fortune: DailyFortune): DailySajuAnalysis {
        fortune.analysis?.let { return mapper.readValue<DailySajuAnalysis>(it) }
        val snapshot = mapper.readValue<EngineSnapshot>(checkNotNull(fortune.engineSnapshot) { "엔진 원문이 없는 ENGINE_V2 운세" })
        return DailySajuAnalysis.from(EngineToday.parse(mapper.writeValueAsString(snapshot.raw)))
    }

    /**
     * @property analysis `analysis` 칸. [DailySajuAnalysis]
     * @property engineSnapshot `engine_snapshot` 칸. [EngineSnapshot]
     * @property timeScores `time_scores` 칸. 늘 `{}`
     */
    class EngineColumns(val analysis: String, val engineSnapshot: String, val timeScores: String)

    private const val EMPTY_OBJECT = "{}"
}
