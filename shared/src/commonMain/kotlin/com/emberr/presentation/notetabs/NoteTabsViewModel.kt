// The view model of the phone's tabs: the open notes and their first blocks, how many there are, and closing and reopening them.
package com.emberr.presentation.notetabs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.notetabs.NoteTabsStore
import com.emberr.domain.notetabs.NoteTabsToClose
import com.emberr.domain.repository.NoteRepository
import com.emberr.presentation.shared.editor.blocksShownInEditor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val KEEP_LISTENING_MILLIS = 5_000L
private const val MAX_PREVIEW_BLOCKS = 15

/** Gives the bottom bar and the Tabs screen the tabs of the space on screen. */
class NoteTabsViewModel(
    private val noteTabsStore: NoteTabsStore,
    private val noteRepository: NoteRepository
) : ViewModel() {

    val tabNotes: StateFlow<List<NoteMetadataEntity>> = noteTabsStore.tabNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_LISTENING_MILLIS), emptyList())

    val tabCount: StateFlow<Int> = tabNotes.map { notes -> notes.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_LISTENING_MILLIS), 0)

    val canReopenClosedTab: StateFlow<Boolean> = noteTabsStore.canReopenClosedTab
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_LISTENING_MILLIS), false)

    val noteTitlesInEverySpace: StateFlow<Map<String, String>> = noteRepository.getNoteTitlesInEverySpace()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_LISTENING_MILLIS), emptyMap())

    /** Loads the first blocks a note shows, for its card; returns none when the note can't be read. */
    suspend fun loadFirstBlocks(noteId: String): List<NoteBlock> =
        try {
            val savedBlocks = noteRepository.getNoteContent(noteId)?.blocks.orEmpty()
            blocksShownInEditor(savedBlocks).take(MAX_PREVIEW_BLOCKS)
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            cause.printStackTrace()
            emptyList()
        }

    /** Closes the picked tab, or all the others. */
    fun close(pickedNoteId: String, tabsToClose: NoteTabsToClose) = noteTabsStore.close(pickedNoteId, tabsToClose)

    /** Closes every tab of the space on screen. */
    fun closeAll() = noteTabsStore.closeAll()

    /** Brings back the tab that was closed last. */
    fun reopenLastClosedTab() {
        // Looks up the closed note, then puts its tab back
        viewModelScope.launch { noteTabsStore.reopenLastClosedTab() }
    }
}
