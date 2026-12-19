package com.moun.app.api.fortune.writer

import com.moun.app.api.fortune.generatedtext.GeneratedTextChecker
import com.moun.app.api.fortune.generatedtext.ProhibitedTermPolicyProvider
import com.moun.app.infra.ai.LlmClient

/** 앱과 같은 금지어 목록과 지시문을 쓰는 글쓰기. LLM만 갈아 끼운다 */
internal fun dailyFortuneWriter(llm: LlmClient): DailyFortuneWriter {
    val prohibitedTerms = ProhibitedTermPolicyProvider { DailyFortuneProhibitedTerms.POLICY }
    return DailyFortuneWriter(llm, DailyFortunePrompt(prohibitedTerms), GeneratedTextChecker(prohibitedTerms))
}

/** 네 조각이 모두 글 검사를 지나는 답 */
internal val GOOD_DRAFT = DailyFortuneDraft(
    "한 가지 일에 오래 머무는 날",
    "오늘은 한 가지 일을 골라 오래 붙잡아 보세요. 알림을 잠시 꺼 두고 한 시간씩 끊어 가는 편이 수월해요.",
    "깊이 몰입해 끝내기",
    "약속을 한꺼번에 몰아 잡기",
)
