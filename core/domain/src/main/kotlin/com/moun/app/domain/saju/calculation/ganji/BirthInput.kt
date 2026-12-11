package com.moun.app.domain.saju.calculation.ganji

import java.time.LocalDate
import java.time.LocalTime

/**
 * 사주 계산에 넣는 출생 정보. 날짜는 양력이다. 음력 생일은 계산기에 넣기 전에 양력으로 바꾼다.
 *
 * @property birthTime 출생 시각(한국 시간). 모르면 null이고, 이때는 시주를 구하지 않는다.
 */
data class BirthInput(
    val solarDate: LocalDate,
    val birthTime: LocalTime?,
)
