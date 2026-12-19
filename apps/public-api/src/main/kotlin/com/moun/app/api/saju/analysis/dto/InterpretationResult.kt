package com.moun.app.api.saju.analysis.dto

import com.fasterxml.jackson.annotation.JsonProperty
import io.swagger.v3.oas.annotations.media.Schema

/*
 * 결과 화면의 카드. 엔진이 정하지 못한 글 칸은 보류 표시「–」(U+2013)이고, 배열 칸은 계약의 길이를 지킨다.
 * deprecated 칸은 이전 화면이 읽던 칸이라 새 칸으로 옮길 때까지 함께 낸다.
 */

data class GemResult(val title: String, val summary: String)

data class InterpretationCards(
    val pastYear: PastYearCard,
    val basic: BasicCard,
    val targetYear: TargetYearCard,
    val concern: ConcernCard,
    val lackingElement: LackingElementCard,
)

data class PastYearCard(
    val title: String,
    val description: String,
    val lowestMonthNote: String,
    val energyTitle: String,
    val incomingEnergy: IncomingEnergy,
)

data class IncomingEnergy(val name: String, val description: String)

data class BasicCard(
    val title: String,
    val personality: String,
    @field:Schema(description = "3개")
    val traits: List<BasicTrait>,
    val traitsConclusion: String,
    @field:Schema(description = "중심 기운 이름 줄. 예: 큰 바다의 물, 임수")
    val dayMasterName: String,
    val dayMasterDescription: String,
    @field:Schema(description = "3개")
    val strengths: List<String>,
    @field:Schema(description = "3개")
    val weaknesses: List<String>,
    val impression: String,
    val impressionNote: String,
    @field:Schema(deprecated = true, description = "traits와 strengths로 대체")
    val strength: String,
    @field:Schema(deprecated = true, description = "traits로 대체")
    val challenge: String,
    @field:Schema(deprecated = true, description = "weaknesses로 대체", nullable = true)
    val weakness: String?,
)

data class BasicTrait(
    val text: String,
    // is로 시작하는 Boolean은 직렬화 설정에 따라 이름에서 is가 빠질 수 있어 이름을 못 박는다
    @get:JsonProperty("isCore")
    @field:Schema(description = "\"그래서 힘들었어요\"로 강조하는 특성")
    val isCore: Boolean,
)

data class TargetYearCard(
    val summary: String,
    val incomingEnergy: IncomingEnergy,
    @field:Schema(description = "상반기 설명 글. 제목까지 쓰려면 firstHalfFlow를 읽는다")
    val firstHalf: String,
    @field:Schema(description = "하반기 설명 글. 제목까지 쓰려면 secondHalfFlow를 읽는다")
    val secondHalf: String,
    val firstHalfFlow: HalfYearFlow,
    val secondHalfFlow: HalfYearFlow,
    @field:Schema(description = "흐름, 사람, 마음 3개")
    val changes: List<YearChange>,
    @field:Schema(deprecated = true, description = "changes로 대체")
    val changeFromPastYear: String,
    @field:Schema(nullable = true)
    val description: String?,
    @field:Schema(nullable = true)
    val motto: String?,
)

data class HalfYearFlow(val title: String, val description: String)

data class YearChange(val aspect: ChangeAspect, val from: String, val to: String)

enum class ChangeAspect { FLOW, PEOPLE, MIND }

data class ConcernCard(
    val title: String,
    val overview: String,
    @field:Schema(description = "분기 순서대로 4개")
    val quarters: List<ConcernQuarter>,
    @field:Schema(deprecated = true, description = "quarters로 대체")
    val quarterlyGuidance: List<String>,
    @field:Schema(description = "좋은 것을 한 문단으로 이은 글. 항목은 pursueItems")
    val pursue: String,
    @field:Schema(description = "조심할 것을 한 문단으로 이은 글. 항목은 avoidItems")
    val avoid: String,
    @field:Schema(description = "3개")
    val pursueItems: List<String>,
    @field:Schema(description = "3개")
    val avoidItems: List<String>,
    @field:Schema(description = "첫 화면 셋째 타일인 분야의 때")
    val timing: ConcernTiming,
)

data class ConcernQuarter(val name: String, val guidance: String)

/**
 * 고민 분야의 때. 이름이 분야와 때 형태에 따라 달라져(취업운이 열리는 때, 일로 바빠지는 때 등) 라벨도 서버가 낸다.
 * 같은 높이의 달이 떨어져 있으면 구간이 둘이다(예: 1월·8–9월). 때가 없는 해는 이름만 있고 구간이 없다.
 */
data class ConcernTiming(
    @field:Schema(description = "타일 라벨. 예: 취업운이 열리는 때")
    val label: String,
    @field:Schema(description = "타일 값. 이른 구간부터 0–2개이고 화면은 가운뎃점으로 잇는다(예: 1월·8–9월)")
    val periods: List<MonthPeriod>,
)

data class LackingElementCard(
    val meaning: String,
    @field:Schema(description = "3개")
    val effects: List<String>,
    val remedy: LackingElementRemedy,
    @field:Schema(deprecated = true, description = "effects로 대체")
    val effect: String,
    @field:Schema(deprecated = true, description = "remedy.action으로 대체")
    val action: String,
)

data class LackingElementRemedy(val color: String, val time: String, val action: String)

/**
 * @property main 추천 소원. 엔진 결과는 셋이다
 * @property more 이전 화면의 추가 추천. 엔진 결과는 늘 빈 배열이다
 */
data class WishSuggestions(
    val main: List<String>,
    @field:Schema(deprecated = true, description = "main으로 대체")
    val more: List<String> = emptyList(),
)
