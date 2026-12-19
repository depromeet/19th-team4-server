package com.moun.app.api.saju.analysis.service

/**
 * 결과 문장에서 회원을 부르는 말. 성을 뺀 한글 이름 + "님", 이름으로 만들 수 없으면 "당신"이다.
 *
 * 엔진 문장의 `{form_of_address}` 자리표는 저장한 원본에 채우지 않고 응답을 만들 때 채운다.
 * 이름이 결과 JSON에 들어가지 않고, 부르는 규칙이 바뀌어도 다시 저장하지 않아도 된다.
 */
object FormOfAddress {
    const val PLACEHOLDER = "{form_of_address}"

    fun of(name: String): String {
        if (name.any { it in '가'..'힣' } && name.contains(' ')) return "${name.substringAfter(' ')}님"
        if (name.all { it in '가'..'힣' } && name.length >= 2) {
            val surnameLength = if (name.length >= 3 && name.take(2) in COMPOUND_SURNAMES) 2 else 1
            return "${name.drop(surnameLength)}님"
        }
        return DEFAULT
    }

    /** 자리표를 채운다. null은 초고 문장이라 그대로 null이다 */
    fun fill(text: String?, address: String): String? = text?.replace(PLACEHOLDER, address)

    private const val DEFAULT = "당신"
    private val COMPOUND_SURNAMES = setOf("남궁", "독고", "동방", "망절", "사공", "서문", "선우", "소봉", "어금", "장곡", "제갈", "황목", "황보")
}
