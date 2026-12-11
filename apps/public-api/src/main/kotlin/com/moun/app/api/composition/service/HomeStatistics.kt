package com.moun.app.api.composition.service

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Both dates use the Seoul business calendar. The wish starts on day one. */
internal fun wishDayCount(startDate: LocalDate, today: LocalDate): Long =
    ChronoUnit.DAYS.between(startDate, today) + 1

/** Dates are receipt dates of mission stones across all wishes for one member. */
internal fun longestMissionStoneStreak(receivedDates: Iterable<LocalDate>): Int {
    var longest = 0
    var current = 0
    var previous: LocalDate? = null

    for (date in receivedDates.toSortedSet()) {
        current = if (previous != null && ChronoUnit.DAYS.between(previous, date) == 1L) {
            current + 1
        } else {
            1
        }
        longest = maxOf(longest, current)
        previous = date
    }
    return longest
}
