package com.moun.app.api.fortune.generatedtext

/**
 * 조각 하나의 길이. 길이는 앞뒤 공백을 걷어 낸 글의 글자 수이고 가운데 공백도 센다.
 */
data class GeneratedTextRule(
    val minLength: Int,
    val maxLength: Int,
) {
    init {
        require(minLength in 1..maxLength) { "길이 범위가 잘못됐습니다: $minLength–$maxLength" }
    }
}

/**
 * 글 검사에서 떨어진 결과. 글은 담지 않고 까닭과 잰 값만 담는다.
 *
 * @property countedLength 길이 검사가 세는 글자 수
 * @property prohibitedTerms 걸린 금지어. 목록에 있는 낱말만 담는다
 */
data class GeneratedTextRejection(
    val reason: Reason,
    val countedLength: Int,
    val prohibitedTerms: List<String> = emptyList(),
) {
    /** 떨어진 까닭. 위에서부터 차례로 보고 처음 걸린 까닭 하나만 준다 */
    enum class Reason {
        EMPTY,
        LENGTH,
        CHARACTER,
        PROHIBITED_TERM,
    }
}

/**
 * LLM이 쓴 조각 하나를 검사한다.
 *
 * 검사기는 글을 자르거나 고쳐 쓰지 않는다. 앞뒤 공백만 걷어 내고 검사한다.
 * 금지어 목록은 검사할 때마다 [provider]에서 지금 목록을 받는다.
 */
class GeneratedTextChecker(private val provider: ProhibitedTermPolicyProvider) {

    /** 지나면 null, 떨어지면 까닭과 잰 값을 준다 */
    fun check(text: String, rule: GeneratedTextRule): GeneratedTextRejection? {
        val trimmed = text.trim()
        val countedLength = trimmed.codePointCount(0, trimmed.length)
        val prohibitedTerms = provider.current().findMatches(trimmed)
        val reason = when {
            trimmed.isEmpty() -> GeneratedTextRejection.Reason.EMPTY
            countedLength !in rule.minLength..rule.maxLength -> GeneratedTextRejection.Reason.LENGTH
            !trimmed.all(::isAllowed) -> GeneratedTextRejection.Reason.CHARACTER
            prohibitedTerms.isNotEmpty() -> GeneratedTextRejection.Reason.PROHIBITED_TERM
            else -> return null
        }
        return GeneratedTextRejection(reason, countedLength, prohibitedTerms)
    }

    private fun isAllowed(character: Char): Boolean =
        character in HANGUL_SYLLABLES || character in DIGITS || character == ' ' || character in PUNCTUATION

    private companion object {
        val HANGUL_SYLLABLES = '가'..'힣'
        val DIGITS = '0'..'9'

        /** 쓸 수 있는 문장부호. 자리표에 쓰는 중괄호와 대괄호, 낫표는 들지 않는다 */
        val PUNCTUATION = setOf('.', ',', '!', '?', '·', '…', '~', '-', '–', ':', '%', '(', ')', '\'', '"', '‘', '’', '“', '”')
    }
}
