package com.moun.app.api.saju.calculation.llm.prompt

import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.rule.SajuTables

/** 계산 프롬프트에 사주팔자를 적는 방법. 세 계산이 같은 모양으로 적는다 */
object SajuPromptText {

    fun pillars(pillars: FourPillars): String = buildString {
        appendLine("사주팔자: 연주 ${pillars.year}, 월주 ${pillars.month}, 일주 ${pillars.day}, 시주 ${pillars.hour ?: "모름"}")
        appendLine("일간: ${pillars.dayMaster.korean}(${pillars.dayMaster.element.korean})")
        val counts = SajuTables.fiveElements(pillars)
        append("오행 개수: ")
        append(FiveElement.entries.joinToString(", ") { "${it.korean} ${counts[it] ?: 0}" })
    }
}
