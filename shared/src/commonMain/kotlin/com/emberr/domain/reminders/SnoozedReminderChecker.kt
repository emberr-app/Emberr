// Decides whether a snoozed reminder should still ring when its time comes.
package com.emberr.domain.reminders

import com.emberr.data.local.room.dao.CalendarEventChangeDao
import com.emberr.data.local.room.dao.CalendarEventDao
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.data.local.room.dao.TaskOccurrenceChangeDao
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.domain.model.RecurrenceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate

/** Looks up what happened to a snoozed item while it waited. */
class SnoozedReminderChecker(
    private val reminderTargetResolver: ReminderTargetResolver,
    private val calendarTaskDao: CalendarTaskDao,
    private val taskOccurrenceChangeDao: TaskOccurrenceChangeDao,
    private val calendarEventDao: CalendarEventDao,
    private val calendarEventChangeDao: CalendarEventChangeDao
) {

    /** False when a snoozed item was finished, moved or deleted while it waited; reminders that weren't snoozed always ring. */
    suspend fun shouldStillRing(alarm: ReminderNotification): Boolean {
        val item = alarm.item
        if (item == null || !isSnoozedReminderId(alarm.reminderId)) return true
        val reminderId = reminderIdOfAlarm(alarm.reminderId)
        val eventId = eventIdOfReminder(reminderId)
        return try {
            if (eventId != null) isEventStillDue(eventId, item) else isTaskStillDue(reminderId, item)
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            cause.printStackTrace()
            true
        }
    }

    /** True when the event still exists and still starts at the snoozed time. */
    private suspend fun isEventStillDue(eventId: String, item: RemindedItem): Boolean {
        val event = calendarEventDao.getEvent(eventId) ?: return false
        val changes = calendarEventChangeDao.getChangesForEvent(eventId)
        return isEventStartingAt(event, changes, item.startTimestamp)
    }

    /** True when the to-do is still open at the snoozed time and its note is not in the trash. */
    private suspend fun isTaskStillDue(blockId: String, item: RemindedItem): Boolean {
        val isNoteAvailable = reminderTargetResolver.resolve(blockId) != null
        val task = calendarTaskDao.getTaskById(blockId)
        if (!isNoteAvailable || task == null) return false
        val change = item.repeatDay?.let { repeatDay -> taskOccurrenceChangeDao.getChange(blockId, repeatDay) }
        return isTaskOpenAtSameTime(task, change, item)
    }
}

/** True when the to-do, or the reminded day of a repeating one, is not done and still starts at the same time. */
internal fun isTaskOpenAtSameTime(task: CalendarTaskEntity, change: TaskOccurrenceChangeEntity?, item: RemindedItem): Boolean {
    val recurrenceRule = task.toRecurrenceRule()
    if (recurrenceRule == null || item.repeatDay == null) {
        return !task.isChecked && task.reminderTimestamp == item.startTimestamp
    }
    if (task.targetDate == null) return false
    val firstRepeatDay = LocalDate.parse(task.targetDate)
    val repeatDay = LocalDate.parse(item.repeatDay)
    return RecurrenceEngine.occursOn(recurrenceRule, firstRepeatDay, repeatDay) &&
        isRepeatDayOpen(task, firstRepeatDay, repeatDay, change) &&
        startOfRepeatDay(task, repeatDay, change) == item.startTimestamp
}
