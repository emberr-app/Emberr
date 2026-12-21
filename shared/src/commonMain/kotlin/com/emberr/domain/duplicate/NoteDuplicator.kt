// Duplicates notes or copies them to another space, and schedules the reminders their copied to-dos carry.
package com.emberr.domain.duplicate

import com.emberr.domain.move.NoteDestination
import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.PropertyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Makes copies of notes, then schedules the copies' reminders right away. */
class NoteDuplicator(
    private val noteRepository: NoteRepository,
    private val propertyRepository: PropertyRepository,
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

    /** Copies each note, or table row as a page, into another space's folder or note with the tags it uses, schedules reminders once, and returns how many copies were made. */
    suspend fun copyToSpace(noteIds: Collection<String>, destination: NoteDestination): Int = withContext(Dispatchers.IO) {
        var copyCount = 0
        for (noteId in noteIds) {
            if (copyOneToSpace(noteId, destination)) copyCount++
        }
        if (copyCount > 0) reminderRescheduler.rescheduleUpcomingReminders()
        copyCount
    }

    /** Copies one note and the tags its space lacks, and returns whether it worked, printing a failure instead of throwing it. */
    private suspend fun copyOneToSpace(noteId: String, destination: NoteDestination): Boolean {
        try {
            val copyNoteId = noteRepository.copyNoteToSpace(noteId, destination.spaceId, destination.folderId, destination.noteId)
            if (copyNoteId == null) return false
            propertyRepository.copyMissingTagsToSpace(noteId, destination.spaceId)
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }
}
