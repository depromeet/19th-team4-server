package com.moun.app.api.fortune.generatedtext

/**
 * 조각 하나의 길이, 문장 수, 받는 말. 길이는 앞뒤 공백을 걷어 낸 글의 글자 수이고 가운데 공백도 센다.
 * 빈 글, 길이, 글자, 문장 수, 꼭 들어갈 낱말 검사는 [checksProhibitedTerms]와 상관없이 그대로 한다.
 *
 * @property checksProhibitedTerms 금지어를 검사한다. 끄면 금지어를 보지 않고 걸린 낱말도 세지 않는다
 * @property maxSentences 받는 최대 문장 수. null이면 문장 수를 보지 않는다
 */
data class GeneratedTextRule(
    val minLength: Int,
    val maxLength: Int,
    val checksProhibitedTerms: Boolean = true,
    val maxSentences: Int? = null,
) {
    init {
        require(minLength in 1..maxLength) { "길이 범위가 잘못됐습니다: $minLength–$maxLength" }
        require(maxSentences == null || maxSentences >= 1) { "최대 문장 수는 1 이상이어야 합니다: $maxSentences" }
    }
}

/**
 * 글 검사에서 떨어진 결과. 글은 담지 않고 까닭과 잰 값만 담는다.
 *
 * @property countedLength 길이 검사가 세는 글자 수
 * @property prohibitedTerms 걸린 금지어. 목록에 있는 낱말만 담는다
 * @property missingTerms 꼭 들어갈 낱말 가운데 글에 없는 것
 */
data class GeneratedTextRejection(
    val reason: Reason,
    val countedLength: Int,
    val prohibitedTerms: List<String> = emptyList(),
    val missingTerms: List<String> = emptyList(),
) {
    /** 떨어진 까닭. 위에서부터 차례로 보고 처음 걸린 까닭 하나만 준다 */
    enum class Reason {
        EMPTY,
        LENGTH,
        CHARACTER,
        SENTENCE_COUNT,
        MISSING_TERM,
        PROHIBITED_TERM,
    }
}

/**
 * LLM이 쓴 조각 하나를 검사한다.
 *
 * 검사기는 글을 자르거나 고쳐 쓰지 않는다. 앞뒤 공백만 걷어 내고 검사한다.
 * 금지어 목록은 검사할 때마다 [provider]에서 지금 목록을 받는다. [GeneratedTextRule.checksProhibitedTerms]를 끈 조각은 금지어를 보지 않는다.
 */
class GeneratedTextChecker(private val provider: ProhibitedTermPolicyProvider) {

    /**
     * 지나면 null, 떨어지면 까닭과 잰 값을 준다
     *
     * @param requiredTerms 글에 꼭 들어갈 낱말. 글자 그대로 찾고 하나라도 없으면 떨어진다
     */
    fun check(text: String, rule: GeneratedTextRule, requiredTerms: List<String> = emptyList()): GeneratedTextRejection? {
        val trimmed = text.trim()
        val countedLength = trimmed.codePointCount(0, trimmed.length)
        val prohibitedTerms = if (rule.checksProhibitedTerms) provider.current().findMatches(trimmed) else emptyList()
        val missingTerms = requiredTerms.filterNot { it in trimmed }
        val reason = when {
            trimmed.isEmpty() -> GeneratedTextRejection.Reason.EMPTY
            countedLength !in rule.minLength..rule.maxLength -> GeneratedTextRejection.Reason.LENGTH
            !trimmed.all(::isAllowed) -> GeneratedTextRejection.Reason.CHARACTER
            rule.maxSentences != null && sentenceCount(trimmed) > rule.maxSentences -> GeneratedTextRejection.Reason.SENTENCE_COUNT
            missingTerms.isNotEmpty() -> GeneratedTextRejection.Reason.MISSING_TERM
            prohibitedTerms.isNotEmpty() -> GeneratedTextRejection.Reason.PROHIBITED_TERM
            else -> return null
        }
        return GeneratedTextRejection(reason, countedLength, prohibitedTerms, missingTerms)
    }

    /** 마침표, 물음표, 느낌표 뒤에 공백이 오는 자리에서 나눈다. 「1.5」의 점과 말줄임표에서는 나누지 않는다 */
    private fun sentenceCount(text: String): Int = text.split(SENTENCE_BOUNDARY).size

    private fun isAllowed(character: Char): Boolean =
        character in HANGUL_SYLLABLES || character in DIGITS || character == ' ' || character in PUNCTUATION

    private companion object {
        val HANGUL_SYLLABLES = '가'..'힣'
        val DIGITS = '0'..'9'
        val SENTENCE_BOUNDARY = Regex("(?<=[.!?]) +")

        /** 쓸 수 있는 문장부호. 자리표에 쓰는 중괄호와 대괄호, 낫표는 들지 않는다 */
        val PUNCTUATION = setOf('.', ',', '!', '?', '·', '…', '~', '-', '–', ':', '%', '(', ')', '\'', '"', '‘', '’', '“', '”')
    }
}
