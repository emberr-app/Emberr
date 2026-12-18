// Week start preference and helpers that lay dates out in weeks.
package com.emberr.domain.util.time

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

const val DAYS_IN_WEEK = 7

enum class FirstDayOfWeekPreference {
    SYSTEM,
    SATURDAY,
    SUNDAY,
    MONDAY;

    fun firstDayOfWeek(systemFirstDayOfWeek: DayOfWeek): DayOfWeek = when (this) {
        SYSTEM -> systemFirstDayOfWeek
        SATURDAY -> DayOfWeek.SATURDAY
        SUNDAY -> DayOfWeek.SUNDAY
        MONDAY -> DayOfWeek.MONDAY
    }
}

fun firstDayOfWeekPreferenceNamed(name: String): FirstDayOfWeekPreference =
    FirstDayOfWeekPreference.entries.firstOrNull { it.name == name } ?: FirstDayOfWeekPreference.SYSTEM

fun daysSinceStartOfWeek(dayOfWeek: DayOfWeek, firstDayOfWeek: DayOfWeek): Int =
    (dayOfWeek.isoDayNumber - firstDayOfWeek.isoDayNumber + 7) % 7

fun LocalDate.startOfWeek(firstDayOfWeek: DayOfWeek): LocalDate =
    minus(daysSinceStartOfWeek(dayOfWeek, firstDayOfWeek), DateTimeUnit.DAY)

/** Returns the seven days of the week in order, starting on [firstDayOfWeek]. */
fun daysOfWeekStartingFrom(firstDayOfWeek: DayOfWeek): List<DayOfWeek> =
    (0 until DAYS_IN_WEEK).map { offset -> DayOfWeek.entries[(firstDayOfWeek.ordinal + offset) % DAYS_IN_WEEK] }

/** Returns every day of the whole weeks that cover the month of [anyDayInMonth], starting on [firstDayOfWeek]. */
fun monthGridDates(anyDayInMonth: LocalDate, firstDayOfWeek: DayOfWeek): List<LocalDate> {
    val firstOfMonth = LocalDate(anyDayInMonth.year, anyDayInMonth.month, 1)
    val leadingDays = daysSinceStartOfWeek(firstOfMonth.dayOfWeek, firstDayOfWeek)
    val gridStart = firstOfMonth.startOfWeek(firstDayOfWeek)
    val daysInMonth = firstOfMonth.daysUntil(firstOfMonth.plus(1, DateTimeUnit.MONTH))
    val dayCount = ((leadingDays + daysInMonth + DAYS_IN_WEEK - 1) / DAYS_IN_WEEK) * DAYS_IN_WEEK
    return (0 until dayCount).map { offset -> gridStart.plus(offset, DateTimeUnit.DAY) }
}
