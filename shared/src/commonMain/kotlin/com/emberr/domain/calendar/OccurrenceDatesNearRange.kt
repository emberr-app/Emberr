package com.emberr.domain.calendar

import com.emberr.domain.model.RecurrenceEngine
import com.emberr.domain.model.RecurrenceRule
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

fun longestAllDayLengthInDays(isAllDay: Boolean, allDayLengthInDays: Int, overriddenLengthsInDays: List<Int>): Int {
    val seriesLengthInDays = if (isAllDay) allDayLengthInDays else 1
    return (overriddenLengthsInDays + seriesLengthInDays).max().coerceAtLeast(1)
}

fun occurrenceDatesNearRange(
    rule: RecurrenceRule,
    anchor: LocalDate,
    firstDate: LocalDate,
    lastDate: LocalDate,
    longestLengthInDays: Int,
    datesOfOccurrencesWithMovedTime: List<LocalDate>
): List<LocalDate> {
    val searchStart = firstDate.minus(longestLengthInDays - 1, DateTimeUnit.DAY)
    val datesInSearch = RecurrenceEngine.occurrenceDatesInRange(rule, anchor, searchStart, lastDate)
    val datesMovedInFromOutside = datesOfOccurrencesWithMovedTime.filter { occurrenceDate ->
        val isOutsideSearch = occurrenceDate < searchStart || occurrenceDate > lastDate
        isOutsideSearch && RecurrenceEngine.occursOn(rule, anchor, occurrenceDate)
    }
    return datesInSearch + datesMovedInFromOutside
}
