// Removes the saved own widths of notes that were deleted for good.
package com.emberr.domain.notewidth

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.media.LocalMediaGcLog
import com.emberr.domain.repository.NoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Forgets a note's own width once the note no longer exists on this device, however it was deleted. */
class OwnNoteWidthCleaner(
    private val noteRepository: NoteRepository,
    private val settingsManager: SettingsManager
) {

    /** Removes the own widths of notes that are gone, keeping those of notes still in the trash. */
    suspend fun forgetWidthsOfDeletedNotes() = withContext(Dispatchers.IO) {
        try {
            var forgottenCount = 0
            for (noteId in settingsManager.getOwnNoteWidths().keys) {
                if (noteRepository.getNoteById(noteId) == null) {
                    settingsManager.removeOwnNoteWidth(noteId)
                    forgottenCount++
                }
            }
            LocalMediaGcLog.d("forgetWidthsOfDeletedNotes: forgot $forgottenCount note width(s)")
        } catch (e: Exception) {
            LocalMediaGcLog.e("forgetWidthsOfDeletedNotes: failed with ${e::class.simpleName}: ${e.message}", e)
        }
    }
}
