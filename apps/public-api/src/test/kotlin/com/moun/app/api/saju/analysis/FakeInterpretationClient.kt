package com.moun.app.api.saju.analysis

import com.moun.app.api.saju.analysis.dto.BasicCard
import com.moun.app.api.saju.analysis.dto.ConcernCard
import com.moun.app.api.saju.analysis.dto.LackingElementCard
import com.moun.app.api.saju.analysis.dto.PastYearCard
import com.moun.app.api.saju.analysis.dto.TargetYearCard
import com.moun.app.api.saju.analysis.dto.WishSuggestions
import com.moun.app.api.saju.analysis.service.BasicInterpretation
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest

internal class FakeInterpretationClient(
    @Volatile var overrideAnswer: (LlmRequest) -> Any? = { null },
) : LlmClient {
    override fun <T : Any> generate(request: LlmRequest, responseType: Class<T>): T {
        val answer = overrideAnswer(request) ?: when (request.purpose.substringAfterLast('.')) {
            "basic" -> BasicInterpretation(
                "고요한", "차분하게 준비해요",
                BasicCard("차분해요", "꾸준해요", "쉬어 가요", "믿음직해요", weakness = "결정하기 어려워요"),
                LackingElementCard("쉽게 지쳐요", "산책해요"),
            )
            "past-year" -> PastYearCard("지난해", "한 해를 돌아봐요")
            "target-year" -> TargetYearCard("시작", "준비해요", "실천해요", "천천히 바꿔요", description = "준비와 실천을 잇는 해예요", motto = "한 걸음씩")
            "concern" -> ConcernCard("차분히 준비해요", List(4) { "계획을 세워요" }, "계획", "무리")
            "wish-suggestions" -> WishSuggestions(
                listOf("규칙적으로 운동하기", "책 한 권 읽기", "친구에게 연락하기"),
                listOf("일찍 잠들기", "매일 걷기", "일기 쓰기"),
            )
            else -> error("Unexpected LLM call: ${request.purpose}")
        }
        return responseType.cast(answer)
    }
}
