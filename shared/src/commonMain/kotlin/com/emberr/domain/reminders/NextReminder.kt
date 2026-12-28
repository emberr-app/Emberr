// Finds the next time an item reminds, and the words a to-do's notification shows for it.
package com.emberr.domain.reminders

import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.reminderTimesOf
import kotlinx.datetime.TimeZone

/** When a reminder rings, and the start of the item (or of its repeat day) that it is about. */
data class NextReminder(val timestamp: Long, val startTimestamp: Long)

/** The first reminder after now of an item that starts at this time, or null when none is left. */
fun nextReminder(
    startTimestamp: Long,
    allDay: AllDaySpan?,
    reminderMinutesBefore: List<Int>?,
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): NextReminder? {
    val nextReminderTime = reminderTimesOf(startTimestamp, allDay, reminderMinutesBefore, timeZone)
        .firstOrNull { reminderTime -> reminderTime.timestamp > nowMillis }
        ?: return null
    return NextReminder(nextReminderTime.timestamp, startTimestamp)
}

/** The to-do's text, with how soon it is due in front when the reminder rings early. */
suspend fun taskReminderText(
    taskText: String,
    nextReminder: NextReminder,
    isAllDay: Boolean,
    usesTwentyFourHourClock: Boolean
): String {
    val earlyText = earlyReminderText(nextReminder.timestamp, nextReminder.startTimestamp, isAllDay, usesTwentyFourHourClock)
    if (earlyText == null) return taskText
    return "$earlyText · $taskText"
}
