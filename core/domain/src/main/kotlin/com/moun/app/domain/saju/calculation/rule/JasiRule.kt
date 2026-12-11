package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/**
 * 출생 시각 보정과 자시(子時)를 어느 날로 볼지.
 *
 * 한국 표준시는 동경 135도 기준이라 서울의 실제 태양 시각보다 약 30분 빠르다. 그래서 출생 시각에서 30분을 빼고
 * 시진을 정한다. 시계 기준으로는 시진 경계가 30분씩 밀려 자시가 23:30~01:30, 축시가 01:30~03:30이 된다.
 *
 * 보정한 시각으로 23시(시계 23:30)부터 다음 날이 시작된 것으로 본다(23시 환일). 이때 일주는 다음 날의 일주이고,
 * 시주는 다음 날 일간으로 정한 자시다. `PillarValidator`는 이 날짜로 일주를 구해 시두법을 검사한다.
 *
 * 서머타임과 표준시가 바뀌었던 시기의 출생은 따로 보정하지 않는다.
 */
object JasiRule {
    /** 한국 표준시에서 빼는 시간 */
    val CORRECTION: Duration = Duration.ofMinutes(30)

    /** 이 시각(시계 기준)부터 다음 날로 본다. 보정한 시각으로는 23시다 */
    val NEXT_DAY_FROM: LocalTime = LocalTime.of(23, 0).plus(CORRECTION)

    /** 일주를 구할 날짜 */
    fun dayOf(input: BirthInput): LocalDate {
        val time = input.birthTime
        return if (time != null && time >= NEXT_DAY_FROM) input.solarDate.plusDays(1) else input.solarDate
    }
}
