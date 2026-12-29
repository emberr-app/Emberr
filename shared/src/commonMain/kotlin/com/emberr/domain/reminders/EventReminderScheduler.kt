// Sets the system alarm for the next reminder of each calendar event.
package com.emberr.domain.reminders

import com.emberr.domain.util.time.ClockFormatProvider
import com.emberr.data.local.room.dao.CalendarEventChangeDao
import com.emberr.data.local.room.dao.CalendarEventDao
import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_all_day
import emberr.shared.generated.resources.calendar_untitled_event
import emberr.shared.generated.resources.notifications_event_starting_now
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.getString
import kotlin.time.Clock

/** Sets the alarms of calendar events. */
class EventReminderScheduler(
    private val calendarEventDao: CalendarEventDao,
    private val calendarEventChangeDao: CalendarEventChangeDao,
    private val reminderScheduler: ReminderScheduler,
    private val clockFormatProvider: ClockFormatProvider
) {

    /** Sets or cancels the alarm of each of these events. */
    suspend fun refreshReminders(eventIds: Collection<String>) {
        val nowMillis = currentTimeMillis()
        eventIds.distinct().forEach { eventId -> refreshReminder(eventId, nowMillis) }
    }

    /** Sets the alarm of every event that still has a reminder to come. */
    suspend fun scheduleAllUpcomingReminders() {
        try {
            val nowMillis = currentTimeMillis()
            val changesByEventId = calendarEventChangeDao.getAllChangesFlow().first().groupBy { change -> change.eventId }
            calendarEventDao.getAllEvents().forEach { event ->
                scheduleNextReminder(event, changesByEventId[event.eventId].orEmpty(), nowMillis)
            }
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            cause.printStackTrace()
        }
    }

    /** Sets the alarm for one event's next reminder, or cancels it when none is left. */
    private suspend fun refreshReminder(eventId: String, nowMillis: Long) {
        try {
            val event = calendarEventDao.getEvent(eventId)
            val reminder = event?.let { nextEventReminder(it, calendarEventChangeDao.getChangesForEvent(eventId), nowMillis) }
            if (reminder == null) reminderScheduler.cancel(eventReminderId(eventId)) else schedule(reminder)
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            cause.printStackTrace()
        }
    }

    /** Sets the alarm for one event's next reminder, if it has one. */
    private suspend fun scheduleNextReminder(event: CalendarEventEntity, changes: List<CalendarEventChangeEntity>, nowMillis: Long) {
        try {
            val reminder = nextEventReminder(event, changes, nowMillis) ?: return
            schedule(reminder)
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            cause.printStackTrace()
        }
    }

    /** Sets the alarm for this reminder. */
    private suspend fun schedule(reminder: EventReminder) {
        val notification = ReminderNotification(
            reminderId = eventReminderId(reminder.eventId),
            title = reminder.title.ifBlank { getString(Res.string.calendar_untitled_event) },
            text = notificationText(reminder),
            item = RemindedItem(
                taskText = null,
                startTimestamp = reminder.startTimestamp,
                isAllDay = reminder.isAllDay,
                repeatDay = null
            )
        )
        reminderScheduler.schedule(notification, reminder.timestamp)
    }

    /** How soon the event is for an early reminder, else "All day" or "Starting now". */
    private suspend fun notificationText(reminder: EventReminder): String {
        val earlyText = earlyReminderText(
            reminderTimestamp = reminder.timestamp,
            startTimestamp = reminder.startTimestamp,
            isAllDay = reminder.isAllDay,
            usesTwentyFourHourClock = clockFormatProvider.usesTwentyFourHourClock()
        )
        if (earlyText != null) return earlyText
        return getString(if (reminder.isAllDay) Res.string.calendar_all_day else Res.string.notifications_event_starting_now)
    }

    /** The current time in milliseconds since 1970. */
    private fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()
}
