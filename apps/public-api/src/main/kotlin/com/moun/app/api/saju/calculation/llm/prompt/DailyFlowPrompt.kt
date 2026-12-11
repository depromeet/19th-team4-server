package com.moun.app.api.saju.calculation.llm.prompt

import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import java.time.LocalDate

/** 하루의 시간대별 흐름을 구하는 프롬프트. 바꾸면 계산기의 engineId 숫자를 올린다 */
object DailyFlowPrompt {
    const val PURPOSE = "saju.daily"

    /** 시간대 이름(가안). 아침 05~11시, 낮 11~17시, 저녁 17~23시, 밤 23~05시 */
    val TIME_SLOTS = listOf("아침", "낮", "저녁", "밤")

    val SYSTEM = """
        너는 사주 명리로 한 사람의 하루 흐름을 시간대별 점수로 매긴다.

        규칙
        - 그날의 일진과 시간대가 일간과 오행 균형에 어떻게 작용하는지 본다.
        - 시간대: 아침 05~11시, 낮 11~17시, 저녁 17~23시, 밤 23~05시
        - 점수는 0~100이고 50이 보통이다. 시간대마다 차이가 드러나게 매긴다.

        답
        - morning, daytime, evening, night: 아침, 낮, 저녁, 밤의 흐름 점수
    """.trimIndent()

    fun user(pillars: FourPillars, date: LocalDate, dayPillar: Pillar): String = buildString {
        appendLine(SajuPromptText.pillars(pillars))
        append("날짜: $date (일진 $dayPillar)")
    }
}

/** LLM이 답하는 모양. 시간대마다 점수 하나 */
data class TimeScoresAnswer(
    val morning: Int,
    val daytime: Int,
    val evening: Int,
    val night: Int,
) {
    /** 시간대 이름 → 점수. [DailyFlowPrompt.TIME_SLOTS] 순서다 */
    fun toTimeScores(): Map<String, Int> =
        DailyFlowPrompt.TIME_SLOTS.zip(listOf(morning, daytime, evening, night)).toMap(linkedMapOf())
}
