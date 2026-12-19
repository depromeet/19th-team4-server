package com.moun.app.api.saju.analysis.dto

/*
 * LLM 경로가 `saju_analysis.result`에 저장하는 모양(LLM_V1). 저장된 행을 읽어야 하므로 칸을 바꾸지 않는다.
 * 응답으로 낼 때는 결과 화면 모양([SajuAnalysisResult])으로 옮긴다.
 */

data class LlmV1Result(
    val calculation: CalculationResult,
    val gem: GemResult? = null,
    val cards: LlmV1Cards? = null,
    val wishSuggestions: WishSuggestions? = null,
)

data class LlmV1Cards(
    val pastYear: LlmV1PastYearCard,
    val basic: LlmV1BasicCard,
    val targetYear: LlmV1TargetYearCard,
    val concern: LlmV1ConcernCard,
    val lackingElement: LlmV1LackingElementCard,
)

data class LlmV1PastYearCard(val title: String, val description: String)

data class LlmV1BasicCard(
    val personality: String,
    val strength: String,
    val challenge: String,
    val impression: String,
    val weakness: String? = null,
)

data class LlmV1TargetYearCard(
    val summary: String,
    val firstHalf: String,
    val secondHalf: String,
    val changeFromPastYear: String,
    val description: String? = null,
    val motto: String? = null,
)

data class LlmV1ConcernCard(val overview: String, val quarterlyGuidance: List<String>, val pursue: String, val avoid: String)

data class LlmV1LackingElementCard(val effect: String, val action: String)
