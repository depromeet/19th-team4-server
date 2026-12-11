package com.moun.app.domain.saju.input

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals

class BirthDateTest {

    @Test
    fun `yyyy-MM-dd를 읽고 같은 형식으로 쓴다`() {
        val date = BirthDate.parse("2001-01-18")

        assertEquals(BirthDate(2001, 1, 18), date)
        assertEquals("2001-01-18", date.toString())
    }

    @Test
    fun `형식이 다르거나 월과 일이 범위를 넘으면 거절한다`() {
        listOf("2001.01.18", "2001-1-18", "20010118", "2001-13-01", "2001-01-32", "2001-00-10").forEach {
            assertThrows<IllegalArgumentException>(it) { BirthDate.parse(it) }
        }
    }
}
