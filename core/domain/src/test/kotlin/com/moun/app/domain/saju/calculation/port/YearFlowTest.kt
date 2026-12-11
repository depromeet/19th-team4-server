package com.moun.app.domain.saju.calculation.port

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals

class YearFlowTest {

    private val scores = listOf(40, 45, 50, 55, 65, 90, 60, 55, 50, 30, 45, 50)

    @Test
    fun `가장 좋은 달과 가장 낮은 달을 월별 점수에서 구한다`() {
        val flow = YearFlow(2027, 82, scores)

        assertEquals(6, flow.bestMonth)
        assertEquals(10, flow.lowestMonth)
    }

    @Test
    fun `점수가 같으면 앞 달을 고른다`() {
        val flow = YearFlow(2027, 50, List(12) { 50 })

        assertEquals(1, flow.bestMonth)
        assertEquals(1, flow.lowestMonth)
    }

    @Test
    fun `월별 점수는 12개이고 0~100이어야 한다`() {
        assertThrows<IllegalArgumentException> { YearFlow(2027, 82, scores.take(11)) }
        assertThrows<IllegalArgumentException> { YearFlow(2027, 82, scores.dropLast(1) + 101) }
        assertThrows<IllegalArgumentException> { YearFlow(2027, 101, scores) }
    }
}
