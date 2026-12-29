// Does what the Done and Snooze buttons of a reminder notification ask for.
package com.emberr.domain.reminders

import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.util.time.ClockFormatProvider
import com.emberr.domain.util.time.MILLIS_PER_MINUTE
import kotlin.time.Clock

private const val SNOOZE_MINUTES = 10

/** Ticks off or snoozes the item of a reminder, from outside the app's screens. */
class ReminderButtonActions(
    private val calendarTaskRepository: CalendarTaskRepository,
    private val reminderScheduler: ReminderScheduler,
    private val clockFormatProvider: ClockFormatProvider
) {

    /** Ticks off the reminder's to-do, or only its day when the to-do repeats, and sets the next alarm. */
    suspend fun markTaskDone(notification: ReminderNotification) {
        val blockId = notification.reminderId
        calendarTaskRepository.setTaskOrRepeatDayDone(blockId, notification.item?.repeatDay, isDone = true)
        calendarTaskRepository.refreshReminder(blockId)
    }

    /** Rings the same reminder again in a few minutes. */
    suspend fun snooze(notification: ReminderNotification) {
        val item = notification.item ?: return
        val ringTimestamp = Clock.System.now().toEpochMilliseconds() + SNOOZE_MINUTES * MILLIS_PER_MINUTE
        val snoozedNotification = notification.copy(
            reminderId = snoozedReminderId(notification.reminderId),
            text = snoozedReminderText(notification.text, item, ringTimestamp, clockFormatProvider.usesTwentyFourHourClock())
        )
        reminderScheduler.schedule(snoozedNotification, ringTimestamp)
    }
}
