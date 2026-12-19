package com.moun.app.api.saju.analysis.service

/**
 * 결과 화면 글 칸을 채우는 공통 규칙.
 *
 * 원격 웹은 본문 글의 줄바꿈을 그리지 않아, 엔진 문장 여럿이 한 칸에 들어가면 [paragraph]로 한 문단을 만든다.
 */
object ScreenText {
    /** 글 칸을 정하지 못했다는 표시(U+2013) */
    const val PLACEHOLDER = "–"

    private val SENTENCE_ENDINGS = setOf('요', '다', '죠', '까', '네')
    private val TERMINATORS = setOf('.', '!', '?')
    private const val NAME_VALUE_SEPARATOR = '·'

    /**
     * 줄 여럿을 한 문단으로 잇는다.
     *
     * 1. 보류 표시만 있는 줄과 빈 줄은 뺀다. 남는 줄이 없으면 보류 표시 하나다.
     * 2. 요, 다, 죠, 까, 네로 끝나거나 이름과 값을 가운뎃점으로 가른 줄은 문장이라 끝에 마침표가 없으면 붙인다.
     * 3. 그 밖의 줄은 항목이다. 이웃한 항목끼리는 쉼표로 잇고 마지막 항목 뒤에 마침표를 둔다.
     * 4. 줄과 줄 사이는 띄어쓰기 하나로 잇는다.
     */
    fun paragraph(lines: List<String?>): String {
        val kept = lines.mapNotNull { it?.trim() }.filter { it.isNotEmpty() && it != PLACEHOLDER }
        if (kept.isEmpty()) return PLACEHOLDER

        val parts = mutableListOf<String>()
        val items = mutableListOf<String>()
        fun flushItems() {
            if (items.isEmpty()) return
            parts += items.joinToString(", ") + "."
            items.clear()
        }
        kept.forEach { line ->
            if (isSentence(line)) {
                flushItems()
                parts += if (line.last() in TERMINATORS) line else "$line."
            } else {
                items += line
            }
        }
        flushItems()
        return parts.joinToString(" ")
    }

    /** 여러 줄 가운데 첫 줄. 한 문장 안의 줄바꿈도 첫 줄만 쓴다 */
    fun firstLine(lines: List<String?>): String? =
        lines.firstNotNullOfOrNull { it?.lineSequence()?.firstOrNull()?.trim()?.takeIf(String::isNotEmpty) }

    /** 배열 칸은 계약의 길이를 지키고 빈 자리를 보류 표시로 채운다 */
    fun fixed(values: List<String?>, size: Int): List<String> =
        List(size) { i -> values.filterNotNull().filter { it.isNotBlank() }.getOrNull(i) ?: PLACEHOLDER }

    private fun isSentence(line: String): Boolean {
        val last = line.trimEnd { it in TERMINATORS }.lastOrNull() ?: return true
        return line.last() in TERMINATORS || last in SENTENCE_ENDINGS || NAME_VALUE_SEPARATOR in line
    }
}
