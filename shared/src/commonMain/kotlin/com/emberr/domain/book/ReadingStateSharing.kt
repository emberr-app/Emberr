// Keeps the reading status and rating the same on every copy of a book in one note.
package com.emberr.domain.book

import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.ReadingState
import com.emberr.domain.model.readingState
import com.emberr.domain.model.withReadingState

/** Returns true when this is a live block showing the given book. */
fun NoteBlock.showsBook(openLibraryId: String): Boolean =
    this is BookBlock && !isDeleted && details?.openLibraryId == openLibraryId

/** Gives every live copy of the book the new status and rating. */
fun List<NoteBlock>.withReadingStateOnAllCopiesOf(openLibraryId: String, state: ReadingState, now: Long): List<NoteBlock> =
    map { block -> if (block is BookBlock && block.showsBook(openLibraryId)) block.withReadingState(state, now) else block }

/** Returns the most recently changed status and rating among the copies of the book, or null when there are none. */
fun List<NoteBlock>.newestReadingStateOf(openLibraryId: String): ReadingState? =
    filterIsInstance<BookBlock>()
        .filter { it.showsBook(openLibraryId) }
        .map { it.readingState() }
        .maxByOrNull { it.changedAt }
