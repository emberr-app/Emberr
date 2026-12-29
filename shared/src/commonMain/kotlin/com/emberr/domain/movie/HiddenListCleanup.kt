// Deletes the hidden notes of watchlists and reading lists whose blocks were removed long ago.
package com.emberr.domain.movie

import com.emberr.data.local.room.dao.BlockDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.domain.backup.manual.decodeBlockOrNull
import com.emberr.domain.media.LocalMediaGcLog
import com.emberr.domain.model.HIDDEN_LIST_NOTE_ID_FIELDS
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.hiddenListNoteIdOrNull
import com.emberr.domain.repository.NoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Decides which hidden list notes are no longer needed. */
object HiddenListCleanup {
    const val DELETED_BLOCK_GRACE_PERIOD_MILLIS = 30L * 24 * 60 * 60 * 1000

    /** Returns the hidden notes whose every list block was removed at least the grace period ago. */
    fun listNotesToDelete(listBlocks: List<NoteBlock>, now: Long): Set<String> =
        listBlocks
            .filter { it.hiddenListNoteIdOrNull() != null }
            .groupBy { it.hiddenListNoteIdOrNull().orEmpty() }
            .filterValues { blocksShowingList ->
                blocksShowingList.all { block -> block.isDeleted && now - block.updatedAt >= DELETED_BLOCK_GRACE_PERIOD_MILLIS }
            }
            .keys

    /** Returns the candidates that no list block still in a note points to. */
    fun listNotesNoLiveBlockUses(candidateNoteIds: Set<String>, listBlocks: List<NoteBlock>): Set<String> {
        val usedNoteIds = listBlocks.filter { !it.isDeleted }.mapNotNullTo(HashSet()) { it.hiddenListNoteIdOrNull() }
        return candidateNoteIds - usedNoteIds
    }
}

/** Removes the leftover hidden notes of watchlists and reading lists at startup. */
class HiddenListCleaner(
    private val noteDao: NoteDao,
    private val blockDao: BlockDao,
    private val noteRepository: NoteRepository
) {
    /** Deletes the hidden note of every watchlist and reading list that was removed long enough ago. */
    suspend fun deleteListsOfRemovedBlocks() = withContext(Dispatchers.IO) {
        try {
            val listBlocks = HIDDEN_LIST_NOTE_ID_FIELDS
                .flatMap { field -> blockDao.findBlocksContainingIncludingDeleted(field) }
                .mapNotNull { entity -> decodeBlockOrNull(entity.blockDataJson) }
            val noteIdsToDelete = HiddenListCleanup.listNotesToDelete(listBlocks, now = System.currentTimeMillis())
                .filter { noteId -> noteDao.getNoteById(noteId)?.isSubNote == true }
            noteIdsToDelete.forEach { noteId -> noteRepository.deleteNote(noteId, "") }
            LocalMediaGcLog.d("deleteListsOfRemovedBlocks: deleted ${noteIdsToDelete.size} list(s)")
        } catch (e: Exception) {
            LocalMediaGcLog.e("deleteListsOfRemovedBlocks: failed with ${e::class.simpleName}: ${e.message}", e)
        }
    }
}
