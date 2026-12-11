package com.emberr.domain.pinnednotes

import kotlinx.coroutines.flow.StateFlow

interface PinnedNoteNotifications {
    val pinnedNoteIds: StateFlow<Set<String>>
    fun pin(noteId: String, title: String)
    fun unpin(noteId: String)
}
