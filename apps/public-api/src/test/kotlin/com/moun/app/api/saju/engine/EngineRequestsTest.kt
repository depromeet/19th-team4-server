package com.moun.app.api.saju.engine

import com.moun.app.client.sajuontology.EngineCalendar
import com.moun.app.client.sajuontology.EngineSex
import com.moun.app.domain.saju.input.BirthDate
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInput
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EngineRequestsTest {

    @Test
    fun `음력은 양력으로 바꾸지 않고 입력한 날짜와 윤달을 그대로 보낸다`() {
        val input = SajuInput("김하늘", Gender.MALE, BirthDate(1936, 3, 5), CalendarType.LUNAR, true, LocalTime.of(19, 55))

        val request = EngineRequests.report(input, 2027, ConcernCategory.STUDY)

        assertEquals("1936-03-05", request.birth.date)
        assertEquals(EngineCalendar.LUNAR, request.birth.calendar)
        assertTrue(request.birth.leapMonth)
        assertEquals(LocalTime.of(19, 55), request.birth.time)
        assertEquals(EngineSex.MALE, request.birth.sex)
        assertEquals(2027, request.year)
        assertEquals("study", request.concernField)
    }

    @Test
    fun `오늘은 날짜와 분야를 보내고 시각을 모르면 비워 둔다`() {
        val input = SajuInput("김하늘", Gender.FEMALE, BirthDate(2011, 3, 24), CalendarType.SOLAR, false, null)

        val request = EngineRequests.today(input, LocalDate.of(2027, 3, 5), ConcernCategory.LOVE)

        assertEquals(LocalDate.of(2027, 3, 5), request.date)
        assertEquals("love", request.concernField)
        assertNull(request.birth.time)
        assertEquals(EngineSex.FEMALE, request.birth.sex)
        assertEquals(EngineCalendar.SOLAR, request.birth.calendar)
    }

    @Test
    fun `요청 ID는 호출마다 새로 만들고 이름은 요청에 들어가지 않는다`() {
        val input = SajuInput("김하늘", Gender.FEMALE, BirthDate(2011, 3, 24), CalendarType.SOLAR, false, null)

        val first = EngineRequests.today(input, LocalDate.of(2027, 3, 5), ConcernCategory.LOVE)
        val second = EngineRequests.today(input, LocalDate.of(2027, 3, 5), ConcernCategory.LOVE)

        assertNotEquals(first.requestId, second.requestId)
        assertFalse("김하늘" in first.toString())
        assertFalse("2011" in first.birth.toString())
    }
}
