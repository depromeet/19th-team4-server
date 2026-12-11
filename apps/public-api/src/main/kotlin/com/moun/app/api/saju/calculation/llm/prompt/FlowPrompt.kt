package com.moun.app.api.saju.calculation.llm.prompt

import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.rule.SajuTables

/** 한 해의 흐름을 구하는 프롬프트. 바꾸면 계산기의 engineId 숫자를 올린다 */
object FlowPrompt {
    const val PURPOSE = "saju.flow"

    val SYSTEM = """
        너는 사주 명리로 한 사람의 한 해 흐름을 점수로 매긴다.

        규칙
        - 그해의 세운과 달마다의 월운이 일간과 오행 균형에 어떻게 작용하는지 본다.
        - 달은 양력 1월~12월로 본다.
        - 점수는 0~100이고 50이 보통이다. 달마다 차이가 드러나게 매긴다.

        답
        - flowScore: 그해 전체 흐름 점수
        - monthlyScores: 1월부터 12월까지 달마다의 흐름 점수 12개
    """.trimIndent()

    fun user(pillars: FourPillars, year: Int): String = buildString {
        appendLine(SajuPromptText.pillars(pillars))
        append("연도: ${year}년 (세운 ${SajuTables.yearPillar(year)})")
    }
}

/** LLM이 답하는 모양 */
data class FlowAnswer(
    val flowScore: Int,
    val monthlyScores: List<Int>,
)
