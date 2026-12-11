package com.moun.app.domain.saju.input

import org.junit.jupiter.api.Test
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SajuInputSnapshotTest {

    @Test
    fun `스냅샷으로 바꿨다가 되돌려도 같은 입력이다`() {
        listOf(
            SajuInput("김하늘", Gender.FEMALE, BirthDate(2001, 1, 18), CalendarType.SOLAR, false, LocalTime.of(21, 5)),
            // 음력에만 있는 2월 30일, 윤달, 시간 모름
            SajuInput("이바다", Gender.MALE, BirthDate(2023, 2, 30), CalendarType.LUNAR, false, null),
            SajuInput("박구름", Gender.MALE, BirthDate(2023, 2, 1), CalendarType.LUNAR, true, LocalTime.of(0, 0)),
        ).forEach { assertEquals(it, SajuInputSnapshot.of(it).toInput()) }
    }

    @Test
    fun `날짜와 시각은 문자열로 저장한다`() {
        val snapshot = SajuInputSnapshot.of(
            SajuInput("김하늘", Gender.FEMALE, BirthDate(2001, 1, 8), CalendarType.SOLAR, false, LocalTime.of(9, 5)),
        )

        assertEquals("2001-01-08", snapshot.birthDate)
        assertEquals("09:05", snapshot.birthTime)
    }

    @Test
    fun `로그에 이름과 생년월일이 남지 않는다`() {
        val text = SajuInputSnapshot("김하늘", Gender.FEMALE, "2001-01-18", CalendarType.SOLAR, false, null).toString()

        assertFalse("김하늘" in text)
        assertFalse("2001" in text)
    }
}
