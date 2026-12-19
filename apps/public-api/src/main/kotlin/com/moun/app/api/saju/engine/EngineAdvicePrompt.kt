package com.moun.app.api.saju.engine

import com.moun.app.client.sajuontology.EngineToday

/**
 * 엔진 재료로 오늘의 조언을 쓰는 프롬프트.
 *
 * 엔진은 긴 글을 주지 않고 LLM에 넘겨도 되는 재료(`materials`)만 준다. 재료에는 출생값, 이름, 명식 전체, 소원이 없고
 * 프롬프트에도 재료만 넣는다. 엔진이 정한 값(한 줄 운세, 행운 색·방향, 지니면 좋은 것)은 LLM이 다시 만들지 않는다.
 */
object EngineAdvicePrompt {
    const val PURPOSE = "saju.daily.advice"

    val SYSTEM = """
        사주 엔진이 준 오늘의 재료로 하루 조언을 쓴다.
        재료는 주제(id)마다 작용(effect), 쉬운 뜻(plain_meaning), 까닭(reasons), 써 둔 문장(sentence)이다.
        재료에 없는 사주 판단을 새로 만들지 않는다. 써 둔 문장과 어긋나는 말을 쓰지 않는다.
        adviceTitle(조언 제목), adviceBody(조언 본문), goodPoint(좋은 점), cautionPoint(조심할 점)를 한국어로 쓴다.
        adviceBody는 1000자 이내, 다른 문장은 각각 255자 이내다. 모든 필드를 채운다.
        미래를 단정하거나 건강·재물의 결과를 장담하지 않고, 일상에서 실천할 수 있는 조언을 쓴다.
        사람을 부르는 말과 {form_of_address} 같은 자리표를 쓰지 않는다.
    """.trimIndent()

    fun user(materials: List<EngineToday.Material>): String = materials.joinToString("\n") { material ->
        listOfNotNull(
            "- ${material.id}",
            material.effect?.let { "작용: $it" },
            material.plainMeaning?.let { "뜻: $it" },
            material.reasons.takeIf { it.isNotEmpty() }?.let { "까닭: ${it.joinToString(" / ")}" },
            material.sentence?.let { "써 둔 문장: $it" },
        ).joinToString(", ")
    }
}

data class EngineAdviceAnswer(
    val adviceTitle: String,
    val adviceBody: String,
    val goodPoint: String,
    val cautionPoint: String,
) {
    fun trimmed(): EngineAdvice = EngineAdvice(adviceTitle.trim(), adviceBody.trim(), goodPoint.trim(), cautionPoint.trim())
}

/** LLM이 엔진 재료로 쓴 조언 */
data class EngineAdvice(
    val adviceTitle: String,
    val adviceBody: String,
    val goodPoint: String,
    val cautionPoint: String,
) {
    fun isValid(): Boolean =
        adviceBody.isNotBlank() && adviceBody.length <= MAX_ADVICE_LENGTH &&
            listOf(adviceTitle, goodPoint, cautionPoint).all { it.isNotBlank() && it.length <= MAX_SHORT_TEXT_LENGTH }

    private companion object {
        // 저장 칸(daily_fortune)의 길이와 같다
        const val MAX_ADVICE_LENGTH = 1000
        const val MAX_SHORT_TEXT_LENGTH = 255
    }
}
