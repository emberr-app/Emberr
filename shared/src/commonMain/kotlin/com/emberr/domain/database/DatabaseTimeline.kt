// Moves the Timeline view by its zoom's period and works out a row's new dates after its bar is dragged.
package com.emberr.domain.database

import com.emberr.domain.model.PropertyDateRange
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

/** How much time a Timeline view fits in, which its arrows move by; only kept while the view is open, never saved. */
enum class TimelineZoom { WEEK, MONTH, QUARTER, YEAR }

/** Which part of a timeline bar is dragged: the whole bar, or only its start or end. */
enum class TimelineBarPart { WHOLE, START, END }

/** Returns [day] moved [steps] periods of [zoom], for the arrows that slide the Timeline. */
fun timelineDayMovedBy(day: LocalDate, zoom: TimelineZoom, steps: Int): LocalDate {
    val stepUnit = when (zoom) {
        TimelineZoom.WEEK -> DateTimeUnit.WEEK
        TimelineZoom.MONTH -> DateTimeUnit.MONTH
        TimelineZoom.QUARTER -> DateTimeUnit.QUARTER
        TimelineZoom.YEAR -> DateTimeUnit.YEAR
    }
    return day.plus(steps, stepUnit)
}

/** Returns the dates after [part] of the bar was dragged [dayShift] days; a dragged end never passes the other end. */
fun PropertyDateRange.afterTimelineDrag(part: TimelineBarPart, dayShift: Int): PropertyDateRange {
    val startDay = start ?: return this
    val days = coveredDays() ?: return this
    return when (part) {
        TimelineBarPart.WHOLE -> copy(start = startDay.plus(dayShift, DateTimeUnit.DAY), end = end?.plus(dayShift, DateTimeUnit.DAY))
        TimelineBarPart.START -> withEndDateShown(true).copy(start = minOf(startDay.plus(dayShift, DateTimeUnit.DAY), days.endInclusive))
        TimelineBarPart.END -> withEndDateShown(true).copy(end = maxOf(days.endInclusive.plus(dayShift, DateTimeUnit.DAY), startDay))
    }
}

/** Returns [dayShift] limited so the dragged bar, which covers [days] before the drag, keeps at least one day from [firstShownDay] to [lastShownDay]. */
fun timelineDayShiftKeptInView(
    part: TimelineBarPart,
    days: ClosedRange<LocalDate>,
    firstShownDay: LocalDate,
    lastShownDay: LocalDate,
    dayShift: Int
): Int {
    val fewestDays = if (part == TimelineBarPart.START) Int.MIN_VALUE else days.endInclusive.daysUntil(firstShownDay)
    val mostDays = if (part == TimelineBarPart.END) Int.MAX_VALUE else days.start.daysUntil(lastShownDay)
    return maxOf(fewestDays, minOf(mostDays, dayShift))
}
