package com.moun.app.domain.saju.calculation.ganji

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PillarTest {

    @Test
    fun `60갑자는 갑자에서 시작해 계해로 끝나고 겹치지 않는다`() {
        val all = (0 until 60).map(Pillar::ofSexagenary)

        assertEquals("갑자", all.first().toString())
        assertEquals("을축", all[1].toString())
        assertEquals("갑술", all[10].toString())
        assertEquals("계해", all.last().toString())
        assertEquals(60, all.toSet().size)
        assertTrue(all.all { it.isSexagenary })
    }

    @Test
    fun `순번과 기둥은 서로 바꿀 수 있다`() {
        (0 until 60).forEach { assertEquals(it, Pillar.ofSexagenary(it).sexagenaryIndex) }
        assertEquals(Pillar.ofSexagenary(0), Pillar.ofSexagenary(60))
        assertEquals(Pillar.ofSexagenary(59), Pillar.ofSexagenary(-1))
    }

    @Test
    fun `음양이 다른 천간과 지지는 60갑자에 없다`() {
        val pillar = Pillar.parse("갑축")

        assertFalse(pillar.isSexagenary)
        assertThrows<IllegalStateException> { pillar.sexagenaryIndex }
    }

    @Test
    fun `두 글자 한글로 기둥을 읽는다`() {
        assertEquals(Pillar(HeavenlyStem.GYEONG, EarthlyBranch.SIN), Pillar.parse("경신"))
        assertThrows<IllegalArgumentException> { Pillar.parse("갑") }
        assertThrows<IllegalArgumentException> { Pillar.parse("갑가") }
    }
}
