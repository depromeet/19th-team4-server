package com.moun.app.domain.saju.calendar

import java.time.LocalDate

/**
 * 한국 음력(한국천문연구원 기준)을 양력으로 바꾼다. 사주 계산은 양력 날짜를 받으므로 음력 생일은 계산 전에 바꾼다.
 *
 * 중국 음력과는 날짜가 다를 때가 있어 중국 음력 라이브러리는 쓰지 않는다.
 * 데이터는 표로 내장해서 외부 호출 없이 계산하고, 상태가 없어 여러 요청이 동시에 불러도 된다.
 */
object KoreanLunarCalendar {

    const val MIN_YEAR = 1900
    const val MAX_YEAR = 2049

    /** 음력 1900년 1월 1일 */
    private val BASE_SOLAR_DATE: LocalDate = LocalDate.of(1900, 1, 31)

    /**
     * 양력으로 바꾼다.
     *
     * @throws IllegalArgumentException 지원 범위([MIN_YEAR]~[MAX_YEAR]) 밖이거나 없는 날짜(작은달의 30일, 그해에 없는 윤달)
     */
    fun toSolar(date: LunarDate): LocalDate {
        require(date.year in MIN_YEAR..MAX_YEAR) { "지원하지 않는 음력 연도입니다: ${date.year} ($MIN_YEAR~$MAX_YEAR)" }
        val year = LunarYear.of(date.year)
        require(!date.leapMonth || year.leapMonth == date.month) { "그해에 없는 윤달입니다: $date" }
        require(date.day <= year.daysOf(date.month, date.leapMonth)) { "없는 날짜입니다: $date" }

        val daysBeforeYear = (MIN_YEAR until date.year).sumOf { LunarYear.of(it).totalDays }
        return BASE_SOLAR_DATE.plusDays((daysBeforeYear + year.daysBefore(date.month, date.leapMonth) + date.day - 1).toLong())
    }

    /** 그해에 윤달이 있으면 몇 월 다음에 오는지. 없으면 null */
    fun leapMonthOf(year: Int): Int? {
        require(year in MIN_YEAR..MAX_YEAR) { "지원하지 않는 음력 연도입니다: $year ($MIN_YEAR~$MAX_YEAR)" }
        return LunarYear.of(year).leapMonth
    }

    /**
     * 음력 한 해. 한 해의 데이터는 정수 하나에 담겨 있다.
     * - 0~11비트: 1월~12월이 큰달(30일)이면 1. 1월이 11번 비트다
     * - 12~15비트: 윤달이 오는 달(0이면 윤달 없음)
     * - 16비트: 윤달이 큰달이면 1
     * - 17~25비트: 그해의 날 수
     */
    private class LunarYear(private val data: Long) {
        val totalDays: Int get() = ((data shr 17) and 0x1FF).toInt()

        val leapMonth: Int? get() = ((data shr 12) and 0xF).toInt().takeIf { it != 0 }

        fun daysOf(month: Int, leap: Boolean): Int {
            val big = if (leap) (data shr 16) and 1 else (data shr (12 - month)) and 1
            return if (big == 1L) 30 else 29
        }

        /** 그해 1월 1일부터 그 달 1일 전까지의 날 수. 윤달은 같은 숫자의 평달 다음에 온다 */
        fun daysBefore(month: Int, leap: Boolean): Int {
            var days = (1 until month).sumOf { daysOf(it, false) }
            val leapMonth = leapMonth
            if (leapMonth != null && leapMonth < month) days += daysOf(leapMonth, true)
            if (leap) days += daysOf(month, false)
            return days
        }

        companion object {
            fun of(year: Int) = LunarYear(KoreanLunarTable.DATA[year - MIN_YEAR])
        }
    }
}
