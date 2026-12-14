package com.emberr.domain.reminders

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

class EventReminderScheduler(
    private val calendarEventDao: CalendarEventDao,
    private val calendarEventChangeDao: CalendarEventChangeDao,
    private val reminderScheduler: ReminderScheduler
) {

    suspend fun refreshReminders(eventIds: Collection<String>) {
        val nowMillis = currentTimeMillis()
        eventIds.distinct().forEach { eventId -> refreshReminder(eventId, nowMillis) }
    }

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

    private suspend fun schedule(reminder: EventReminder) {
        reminderScheduler.schedule(
            reminderId = eventReminderId(reminder.eventId),
            title = reminder.title.ifBlank { getString(Res.string.calendar_untitled_event) },
            text = getString(if (reminder.isAllDay) Res.string.calendar_all_day else Res.string.notifications_event_starting_now),
            timestamp = reminder.timestamp
        )
    }

    private fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()
}
