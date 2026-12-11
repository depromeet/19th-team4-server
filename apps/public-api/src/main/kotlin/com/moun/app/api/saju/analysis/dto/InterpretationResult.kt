package com.moun.app.api.saju.analysis.dto

data class GemResult(val title: String, val summary: String)

data class InterpretationCards(
    val pastYear: PastYearCard,
    val basic: BasicCard,
    val targetYear: TargetYearCard,
    val concern: ConcernCard,
    val lackingElement: LackingElementCard,
)

data class PastYearCard(val title: String, val description: String)
data class BasicCard(
    val personality: String,
    val strength: String,
    val challenge: String,
    val impression: String,
    val weakness: String? = null,
)
data class TargetYearCard(
    val summary: String,
    val firstHalf: String,
    val secondHalf: String,
    val changeFromPastYear: String,
    val description: String? = null,
    val motto: String? = null,
)
data class ConcernCard(val overview: String, val quarterlyGuidance: List<String>, val pursue: String, val avoid: String)
data class LackingElementCard(val effect: String, val action: String)
data class WishSuggestions(val main: List<String>, val more: List<String> = emptyList())
