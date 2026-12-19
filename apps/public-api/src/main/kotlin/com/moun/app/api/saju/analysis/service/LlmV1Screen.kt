package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.dto.BasicCard
import com.moun.app.api.saju.analysis.dto.BasicTrait
import com.moun.app.api.saju.analysis.dto.ChangeAspect
import com.moun.app.api.saju.analysis.dto.ConcernCard
import com.moun.app.api.saju.analysis.dto.ConcernQuarter
import com.moun.app.api.saju.analysis.dto.ConcernTiming
import com.moun.app.api.saju.analysis.dto.HalfYearFlow
import com.moun.app.api.saju.analysis.dto.IncomingEnergy
import com.moun.app.api.saju.analysis.dto.InterpretationCards
import com.moun.app.api.saju.analysis.dto.LackingElementCard
import com.moun.app.api.saju.analysis.dto.LackingElementRemedy
import com.moun.app.api.saju.analysis.dto.LlmV1Cards
import com.moun.app.api.saju.analysis.dto.LlmV1Result
import com.moun.app.api.saju.analysis.dto.PastYearCard
import com.moun.app.api.saju.analysis.dto.SajuAnalysisResult
import com.moun.app.api.saju.analysis.dto.TargetYearCard
import com.moun.app.api.saju.analysis.dto.YearChange
import com.moun.app.api.saju.analysis.service.ScreenText.PLACEHOLDER

/**
 * 원문이 없는 예전 LLM 결과를 지금 결과 화면 모양으로 옮긴다.
 *
 * 그때 없던 칸은 보류 표시로 채운다. 모양만 바뀐 칸(반기, 좋은 것, 조심할 것, 분기 안내)은 예전 글을 옮겨 담아
 * 새 칸만 읽는 화면에서도 예전 풀이가 보이게 한다. 계산 값과 원석은 저장한 그대로다.
 */
object LlmV1Screen {

    fun of(stored: LlmV1Result): SajuAnalysisResult = SajuAnalysisResult(
        calculation = stored.calculation,
        gem = stored.gem,
        cards = stored.cards?.let { cards(it, stored) },
        wishSuggestions = stored.wishSuggestions,
    )

    private fun cards(old: LlmV1Cards, stored: LlmV1Result) = InterpretationCards(
        pastYear = PastYearCard(
            title = old.pastYear.title,
            description = old.pastYear.description,
            lowestMonthNote = PLACEHOLDER,
            energyTitle = PLACEHOLDER,
            incomingEnergy = IncomingEnergy(PLACEHOLDER, PLACEHOLDER),
        ),
        basic = BasicCard(
            title = PLACEHOLDER,
            personality = old.basic.personality,
            traits = listOf(BasicTrait(PLACEHOLDER, false), BasicTrait(PLACEHOLDER, false), BasicTrait(PLACEHOLDER, true)),
            traitsConclusion = PLACEHOLDER,
            dayMasterName = PLACEHOLDER,
            dayMasterDescription = PLACEHOLDER,
            strengths = ScreenText.fixed(emptyList(), 3),
            weaknesses = ScreenText.fixed(emptyList(), 3),
            impression = old.basic.impression,
            impressionNote = PLACEHOLDER,
            strength = old.basic.strength,
            challenge = old.basic.challenge,
            weakness = old.basic.weakness,
        ),
        targetYear = TargetYearCard(
            summary = old.targetYear.summary,
            incomingEnergy = IncomingEnergy(PLACEHOLDER, PLACEHOLDER),
            firstHalf = old.targetYear.firstHalf,
            secondHalf = old.targetYear.secondHalf,
            firstHalfFlow = HalfYearFlow(PLACEHOLDER, old.targetYear.firstHalf),
            secondHalfFlow = HalfYearFlow(PLACEHOLDER, old.targetYear.secondHalf),
            changes = ChangeAspect.entries.map { YearChange(it, PLACEHOLDER, PLACEHOLDER) },
            changeFromPastYear = old.targetYear.changeFromPastYear,
            description = old.targetYear.description,
            motto = old.targetYear.motto,
        ),
        concern = ConcernCard(
            title = PLACEHOLDER,
            overview = old.concern.overview,
            quarters = List(QUARTERS) { ConcernQuarter(PLACEHOLDER, old.concern.quarterlyGuidance.getOrNull(it) ?: PLACEHOLDER) },
            quarterlyGuidance = old.concern.quarterlyGuidance,
            pursue = old.concern.pursue,
            avoid = old.concern.avoid,
            pursueItems = ScreenText.fixed(listOf(old.concern.pursue), 3),
            avoidItems = ScreenText.fixed(listOf(old.concern.avoid), 3),
            // 예전 풀이에는 분야의 때가 없어 같은 자리에 그리던 가장 좋은 시기를 옮긴다
            timing = ConcernTiming(BEST_PERIOD, listOf(stored.calculation.targetYear.bestPeriod)),
        ),
        lackingElement = LackingElementCard(
            meaning = PLACEHOLDER,
            effects = ScreenText.fixed(emptyList(), 3),
            remedy = LackingElementRemedy(PLACEHOLDER, PLACEHOLDER, PLACEHOLDER),
            effect = old.lackingElement.effect,
            action = old.lackingElement.action,
        ),
    )

    private const val QUARTERS = 4
    private const val BEST_PERIOD = "가장 좋은 시기"
}
