// Keeps Back on the open notes screen from returning to a note whose tab was closed there.
package com.emberr.presentation.notetabs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import com.emberr.presentation.shared.components.input.KmpBackHandler

/** Sends Back to Home when the open notes screen was opened from a note that has been closed since. */
@Composable
internal fun LeaveClosedNoteOnBack(
    viewModel: NoteTabsViewModel,
    zoom: NoteTabZoom,
    isOpenedFromNote: Boolean,
    onOpenHome: () -> Unit
) {
    val tabNotes by viewModel.tabNotes.collectAsState()
    // Stays empty when the note behind this screen has no tab, such as a template, because it can't be closed here
    val tabNoteIdBehindScreen = rememberSaveable {
        val noteBehindScreen = viewModel.tabNotes.value.firstOrNull { note -> note.noteId == zoom.zoomedNoteId }
        noteBehindScreen?.noteId.orEmpty()
    }
    val isNoteBehindScreenClosed = tabNoteIdBehindScreen.isNotEmpty() &&
        tabNotes.none { note -> note.noteId == tabNoteIdBehindScreen }
    KmpBackHandler(enabled = isOpenedFromNote && isNoteBehindScreenClosed, onBack = onOpenHome)
}
