// Reads and changes the titles in the hidden notes behind watchlists and reading lists.
package com.emberr.presentation.shared.editor.blockViews.titleList

import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.withDeleted
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.table.DeviceTableLayoutStore
import com.emberr.domain.util.sync.SyncCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/** Keeps the titles of lists in their hidden notes, and remembers which title was just added. */
internal class ListTitleStore(
    private val repository: NoteRepository,
    private val appScope: CoroutineScope
) {
    private val _lastAddedBlockId = MutableStateFlow<String?>(null)

    /** The title added a moment ago, so its list can highlight it. */
    val lastAddedBlockId: StateFlow<String?> = _lastAddedBlockId.asStateFlow()

    /** Marks a title as just added. */
    fun rememberLastAddedTitle(blockId: String) {
        _lastAddedBlockId.value = blockId
    }

    /** Ends the highlight of the title added last. */
    fun forgetLastAddedTitle() {
        _lastAddedBlockId.value = null
    }

    /** Follows the titles in a list's hidden note, leaving out removed ones. */
    fun liveTitlesOf(listNoteId: String): Flow<List<NoteBlock>> =
        repository.observeNoteContent(listNoteId)
            .onStart { repository.getNoteContent(listNoteId) }
            .map { content -> content?.blocks.orEmpty().filter { !it.isDeleted } }

    /** Removes titles from a list. */
    fun removeTitles(listNoteId: String, blockIds: Set<String>) {
        // Runs in the app's scope so the titles are removed even when the note is closed right away.
        appScope.launch {
            changeTitles(listNoteId) { blocks, now ->
                blocks.map { block -> if (block.id in blockIds) block.withDeleted(true, now) else block }
            }
        }
    }

    /** Changes the blocks of a list's hidden note, and saves them only when something changed. */
    suspend fun changeTitles(listNoteId: String, change: (blocks: List<NoteBlock>, now: Long) -> List<NoteBlock>) {
        try {
            SyncCoordinator.mutex.withLock {
                val metadata = repository.getNoteById(listNoteId) ?: return@withLock
                val blocks = repository.getNoteContent(listNoteId)?.blocks.orEmpty()
                val updatedBlocks = change(blocks, System.currentTimeMillis())
                if (updatedBlocks != blocks) repository.saveNote(metadata, NoteContent(blocks = updatedBlocks))
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (cause: Exception) {
            cause.printStackTrace()
        }
    }
}

/** Opens a view that was just created, placing its tab after another one or at the end. */
internal fun DeviceTableLayoutStore.showNewView(blockId: String, viewIdsHere: List<String>, newViewId: String, afterViewId: String? = null) {
    val afterIndex = viewIdsHere.indexOf(afterViewId)
    val insertAt = if (afterIndex >= 0) afterIndex + 1 else viewIdsHere.size
    setViewOrder(blockId, viewIdsHere.take(insertAt) + newViewId + viewIdsHere.drop(insertAt))
    setActiveViewId(blockId, newViewId)
}
