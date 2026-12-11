package com.moun.app.domain.saju.input

import java.time.LocalTime

/**
 * [SajuInput]을 JSON으로 저장하는 모양.
 *
 * [SajuInput]은 만들 때 날짜를 검사하고 음력을 변환한다. 저장한 값을 읽을 때마다 그 검사가 돌면
 * 검사 규칙이 바뀐 뒤 예전 분석을 읽지 못할 수 있어, 저장은 검사 없는 단순한 값으로 한다.
 *
 * @property birthDate `yyyy-MM-dd`
 * @property birthTime `HH:mm`. 모르면 null
 */
data class SajuInputSnapshot(
    val name: String,
    val gender: Gender,
    val birthDate: String,
    val calendarType: CalendarType,
    val leapMonth: Boolean,
    val birthTime: String?,
) {
    fun toInput(): SajuInput = SajuInput(
        name = name,
        gender = gender,
        birthDate = BirthDate.parse(birthDate),
        calendarType = calendarType,
        leapMonth = leapMonth,
        birthTime = birthTime?.let(LocalTime::parse),
    )

    // 이름과 생년월일이 로그에 남지 않게 한다
    override fun toString(): String = "SajuInputSnapshot(calendarType=$calendarType, hasBirthTime=${birthTime != null})"

    companion object {
        fun of(input: SajuInput): SajuInputSnapshot = SajuInputSnapshot(
            name = input.name,
            gender = input.gender,
            birthDate = input.birthDate.toString(),
            calendarType = input.calendarType,
            leapMonth = input.leapMonth,
            birthTime = input.birthTime?.let { "%02d:%02d".format(it.hour, it.minute) },
        )
    }
}
