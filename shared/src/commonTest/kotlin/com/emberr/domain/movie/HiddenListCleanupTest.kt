// Checks when the hidden notes of removed watchlists and reading lists may be deleted.
package com.emberr.domain.movie

import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.WatchlistBlock
import kotlin.test.Test
import kotlin.test.assertEquals

/** Makes sure the cleanup never deletes a list that a note still shows. */
class HiddenListCleanupTest {

    private val now = 100L * 24 * 60 * 60 * 1000
    private val longAgo = now - HiddenListCleanup.DELETED_BLOCK_GRACE_PERIOD_MILLIS
    private val yesterday = now - 24L * 60 * 60 * 1000

    /** Only the watchlist whose every block was removed past the grace period is deleted. */
    @Test
    fun aWatchlistIsDeletedOnlyWhenEveryBlockShowingItWasRemovedLongEnoughAgo() {
        val blocks = listOf(
            WatchlistBlock(id = "kept-copy", watchlistNoteId = "still-shown", isDeleted = true, updatedAt = longAgo),
            WatchlistBlock(id = "live", watchlistNoteId = "still-shown", isDeleted = false, updatedAt = longAgo),
            WatchlistBlock(id = "removed-yesterday", watchlistNoteId = "recently-removed", isDeleted = true, updatedAt = yesterday),
            WatchlistBlock(id = "removed-long-ago", watchlistNoteId = "removed-long-ago", isDeleted = true, updatedAt = longAgo)
        )

        assertEquals(setOf("removed-long-ago"), HiddenListCleanup.listNotesToDelete(blocks, now))
    }

    /** A reading list survives while any note shows it, and goes once every block was removed long ago. */
    @Test
    fun aReadingListIsDeletedOnlyWhenEveryBlockShowingItWasRemovedLongEnoughAgo() {
        val blocks = listOf(
            ReadingListBlock(id = "kept-copy", readingListNoteId = "still-shown", isDeleted = true, updatedAt = longAgo),
            ReadingListBlock(id = "live", readingListNoteId = "still-shown", isDeleted = false, updatedAt = longAgo),
            ReadingListBlock(id = "removed-long-ago", readingListNoteId = "removed-long-ago", isDeleted = true, updatedAt = longAgo)
        )

        assertEquals(setOf("removed-long-ago"), HiddenListCleanup.listNotesToDelete(blocks, now))
    }
}
