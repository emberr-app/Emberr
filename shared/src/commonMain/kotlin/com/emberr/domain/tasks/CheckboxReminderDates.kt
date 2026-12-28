// Date helpers for a to-do's reminder and repeat.
package com.emberr.domain.tasks

import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.DEFAULT_ALL_DAY_REMINDER_HOUR
import com.emberr.domain.model.NewItemDefaults
import com.emberr.domain.model.RecurrenceEngine
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.fittedTo
import com.emberr.domain.model.shiftRecurringSeries
import com.emberr.domain.util.time.localDateTimeOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** The reminder's day and time in the device's time zone, or null without a reminder. */
fun CheckboxBlock.reminderDateTime(): LocalDateTime? {
    val timestamp = reminderTimestamp ?: return null
    return localDateTimeOf(timestamp)
}

/** The reminder's day, else the daily page's day, else today. */
fun CheckboxBlock.reminderDateOrDefault(dailyPageDate: LocalDate?): LocalDate {
    val reminderDate = reminderDateTime()?.date
    if (reminderDate != null) return reminderDate
    if (dailyPageDate != null) return dailyPageDate
    return Clock.System.todayIn(TimeZone.currentSystemDefault())
}

/** The given day and time in the device's time zone, as milliseconds since 1970. */
fun reminderTimestampAt(date: LocalDate, hour: Int, minute: Int): Long =
    LocalDateTime(date, LocalTime(hour, minute)).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

/** The repeat rule after moving the reminder to a new time, shifted so a weekly repeat follows the new day. */
fun CheckboxBlock.recurrenceRuleForReminderAt(newTimestamp: Long?): RecurrenceRule? {
    val rule = recurrenceRule ?: return null
    if (newTimestamp == null) return null
    val oldDate = reminderDateTime()?.date
    if (oldDate == null) return rule
    val newDate = localDateTimeOf(newTimestamp).date
    if (oldDate == newDate) return rule
    return shiftRecurringSeries(rule, anchor = oldDate, draggedOccurrence = oldDate, targetDate = newDate).rule
}

/** The to-do with this repeat, fitted to its start day; one without a date gets an all-day date on its first repeat day with the default duration and reminders. Null when there is nothing to change. */
fun CheckboxBlock.withRepeat(rule: RecurrenceRule?, dailyPageDate: LocalDate?, newItemDefaults: NewItemDefaults): CheckboxBlock? {
    val currentReminder = reminderTimestamp
    val repeatBaseDate = reminderDateOrDefault(dailyPageDate)
    val startDate = when {
        currentReminder != null -> repeatBaseDate
        rule != null -> RecurrenceEngine.firstRepeatDayOnOrAfter(rule, repeatBaseDate)
        else -> return null
    }
    val fittedRule = rule?.fittedTo(startDate)
    if (currentReminder != null) return copy(recurrenceRule = fittedRule)
    val startTimestamp = reminderTimestampAt(startDate, DEFAULT_ALL_DAY_REMINDER_HOUR, 0)
    return withReminderDate(startTimestamp, AllDaySpan(), newItemDefaults).copy(recurrenceRule = fittedRule)
}
