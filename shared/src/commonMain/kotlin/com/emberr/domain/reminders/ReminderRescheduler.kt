// Sets the alarms of every to-do and event again, such as after a restart or when a reminder has rung.
package com.emberr.domain.reminders

import com.emberr.domain.util.time.ClockFormatProvider
import com.emberr.data.local.room.dao.TaskOccurrenceChangeDao
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.data.local.room.dao.NoteDao
import kotlinx.coroutines.flow.first
import kotlin.time.Clock

internal const val RESCHEDULE_HORIZON_DAYS = 60

/** Goes through all saved to-dos and events and sets each one's next alarm. */
class ReminderRescheduler(
    private val calendarTaskDao: CalendarTaskDao,
    private val taskOccurrenceChangeDao: TaskOccurrenceChangeDao,
    private val noteDao: NoteDao,
    private val reminderScheduler: ReminderScheduler,
    private val clockFormatProvider: ClockFormatProvider,
    private val eventReminderScheduler: EventReminderScheduler
) {

    /** Sets the next alarm of every to-do and every event. */
    suspend fun rescheduleUpcomingReminders() {
        rescheduleTaskReminders()
        eventReminderScheduler.scheduleAllUpcomingReminders()
    }

    /** Sets the next alarm of every to-do whose note is not in the trash. */
    private suspend fun rescheduleTaskReminders() {
        try {
            val nowMillis = Clock.System.now().toEpochMilliseconds()
            val tasks = calendarTaskDao.getAllTasksAcrossSpaces()
            if (tasks.isEmpty()) return

            val occurrenceChanges = taskOccurrenceChangeDao.getAllChangesFlow().first()
            val changesByOccurrence = occurrenceChanges.associateBy { it.blockId to it.occurrenceDate }

            val pendingReminders = tasks.mapNotNull { task ->
                nextTaskReminder(task, changesByOccurrence, nowMillis)
            }
            if (pendingReminders.isEmpty()) return

            val notesById = noteDao
                .getNotesByIds(pendingReminders.map { it.noteId }.distinct())
                .associateBy { it.noteId }

            val usesTwentyFourHourClock = clockFormatProvider.usesTwentyFourHourClock()
            pendingReminders.forEach { reminder ->
                val note = notesById[reminder.noteId]
                if (note != null && note.trashedAt == null) {
                    reminderScheduler.scheduleTaskReminderInNote(reminder, note, usesTwentyFourHourClock)
                }
            }
        } catch (error: Exception) {
            error.printStackTrace()
        }
    }
}
