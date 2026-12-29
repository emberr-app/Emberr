// Replaces watchlists and reading lists with a heading and their titles, so exports show what is inside them.
package com.emberr.domain.movie

import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.HeadingBlock
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.WatchlistBlock
import com.emberr.domain.model.hiddenListNoteIdOrNull
import com.emberr.domain.model.withIndentationLevel
import com.emberr.domain.repository.NoteRepository

private const val LIST_HEADING_LEVEL = 3

/** Puts a heading and the chosen movies or books in place of every list; other blocks stay as they are. */
suspend fun List<NoteBlock>.withWatchlistsAndReadingListsExpanded(repository: NoteRepository): List<NoteBlock> =
    flatMap { block ->
        val listNoteId = block.hiddenListNoteIdOrNull()
        if (listNoteId == null || block.isDeleted) {
            listOf(block)
        } else {
            val titles = repository.getNoteContent(listNoteId)?.blocks.orEmpty().filter { it.isChosenTitle() }
            listOf(headingOf(block)) + titles.map { it.withIndentationLevel(block.indentationLevel) }
        }
    }

/** Whether this is a movie or book that is not deleted and has its details filled in. */
private fun NoteBlock.isChosenTitle(): Boolean = when (this) {
    is MovieBlock -> !isDeleted && details != null
    is BookBlock -> !isDeleted && details != null
    else -> false
}

/** Makes the heading that names an exported list, in English when the list has no name. */
private fun headingOf(listBlock: NoteBlock): HeadingBlock {
    val listName = when (listBlock) {
        is WatchlistBlock -> listBlock.title.ifBlank { "Watchlist" }
        is ReadingListBlock -> listBlock.title.ifBlank { "Reading list" }
        else -> ""
    }
    return HeadingBlock(
        id = listBlock.id,
        text = listName,
        level = LIST_HEADING_LEVEL,
        indentationLevel = listBlock.indentationLevel
    )
}
