// The words in a reminder's notification that say when the event or to-do is.
package com.emberr.domain.reminders

import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.MILLIS_PER_MINUTE
import com.emberr.domain.util.time.MINUTES_PER_HOUR
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.formatTimeOfDay
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.daily_today
import emberr.shared.generated.resources.daily_tomorrow
import emberr.shared.generated.resources.editor_reminder_date_and_time
import emberr.shared.generated.resources.notifications_in_minutes
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import kotlin.time.Instant

/** "In 10 minutes", "Tomorrow, 10:00" or "Tomorrow" for a reminder that rings early, or null when it rings at the start or later. */
suspend fun earlyReminderText(
    reminderTimestamp: Long,
    startTimestamp: Long,
    isAllDay: Boolean,
    usesTwentyFourHourClock: Boolean
): String? {
    if (reminderTimestamp >= startTimestamp) return null
    val minutesUntilStart = ((startTimestamp - reminderTimestamp) / MILLIS_PER_MINUTE).toInt()
    if (!isAllDay && minutesUntilStart < MINUTES_PER_HOUR) {
        return getPluralString(Res.plurals.notifications_in_minutes, minutesUntilStart, minutesUntilStart)
    }
    return startText(reminderTimestamp, startTimestamp, isAllDay, usesTwentyFourHourClock)
}

/** The text of a reminder that rings again after a snooze, with the item's start time in place of "In 10 minutes" or "Starting now". */
suspend fun snoozedReminderText(
    shownText: String,
    item: RemindedItem,
    ringTimestamp: Long,
    usesTwentyFourHourClock: Boolean
): String {
    if (item.isAllDay) return shownText
    val startDescription = startText(ringTimestamp, item.startTimestamp, isAllDay = false, usesTwentyFourHourClock)
    if (item.taskText == null) return startDescription
    return "$startDescription · ${item.taskText}"
}

/** The start as "Tomorrow, 10:00", or only the day when it is all day, as read on the day the reminder rings. */
private suspend fun startText(
    reminderTimestamp: Long,
    startTimestamp: Long,
    isAllDay: Boolean,
    usesTwentyFourHourClock: Boolean
): String {
    val timeZone = TimeZone.currentSystemDefault()
    val reminderDate = Instant.fromEpochMilliseconds(reminderTimestamp).toLocalDateTime(timeZone).date
    val start = Instant.fromEpochMilliseconds(startTimestamp).toLocalDateTime(timeZone)
    val dayText = dayTextSeenFrom(reminderDate, start.date)
    if (isAllDay) return dayText
    return getString(Res.string.editor_reminder_date_and_time, dayText, formatTimeOfDay(start.hour, start.minute, usesTwentyFourHourClock))
}

/** A day as "Today", "Tomorrow" or a short date, as read on the day the reminder rings. */
private suspend fun dayTextSeenFrom(reminderDate: LocalDate, startDate: LocalDate): String = when (startDate) {
    reminderDate -> getString(Res.string.daily_today)
    reminderDate.plus(1, DateTimeUnit.DAY) -> getString(Res.string.daily_tomorrow)
    else -> formatDate(startDate, DateTextStyle.SHORT_WEEKDAY_SHORT_MONTH_DAY)
}
