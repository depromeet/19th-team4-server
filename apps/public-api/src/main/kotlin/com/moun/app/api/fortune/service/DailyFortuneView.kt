package com.moun.app.api.fortune.service

import com.moun.app.api.fortune.analysis.DailySajuAnalysis
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import com.moun.app.domain.saju.entity.ResultFormat
import java.time.LocalDate

/**
 * 하루 운세. 엔진 운세에만 [analysis]가 있다.
 *
 * @property text 엔진 문장의 호칭을 채운 글
 * @property timeScores 구간 이름과 점수의 맵. 엔진 운세는 시진 점수에서 여섯 구간을 만들고, 정하지 못한 구간은 null이다
 * @property analysis 그날의 사주 분석
 */
data class DailyFortuneView(
    val fortuneDate: LocalDate,
    val dayPillar: Pillar,
    val resultFormat: ResultFormat,
    val timeScores: Map<String, Int?>,
    val text: DailyFortuneText,
    val analysis: DailySajuAnalysis? = null,
) {
    val summary: String? get() = text.headline

    /**
     * 개운법 설명 프롬프트에 넣을 그날 운세. 엔진 운세는 엔진이 LLM에 넘겨도 된다고 고른 재료만 넣고,
     * 일진 간지나 시간대 점수 표는 넣지 않는다.
     */
    fun explanationMaterial(): String = when (analysis) {
        // LLM 운세는 예전 프롬프트 줄을 그대로 둔다. 바꾸면 같은 설정에서도 LLM 답이 달라진다
        null -> "일진: $dayPillar\n시간대별 점수: $timeScores\n운세 요약: $summary"
        else -> "오늘의 운세:\n" + analysis.materials.joinToString("\n") { material ->
            "  " + listOfNotNull(material.id, material.plainMeaning, material.reasons.takeIf { it.isNotEmpty() }?.joinToString(" / "))
                .joinToString(": ")
        }
    }
}
