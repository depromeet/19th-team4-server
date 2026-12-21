package com.moun.app.api.fortune.writer

import com.moun.app.api.fortune.generatedtext.GeneratedTextChecker
import com.moun.app.api.fortune.generatedtext.ProhibitedTermPolicyProvider
import com.moun.app.infra.ai.LlmClient

/** 앱과 같은 금지어 목록과 지시문을 쓰는 글쓰기. LLM만 갈아 끼운다 */
internal fun dailyFortuneWriter(llm: LlmClient): DailyFortuneWriter {
    val prohibitedTerms = ProhibitedTermPolicyProvider { DailyFortuneProhibitedTerms.POLICY }
    return DailyFortuneWriter(llm, DailyFortunePrompt(prohibitedTerms), GeneratedTextChecker(prohibitedTerms))
}

/** 다섯 조각이 모두 글 검사를 지나는 답. 근거 문장에 그날(계)의 이름과 비유, 호칭 자리표가 있다 */
internal val GOOD_DRAFT = DailyFortuneDraft(
    "한 가지 일에 오래 머무는 날",
    "비와 이슬을 닮은 계수의 날이에요. {form_of_address}에게 잘 맞아서 한 가지 일에 오래 머물기 좋아요.",
    "알림을 잠시 꺼 두고 한 시간씩 끊어 일해 보세요.",
    "깊이 몰입해 끝내기",
    "약속을 한꺼번에 몰아 잡기",
)
