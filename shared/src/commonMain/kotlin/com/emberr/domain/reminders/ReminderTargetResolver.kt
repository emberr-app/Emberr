package com.emberr.domain.reminders

import com.emberr.data.local.room.dao.CalendarEventChangeDao
import com.emberr.data.local.room.dao.CalendarEventDao
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.data.local.room.dao.NoteDao
import kotlin.time.Clock

sealed interface ReminderTarget {
    data class TaskNote(
        val spaceId: String,
        val noteId: String,
        val isDaily: Boolean,
        val dateString: String?
    ) : ReminderTarget

    data class Event(
        val eventId: String,
        val shownDateString: String
    ) : ReminderTarget
}

class ReminderTargetResolver(
    private val calendarTaskDao: CalendarTaskDao,
    private val noteDao: NoteDao,
    private val calendarEventDao: CalendarEventDao,
    private val calendarEventChangeDao: CalendarEventChangeDao
) {

    suspend fun resolve(reminderId: String, nowMillis: Long = Clock.System.now().toEpochMilliseconds()): ReminderTarget? {
        val eventId = eventIdOfReminder(reminderId)
        return if (eventId != null) resolveEvent(eventId, nowMillis) else resolveTaskNote(reminderId)
    }

    private suspend fun resolveEvent(eventId: String, nowMillis: Long): ReminderTarget.Event? {
        val event = calendarEventDao.getEvent(eventId) ?: return null
        val changes = calendarEventChangeDao.getChangesForEvent(eventId)
        val shownReminder = latestPastEventReminder(event, changes, nowMillis) ?: return null
        return ReminderTarget.Event(eventId = eventId, shownDateString = shownReminder.shownDateString)
    }

    private suspend fun resolveTaskNote(blockId: String): ReminderTarget.TaskNote? {
        val task = calendarTaskDao.getTaskById(blockId) ?: return null
        val note = noteDao.getNoteById(task.noteId) ?: return null
        if (note.trashedAt != null) return null

        return ReminderTarget.TaskNote(
            spaceId = note.spaceId,
            noteId = note.noteId,
            isDaily = note.isDaily,
            dateString = note.dateString
        )
    }
}
