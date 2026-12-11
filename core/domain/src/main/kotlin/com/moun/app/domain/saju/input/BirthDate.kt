package com.moun.app.domain.saju.input

import java.time.LocalDate

/**
 * 입력받은 생년월일. 음력에는 양력에 없는 날짜(예: 2월 30일)가 있어서 [LocalDate]가 아니라 연, 월, 일로 둔다.
 * 실제로 있는 날짜인지는 양력·음력을 알아야 판단할 수 있어 [SajuInput]이 검사한다.
 */
data class BirthDate(
    val year: Int,
    val month: Int,
    val day: Int,
) {
    init {
        require(month in 1..12) { "월은 1~12입니다: $month" }
        require(day in 1..31) { "일은 1~31입니다: $day" }
    }

    /** `yyyy-MM-dd` */
    override fun toString(): String = "%04d-%02d-%02d".format(year, month, day)

    companion object {
        private val FORMAT = Regex("""(\d{4})-(\d{2})-(\d{2})""")

        /** `yyyy-MM-dd`를 읽는다. 형식이 다르면 [IllegalArgumentException] */
        fun parse(text: String): BirthDate {
            val (year, month, day) = requireNotNull(FORMAT.matchEntire(text)) { "생년월일은 yyyy-MM-dd 형식입니다" }.destructured
            return BirthDate(year.toInt(), month.toInt(), day.toInt())
        }
    }
}
