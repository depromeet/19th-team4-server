package com.moun.app.domain.saju.calendar

/**
 * 한국 음력 날짜.
 *
 * @property leapMonth 윤달이면 true. 예: 2023년 윤2월은 `LunarDate(2023, 2, d, leapMonth = true)`
 */
data class LunarDate(
    val year: Int,
    val month: Int,
    val day: Int,
    val leapMonth: Boolean = false,
) {
    init {
        require(month in 1..12) { "음력 월은 1~12입니다: $month" }
        require(day in 1..30) { "음력 일은 1~30입니다: $day" }
    }

    override fun toString(): String = "음력 $year-$month-$day" + if (leapMonth) "(윤달)" else ""
}
