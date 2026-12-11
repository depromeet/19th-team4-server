package com.moun.app.domain.common.time

import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 서비스의 하루를 계산한다. 하루는 한국 시간 달력의 하루(00:00:00~23:59:59)이고, 하루의 날짜는 그 달력 날짜다.
 *
 * 오늘의 운세, 오늘의 개운법, 돌의 날짜처럼 "오늘이 며칠인가"가 필요한 곳은 모두 이 클래스를 쓴다.
 * 알림 시각(오전 9시, 오후 9시)은 하루가 바뀌는 시각과 상관없다.
 *
 * 시간대는 [clock]의 시간대가 아니라 [ZONE]으로 고정한다. `Clock` 설정이 바뀌어도 날짜가 어긋나지 않는다.
 */
@Component
class BusinessDay(
    private val clock: Clock,
) {
    /** 지금이 속한 날짜 */
    fun today(): LocalDate = dateOf(clock.instant())

    /** [instant]가 속한 날짜 */
    fun dateOf(instant: Instant): LocalDate = instant.atZone(ZONE).toLocalDate()

    companion object {
        val ZONE: ZoneId = ZoneId.of("Asia/Seoul")
    }
}
