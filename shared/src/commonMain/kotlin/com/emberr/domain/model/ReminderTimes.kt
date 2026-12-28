// How early an item's reminders ring: how the list is saved and the exact times it gives.
package com.emberr.domain.model

import com.emberr.domain.util.time.MILLIS_PER_MINUTE
import com.emberr.domain.util.time.MINUTES_PER_DAY
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

const val MINUTES_BEFORE_WHEN_IT_STARTS = 0

private const val DEFAULT_REMINDERS_COLUMN = "$MINUTES_BEFORE_WHEN_IT_STARTS"

private val DefaultReminderMinutesBefore = listOf(MINUTES_BEFORE_WHEN_IT_STARTS)

/** One moment a reminder rings, and the day of the item it is about. */
data class ReminderTime(val timestamp: Long, val shownDate: LocalDate)

/** The minutes saved in a database column like "0,10,1440"; null means the default and an empty list means no reminders. */
fun reminderMinutesBeforeFromColumn(column: String?): List<Int>? =
    column?.split(",")?.mapNotNull { minutesText -> minutesText.trim().toIntOrNull() }

/** The minutes as a database column holds them, or null for the default. */
fun List<Int>?.toReminderMinutesColumn(): String? = this?.joinToString(",")

/** The column for one changed day of a repeating item, where the default is written out because null means "same as the other days". */
fun List<Int>?.toReminderMinutesOverrideColumn(): String {
    if (this == null) return DEFAULT_REMINDERS_COLUMN
    return joinToString(",")
}

/** The picked minutes sorted and without repeats, or null when they are only the reminder at the start, which is how an item saves the default. */
fun reminderMinutesToSave(pickedMinutesBefore: List<Int>): List<Int>? {
    val sortedMinutesBefore = pickedMinutesBefore.distinct().sorted()
    if (sortedMinutesBefore == DefaultReminderMinutesBefore) return null
    return sortedMinutesBefore
}

/** The minutes before its start that an item really reminds at, after the default and the all-day reminder switch. */
fun activeReminderMinutesBefore(savedMinutesBefore: List<Int>?, allDay: AllDaySpan?): List<Int> {
    if (allDay != null && !allDay.isReminderOn) return emptyList()
    val minutesBefore = savedMinutesBefore ?: DefaultReminderMinutesBefore
    return minutesBefore.filter { minutes -> minutes >= MINUTES_BEFORE_WHEN_IT_STARTS }.distinct()
}

/** The saved minutes to keep when an item's date changes: "10 minutes before" makes no sense all day, so switching all-day on or off goes back to the default. */
fun reminderMinutesKeptAfterAllDayChange(savedMinutesBefore: List<Int>?, wasAllDay: Boolean, isAllDay: Boolean): List<Int>? =
    if (wasAllDay == isAllDay) savedMinutesBefore else null

/** The override to save when one day of a repeating item is moved: kept as it is, or the default when the move switches all-day on or off. */
fun reminderMinutesOverrideAfterMove(currentOverride: String?, wasAllDay: Boolean, isAllDay: Boolean): String? {
    if (wasAllDay == isAllDay) return currentOverride
    return DEFAULT_REMINDERS_COLUMN
}

/** True when an item rings at its own time on this day; an all-day item without an "on the day" reminder counts on its first day only. */
fun hasReminderForDay(savedMinutesBefore: List<Int>?, allDay: AllDaySpan?, isFirstDay: Boolean): Boolean {
    val minutesBefore = activeReminderMinutesBefore(savedMinutesBefore, allDay)
    return MINUTES_BEFORE_WHEN_IT_STARTS in minutesBefore || (isFirstDay && minutesBefore.isNotEmpty())
}

/** How many days ahead of an item its earliest reminder can ring, rounded up. */
fun longestReminderLeadInDays(savedMinutesBefore: List<Int>?): Int {
    val longestMinutes = savedMinutesBefore?.maxOrNull() ?: return 0
    return (longestMinutes + MINUTES_PER_DAY - 1) / MINUTES_PER_DAY
}

/** Every time the reminders of one item ring, earliest first; "on the day" rings on each day an all-day item covers. */
fun reminderTimesOf(
    startTimestamp: Long,
    allDay: AllDaySpan?,
    savedMinutesBefore: List<Int>?,
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): List<ReminderTime> {
    val startDate = Instant.fromEpochMilliseconds(startTimestamp).toLocalDateTime(timeZone).date
    return activeReminderMinutesBefore(savedMinutesBefore, allDay).flatMap { minutesBefore ->
        if (minutesBefore == MINUTES_BEFORE_WHEN_IT_STARTS) {
            reminderTimesOnTheDays(startTimestamp, startDate, allDay, timeZone)
        } else {
            listOf(ReminderTime(timestampBefore(startTimestamp, startDate, minutesBefore, timeZone), startDate))
        }
    }.sortedBy { reminderTime -> reminderTime.timestamp }
}

/** The start time itself, repeated on each day an all-day item covers. */
private fun reminderTimesOnTheDays(startTimestamp: Long, startDate: LocalDate, allDay: AllDaySpan?, timeZone: TimeZone): List<ReminderTime> {
    if (allDay == null) return listOf(ReminderTime(startTimestamp, startDate))
    return (0 until allDay.lengthInDays.coerceAtLeast(1)).map { dayOffset ->
        val date = startDate.plus(dayOffset, DateTimeUnit.DAY)
        ReminderTime(RecurrenceEngine.retargetTimestampToDate(startTimestamp, date, timeZone), date)
    }
}

/** The time this many minutes before the start; whole days keep the same clock time, even when the clocks change in between. */
private fun timestampBefore(startTimestamp: Long, startDate: LocalDate, minutesBefore: Int, timeZone: TimeZone): Long {
    if (minutesBefore % MINUTES_PER_DAY != 0) return startTimestamp - minutesBefore * MILLIS_PER_MINUTE
    val reminderDate = startDate.minus(minutesBefore / MINUTES_PER_DAY, DateTimeUnit.DAY)
    return RecurrenceEngine.retargetTimestampToDate(startTimestamp, reminderDate, timeZone)
}
