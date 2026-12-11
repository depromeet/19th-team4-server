package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * 출생 시각을 일주·시주를 정하는 기준 시각으로 바꾸고, 자시(子時)를 어느 날로 볼지 정한다.
 *
 * 기준 시각은 동경 127.5도(UTC+8:30)의 시각이다. 시계 시각을 `Asia/Seoul` 시간대 이력으로 순간(UTC)으로 바꾼 뒤
 * 8시간 30분을 더한다. 이력에 서머타임과 옛 표준시(UTC+8:30 시기)가 들어 있어 따로 보정하지 않아도 저절로 빠진다.
 * 보통 시기(UTC+9)에는 시계보다 30분 이르므로 시계 기준 자시가 23:30~01:30이 된다.
 *
 * 기준 시각으로 23시부터 다음 날이 시작된 것으로 본다(23시 환일). 이때 일주는 다음 날의 일주이고,
 * 시주는 다음 날 일간으로 정한 자시다.
 */
object JasiRule {
    /** 출생 시각(시계)의 시간대 */
    val CLOCK_ZONE: ZoneId = ZoneId.of("Asia/Seoul")

    /** 일주·시주를 정하는 기준 시각의 오프셋(동경 127.5도) */
    val REFERENCE_OFFSET: ZoneOffset = ZoneOffset.ofHoursMinutes(8, 30)

    /** 기준 시각으로 이 시(時)부터 다음 날로 본다 */
    private const val NEXT_DAY_HOUR = 23

    /**
     * 시계 시각이 가리키는 순간(UTC).
     *
     * 서머타임이 시작되는 날의 빈 시각과 끝나는 날의 두 번 있는 시각은 해석이 둘이라 둘 다 돌려준다(이른 순).
     */
    fun instantsOf(date: LocalDate, time: LocalTime): List<Instant> {
        val clock = LocalDateTime.of(date, time)
        val rules = CLOCK_ZONE.rules
        val offsets = rules.getValidOffsets(clock).ifEmpty {
            val transition = rules.getTransition(clock)
            listOf(transition.offsetBefore, transition.offsetAfter)
        }
        return offsets.map { clock.toInstant(it) }.distinct().sorted()
    }

    /** 순간의 기준 시각 */
    fun referenceTime(instant: Instant): LocalDateTime = LocalDateTime.ofInstant(instant, REFERENCE_OFFSET)

    /** 출생 시각의 기준 시각(이른 순). 시각을 모르면 비어 있다. 해석이 둘이면 둘 다다 */
    fun referenceTimes(input: BirthInput): List<LocalDateTime> {
        val time = input.birthTime ?: return emptyList()
        return instantsOf(input.solarDate, time).map(::referenceTime)
    }

    /** 기준 시각이 속한 일주의 날짜 */
    fun dayOf(reference: LocalDateTime): LocalDate =
        if (reference.hour >= NEXT_DAY_HOUR) reference.toLocalDate().plusDays(1) else reference.toLocalDate()

    /** 기준 시각의 시지. 자시는 기준 시각 23:00~01:00이다 */
    fun hourBranch(reference: LocalDateTime): EarthlyBranch =
        EarthlyBranch.of((reference.hour * 60 + reference.minute + 60) / 120)

    /** 일주를 구할 날짜. 시각을 모르면 입력한 날짜 그대로다. 해석이 둘이면 이른 쪽이다 */
    fun dayOf(input: BirthInput): LocalDate =
        referenceTimes(input).firstOrNull()?.let(::dayOf) ?: input.solarDate
}
