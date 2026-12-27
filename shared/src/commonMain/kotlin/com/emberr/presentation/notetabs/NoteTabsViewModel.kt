// The view model of the phone's note tabs: the open notes, how many there are, and closing them.
package com.emberr.presentation.notetabs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.notetabs.NoteTabsStore
import com.emberr.domain.repository.NoteRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val KEEP_LISTENING_MILLIS = 5_000L

/** Gives the bottom bar and the open notes screen the tabs of the space on screen. */
class NoteTabsViewModel(
    private val noteTabsStore: NoteTabsStore,
    noteRepository: NoteRepository
) : ViewModel() {

    val tabNotes: StateFlow<List<NoteMetadataEntity>> = noteTabsStore.tabNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_LISTENING_MILLIS), emptyList())

    val tabCount: StateFlow<Int> = tabNotes.map { notes -> notes.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_LISTENING_MILLIS), 0)

    val noteTitlesInEverySpace: StateFlow<Map<String, String>> = noteRepository.getNoteTitlesInEverySpace()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_LISTENING_MILLIS), emptyMap())

    /** Closes the tab of a note. */
    fun close(noteId: String) = noteTabsStore.close(noteId)

    /** Closes every tab of the space on screen. */
    fun closeAll() = noteTabsStore.closeAll()
}
