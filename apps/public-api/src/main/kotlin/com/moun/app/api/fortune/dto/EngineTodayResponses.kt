package com.moun.app.api.fortune.dto

import com.moun.app.api.saju.engine.dto.VocabularyTerm
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import io.swagger.v3.oas.annotations.media.Schema

/*
 * 엔진으로 만든 오늘의 운세(ENGINE_V2)에만 있는 칸. 저장한 엔진 원본에서 다시 만든다.
 * 정해지지 않은 값은 null이고 onHold에 경로가 있다.
 */

@Schema(description = "ENGINE_V2의 시간대 점수. 엔진의 시진 열둘과 구간 다섯(시진 경계)이다")
data class EngineTimeScores(
    @field:Schema(description = "하루 바탕 점수", nullable = true)
    val dayBaseScore: Int?,
    @field:Schema(description = "자시(23:30–01:30)부터 열두 시진")
    val sijin: List<EngineSijinScore>,
    @field:Schema(description = "dawn 01:30–05:30, morning 05:30–09:30, daytime 09:30–15:30, evening 15:30–21:30, night 21:30–01:30")
    val dayParts: List<EngineDayPart>,
)

data class EngineSijinScore(
    @field:Schema(nullable = true) val branch: VocabularyTerm?,
    @field:Schema(example = "23:30") val start: String?,
    @field:Schema(example = "01:30") val end: String?,
    @field:Schema(nullable = true) val element: FiveElement?,
    @field:Schema(description = "50~100. 정해지지 않으면 null", nullable = true) val score: Int?,
)

data class EngineDayPart(
    @field:Schema(description = "dawn, morning, daytime, evening, night") val id: String,
    val sijin: List<VocabularyTerm>,
    val start: String?,
    val end: String?,
    @field:Schema(description = "정해지지 않으면 null", nullable = true) val score: Int?,
)

data class EngineIljin(
    @field:Schema(nullable = true) val stem: EngineIljinCharacter?,
    @field:Schema(nullable = true) val branch: EngineIljinCharacter?,
)

data class EngineIljinCharacter(
    val character: VocabularyTerm,
    @field:Schema(nullable = true) val element: FiveElement?,
    @field:Schema(nullable = true) val sipsin: VocabularyTerm?,
    @field:Schema(description = "favorable, less-favorable 등. 정해지지 않으면 null", nullable = true) val effect: String?,
)

data class EngineLuck(
    @field:Schema(nullable = true) val element: FiveElement?,
    @field:Schema(description = "방위 ID(예: north). 화면 글은 luckyDirection", nullable = true) val direction: String?,
)

data class EngineGoodToCarry(
    @field:Schema(nullable = true) val element: FiveElement?,
    @field:Schema(description = "물건 ID(예: notebook). 화면 글은 luckyItem", nullable = true) val item: String?,
)
