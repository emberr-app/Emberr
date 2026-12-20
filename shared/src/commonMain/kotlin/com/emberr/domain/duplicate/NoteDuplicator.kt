// Duplicates notes and schedules the reminders their copied to-dos carry.
package com.emberr.domain.duplicate

import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.repository.NoteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Makes numbered copies of notes, then schedules the copies' reminders right away. */
class NoteDuplicator(
    private val noteRepository: NoteRepository,
    private val reminderRescheduler: ReminderRescheduler
) {

    /** Copies each note in turn, schedules reminders once for all copies, and returns how many copies were made. */
    suspend fun duplicate(noteIds: Collection<String>): Int = withContext(Dispatchers.IO) {
        var copyCount = 0
        for (noteId in noteIds) {
            if (noteRepository.duplicateNote(noteId) != null) copyCount++
        }
        if (copyCount > 0) reminderRescheduler.rescheduleUpcomingReminders()
        copyCount
    }

    /** Copies one note and returns whether it worked, printing a failure instead of throwing it. */
    suspend fun duplicateOne(noteId: String): Boolean =
        try {
            duplicate(listOf(noteId)) > 0
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
}
