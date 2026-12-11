package com.moun.app.api.saju.calculation.llm.prompt

import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.DailyFlowReading
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import com.moun.app.domain.saju.calculation.rule.SajuTables
import java.time.LocalDate

object DailyFlowPrompt {
    const val PURPOSE = "saju.daily"

    val SYSTEM = """
        사주 계산 값과 그날의 일진으로 하루 흐름 점수와 운세를 쓴다.
        morning(05~11시), daytime(11~17시), evening(17~23시), night(23~05시)은 0~100 정수다. 50이 보통이다.
        headline(한 줄 운세), adviceTitle, adviceBody, goodPoint, cautionPoint, luckyItem, luckyColor, luckyDirection은 한국어로 쓴다.
        adviceBody는 1000자 이내, 다른 문장은 각각 255자 이내다. 모든 필드를 채운다.
        미래를 단정하는 표현을 피하고 일상에서 실천할 수 있는 조언을 쓴다.
    """.trimIndent()

    fun user(pillars: FourPillars, date: LocalDate, dayPillar: Pillar): String = buildString {
        appendLine(SajuPromptText.pillars(pillars))
        appendLine("부족한 오행: ${SajuTables.lackingElement(pillars).korean}")
        append("날짜: $date (일진 $dayPillar)")
    }
}

data class DailyFlowAnswer(
    val morning: Int?,
    val daytime: Int?,
    val evening: Int?,
    val night: Int?,
    val headline: String,
    val adviceTitle: String,
    val adviceBody: String,
    val goodPoint: String,
    val cautionPoint: String,
    val luckyItem: String,
    val luckyColor: String,
    val luckyDirection: String,
) {
    fun toReading(): DailyFlowReading? {
        val scores = linkedMapOf(
            "아침" to (morning ?: return null),
            "낮" to (daytime ?: return null),
            "저녁" to (evening ?: return null),
            "밤" to (night ?: return null),
        )
        val text = DailyFortuneText(
            headline.trim(), adviceTitle.trim(), adviceBody.trim(), goodPoint.trim(), cautionPoint.trim(),
            luckyItem.trim(), luckyColor.trim(), luckyDirection.trim(),
        )
        return DailyFlowReading(scores, text)
    }
}
