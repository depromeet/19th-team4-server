package com.moun.app.api.saju.engine

import com.moun.app.client.sajuontology.EngineBirth
import com.moun.app.client.sajuontology.EngineCalendar
import com.moun.app.client.sajuontology.EngineReportRequest
import com.moun.app.client.sajuontology.EngineSex
import com.moun.app.client.sajuontology.EngineTodayRequest
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInput
import java.time.LocalDate
import java.util.UUID

/**
 * 회원 입력을 엔진 요청으로 바꾸는 한 곳.
 *
 * - 이름, 회원 ID, 분석 요청 키는 보내지 않는다. 요청 ID는 호출마다 새로 만든다.
 * - 음력은 서버가 양력으로 바꾸지 않고 입력한 날짜와 윤달을 그대로 보낸다. 엔진이 음력을 직접 계산한다.
 */
object EngineRequests {

    fun report(input: SajuInput, targetYear: Int, concern: ConcernCategory): EngineReportRequest =
        EngineReportRequest(requestId(), targetYear, birth(input), concern.engineValue())

    fun today(input: SajuInput, date: LocalDate, concern: ConcernCategory): EngineTodayRequest =
        EngineTodayRequest(requestId(), date, birth(input), concern.engineValue())

    private fun birth(input: SajuInput): EngineBirth = EngineBirth(
        date = input.birthDate.toString(),
        time = input.birthTime,
        calendar = when (input.calendarType) {
            CalendarType.SOLAR -> EngineCalendar.SOLAR
            CalendarType.LUNAR -> EngineCalendar.LUNAR
        },
        leapMonth = input.leapMonth,
        sex = when (input.gender) {
            Gender.MALE -> EngineSex.MALE
            Gender.FEMALE -> EngineSex.FEMALE
        },
    )

    private fun ConcernCategory.engineValue(): String = name.lowercase()

    private fun requestId(): String = UUID.randomUUID().toString()
}
