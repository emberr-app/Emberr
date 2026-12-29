// Finds the hidden note where a watchlist or reading list block keeps its titles.
package com.emberr.domain.model

/** The JSON fields that hold the id of a list's hidden note. */
val HIDDEN_LIST_NOTE_ID_FIELDS = listOf("watchlistNoteId", "readingListNoteId")

/** Returns the id of the hidden note holding this list's titles, or null when the block is not a list. */
fun NoteBlock.hiddenListNoteIdOrNull(): String? = when (this) {
    is WatchlistBlock -> watchlistNoteId
    is ReadingListBlock -> readingListNoteId
    else -> null
}

/** Points a watchlist or reading list at another hidden note; other blocks stay as they are. */
fun NoteBlock.withHiddenListNoteId(noteId: String): NoteBlock = when (this) {
    is WatchlistBlock -> copy(watchlistNoteId = noteId)
    is ReadingListBlock -> copy(readingListNoteId = noteId)
    else -> this
}
