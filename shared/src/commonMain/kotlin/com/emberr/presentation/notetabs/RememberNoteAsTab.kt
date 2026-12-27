// Adds the note on screen to the phone's tabs.
package com.emberr.presentation.notetabs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.emberr.domain.notetabs.NoteTabsStore
import org.koin.compose.koinInject

/** Keeps the note as a tab once its screen has finished opening, unless it was opened from inside another note and so belongs to that note's tab. */
@Composable
internal fun RememberNoteAsTab(noteId: String, isOpenedFromNote: Boolean, isFullyOpen: Boolean) {
    val noteTabsStore = koinInject<NoteTabsStore>()
    // Adds the note to the tabs, or moves its tab to the front, each time it comes on screen
    LaunchedEffect(noteId, isOpenedFromNote, isFullyOpen) {
        if (isFullyOpen && !isOpenedFromNote) noteTabsStore.addOrMoveToFront(noteId)
    }
}
