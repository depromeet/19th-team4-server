package com.moun.app.client.sajuontology

import java.time.LocalDate
import java.time.LocalTime

/**
 * 사주 엔진(온톨로지)을 부른다. 사주 도메인을 모르고 엔진 계약만 안다.
 *
 * 실패는 모두 [com.moun.app.client.sajuontology.error.EngineException]의 하위 예외다.
 * 같은 요청은 같은 결과를 내는 순수 계산이라 다시 불러도 안전하다.
 */
interface SajuEngineClient {
    /** 오늘(`saju.today@1`) */
    fun today(request: EngineTodayRequest): EngineToday

    /** 결과 리포트(`saju.report@2`) */
    fun report(request: EngineReportRequest): EngineReport
}

/**
 * @property requestId 엔진 로그와 맞춰 볼 요청 ID. 회원 ID나 분석 요청 키를 넣지 않는다
 * @property date 서비스 기준 날짜(한국 시간)
 * @property concernField 고민 분야 엔진 값(예: `career`)
 */
data class EngineTodayRequest(
    val requestId: String,
    val date: LocalDate,
    val birth: EngineBirth,
    val concernField: String,
)

/**
 * @property year 볼 해
 * @property concernField 고민 분야 엔진 값(예: `career`)
 */
data class EngineReportRequest(
    val requestId: String,
    val year: Int,
    val birth: EngineBirth,
    val concernField: String,
)

/**
 * 출생 정보. 생년월일은 로그에 남기지 않는다.
 *
 * @property date 입력한 달력의 날짜(`yyyy-MM-dd`). 음력이면 음력 날짜 그대로다. 음력은 30일이 있어 날짜 타입으로 두지 않는다
 * @property time 태어난 시각. 모르면 null
 * @property leapMonth 음력 윤달인지. 양력이면 보내지 않는다
 */
data class EngineBirth(
    val date: String,
    val time: LocalTime?,
    val calendar: EngineCalendar,
    val leapMonth: Boolean,
    val sex: EngineSex,
) {
    override fun toString(): String = "EngineBirth(calendar=$calendar, timeKnown=${time != null})"
}

enum class EngineCalendar { SOLAR, LUNAR }

enum class EngineSex { MALE, FEMALE }
