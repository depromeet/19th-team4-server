package com.moun.app.api.fortune.analysis

import com.moun.app.domain.saju.entity.ResultFormat
import tools.jackson.databind.JsonNode

/**
 * ENGINE_V2 운세가 `daily_fortune.engine_snapshot`에 저장하는 모양. 엔진이 그때 준 응답 원문(봉투 전체)을 판과 함께 떠 둔다.
 * 원문에는 이름이 없다. 문의와 감사를 위해 보관만 하고, `analysis` 칸이 빈 옛 행만 이 원문에서 분석을 다시 옮겨 읽는다.
 * [DailyFortuneJsonCodec]만 쓴다.
 */
data class EngineSnapshot(
    val format: ResultFormat = ResultFormat.ENGINE_V2,
    val version: Version,
    val raw: JsonNode,
) {
    data class Version(val question: String, val knowledgeBaseVersion: String?)
}
