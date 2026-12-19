package com.moun.app.api.fortune.generatedtext

/**
 * 금지어 목록의 갈래 하나.
 *
 * @property alternatives 이 갈래의 낱말 대신 쓸 말. 지시문에 갈래와 함께 싣는다. 검사에는 쓰지 않는다
 */
data class ProhibitedTermCategory(
    val id: String,
    val terms: List<String>,
    val alternatives: List<String> = emptyList(),
)

/**
 * 금지어 목록 전체. 검사기는 [findMatches]로 글을 보고, 지시문은 갈래와 대신 쓸 말을 싣는다.
 */
data class ProhibitedTermPolicy(val categories: List<ProhibitedTermCategory>) {
    /** 글에 든 금지어를 목록의 차례로 준다. 글자 그대로 찾고, 여러 갈래에 있는 낱말은 한 번만 준다 */
    fun findMatches(text: String): List<String> = categories.flatMap { it.terms }.distinct().filter { it in text }
}
