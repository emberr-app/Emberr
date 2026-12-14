package com.emberr.domain.reminders

import com.emberr.data.local.room.dao.TaskOccurrenceChangeDao
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.data.local.room.dao.NoteDao
import kotlinx.coroutines.flow.first
import kotlin.time.Clock

internal const val RESCHEDULE_HORIZON_DAYS = 60

class ReminderRescheduler(
    private val calendarTaskDao: CalendarTaskDao,
    private val taskOccurrenceChangeDao: TaskOccurrenceChangeDao,
    private val noteDao: NoteDao,
    private val reminderScheduler: ReminderScheduler,
    private val eventReminderScheduler: EventReminderScheduler
) {

    suspend fun rescheduleUpcomingReminders() {
        rescheduleTaskReminders()
        eventReminderScheduler.scheduleAllUpcomingReminders()
    }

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

            pendingReminders.forEach { reminder ->
                val note = notesById[reminder.noteId]
                if (note != null && note.trashedAt == null) {
                    reminderScheduler.scheduleTaskReminderInNote(reminder, note)
                }
            }
        } catch (error: Exception) {
            error.printStackTrace()
        }
    }
}
