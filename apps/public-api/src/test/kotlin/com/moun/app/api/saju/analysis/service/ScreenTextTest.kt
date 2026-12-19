package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.service.ScreenText.PLACEHOLDER
import com.moun.app.api.saju.analysis.service.ScreenText.paragraph
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class ScreenTextTest {

    @Test
    fun `문장은 마침표를 붙여 띄어쓰기 하나로 잇는다`() {
        assertEquals(
            "어려운 일이 닥쳐도 주눅 들지 않아요. 먼저 의견을 말해요.",
            paragraph(listOf("어려운 일이 닥쳐도 주눅 들지 않아요", "먼저 의견을 말해요.")),
        )
    }

    @Test
    fun `요 다 죠 까 네로 끝나거나 가운뎃점이 있는 줄은 문장이다`() {
        assertEquals("좋았다. 버거웠죠. 그랬을까. 그렇네. 색 · 검은색.", paragraph(listOf("좋았다", "버거웠죠", "그랬을까", "그렇네", "색 · 검은색")))
    }

    @Test
    fun `이웃한 항목은 쉼표로 잇고 마지막 항목 뒤에 마침표를 둔다`() {
        assertEquals(
            "막혀 있던 → 여전히 더딘, 말이 날카롭던 → 미루기만 하는. 일이 가장 활발한 달이 5월에서 3월로 바뀌어요.",
            paragraph(listOf("막혀 있던 → 여전히 더딘", "말이 날카롭던 → 미루기만 하는", "일이 가장 활발한 달이 5월에서 3월로 바뀌어요")),
        )
        assertEquals("가볍게 걷기. 쉬어 가요. 물 마시기, 일찍 자기.", paragraph(listOf("가볍게 걷기", "쉬어 가요", "물 마시기", "일찍 자기")))
    }

    @Test
    fun `보류 표시와 빈 줄은 빼고 남는 줄이 없으면 보류 표시다`() {
        assertEquals("남은 문장이에요.", paragraph(listOf(PLACEHOLDER, null, " ", "남은 문장이에요")))
        assertEquals(PLACEHOLDER, paragraph(listOf(PLACEHOLDER, null, "")))
        assertEquals(PLACEHOLDER, paragraph(emptyList()))
    }

    @Test
    fun `이미 끝맺은 문장에는 마침표를 더하지 않는다`() {
        assertEquals("정말요? 좋아요!", paragraph(listOf("정말요?", "좋아요!")))
    }

    @Test
    fun `배열 칸은 길이를 지키고 빈 자리를 보류 표시로 채운다`() {
        assertEquals(listOf("하나", PLACEHOLDER, PLACEHOLDER), ScreenText.fixed(listOf("하나", null), 3))
        assertEquals(listOf("하나", "둘"), ScreenText.fixed(listOf("하나", "둘", "셋"), 2))
    }
}
