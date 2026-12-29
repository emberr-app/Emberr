// The actions of the reading list block: its views, its books, and each book's status.
package com.emberr.presentation.shared.editor.blockViews.book

import com.emberr.domain.book.BookTitleSource
import com.emberr.domain.book.newViewWithLayout
import com.emberr.domain.book.showsBook
import com.emberr.domain.book.viewsInOrderOf
import com.emberr.domain.book.withReadingStateOnAllCopiesOf
import com.emberr.domain.book.withViewAdded
import com.emberr.domain.book.withViewAddedAfter
import com.emberr.domain.book.withViewChanged
import com.emberr.domain.book.withViewRemoved
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookSearchResult
import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.ReadingListViewSettings
import com.emberr.domain.model.ReadingState
import com.emberr.domain.model.WatchlistView
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.table.DeviceTableLayoutStore
import com.emberr.domain.util.media.WebImageFetcher
import com.emberr.domain.util.sync.SyncCoordinator
import com.emberr.presentation.shared.components.text.VIEW_COPY_SUFFIX
import com.emberr.presentation.shared.editor.blockViews.titleList.ListTitleStore
import com.emberr.presentation.shared.editor.blockViews.titleList.showNewView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Carries out what the user does in a reading list block. */
@OptIn(ExperimentalUuidApi::class)
class ReadingListBlockEditor(
    private val repository: NoteRepository,
    private val titleSource: BookTitleSource,
    private val webImageFetcher: WebImageFetcher,
    private val appScope: CoroutineScope,
    private val deviceTableLayoutStore: DeviceTableLayoutStore,
    private val changeReadingListBlock: (blockId: String, change: (ReadingListBlock) -> ReadingListBlock) -> Unit
) {
    private val bookEditorsByReadingListId = mutableMapOf<String, BookBlockEditor>()
    private val titleStore = ListTitleStore(repository, appScope)

    /** The book added a moment ago, so the reading list can highlight it. */
    val lastAddedBlockId: StateFlow<String?> = titleStore.lastAddedBlockId

    /** Searches books by title, author or ISBN; an empty query gives this week's popular books. */
    suspend fun search(query: String): List<BookSearchResult> = titleSource.search(query)

    /** Loads the popular books before the search opens, so they show sooner. */
    fun loadSuggestionsEarly() {
        // Runs in the background; when it fails, the search tries again itself.
        appScope.launch { titleSource.search("") }
    }

    /** Follows the books in a reading list. */
    fun booksOf(readingListNoteId: String): Flow<List<BookBlock>> =
        titleStore.liveTitlesOf(readingListNoteId).map { titles -> titles.filterIsInstance<BookBlock>().filter { it.details != null } }

    /** Returns the editor that changes books inside a reading list. */
    fun bookEditorFor(readingListNoteId: String): BookBlockEditor =
        bookEditorsByReadingListId.getOrPut(readingListNoteId) {
            BookBlockEditor(titleSource, webImageFetcher, appScope, hostFor(readingListNoteId))
        }

    /** Renames the reading list. */
    fun rename(blockId: String, title: String) {
        changeReadingListBlock(blockId) { block -> block.copy(title = title) }
    }

    /** Opens a view on this device. */
    fun showView(blockId: String, viewId: String) {
        deviceTableLayoutStore.setActiveViewId(blockId, viewId)
    }

    /** Saves the order of the view tabs on this device. */
    fun reorderViews(blockId: String, viewIds: List<String>) {
        deviceTableLayoutStore.setViewOrder(blockId, viewIds)
    }

    /** Adds a view with the chosen layout and opens it. */
    fun addView(block: ReadingListBlock, layout: WatchlistView) {
        val newView = block.newViewWithLayout(layout, Uuid.random().toString())
        val viewIdsHere = viewIdsInOrder(block)
        changeReadingListBlock(block.id) { it.withViewAdded(newView) }
        deviceTableLayoutStore.showNewView(block.id, viewIdsHere, newView.id)
    }

    /** Copies a view and opens the copy. */
    fun duplicateView(block: ReadingListBlock, view: ReadingListViewSettings) {
        val copy = view.copy(id = Uuid.random().toString(), name = view.name + VIEW_COPY_SUFFIX)
        val viewIdsHere = viewIdsInOrder(block)
        changeReadingListBlock(block.id) { it.withViewAddedAfter(copy, view.id) }
        deviceTableLayoutStore.showNewView(block.id, viewIdsHere, copy.id, afterViewId = view.id)
    }

    /** Deletes a view. */
    fun removeView(blockId: String, viewId: String) {
        changeReadingListBlock(blockId) { it.withViewRemoved(viewId) }
    }

    /** Changes a view's settings. */
    fun changeView(blockId: String, viewId: String, change: (ReadingListViewSettings) -> ReadingListViewSettings) {
        changeReadingListBlock(blockId) { it.withViewChanged(viewId, change) }
    }

    /** Ends the highlight of the book added last. */
    fun forgetLastAddedBook() {
        titleStore.forgetLastAddedTitle()
    }

    /** Shows the chosen book in the list at once, then fills in the rest; a book already in the list is not added again. */
    fun addBook(readingListNoteId: String, result: BookSearchResult) {
        val bookEditor = bookEditorFor(readingListNoteId)
        // Runs in the app's scope so the book is added even when the note is closed right away.
        appScope.launch {
            val linkedState = newestReadingState(readingListNoteId, result.details.openLibraryId)
            val now = System.currentTimeMillis()
            val newBook = BookBlock(id = Uuid.random().toString(), updatedAt = now).withChosenBook(result.details, linkedState, now)
            var isAlreadyInList = false
            titleStore.changeTitles(readingListNoteId) { blocks, _ ->
                isAlreadyInList = blocks.any { it.showsBook(result.details.openLibraryId) }
                if (isAlreadyInList) {
                    blocks
                } else {
                    titleStore.rememberLastAddedTitle(newBook.id)
                    blocks + newBook
                }
            }
            if (isAlreadyInList) return@launch
            bookEditor.finishAddedBook(newBook.id, result.details)
        }
    }

    /** Removes books from the reading list. */
    fun removeBooks(readingListNoteId: String, blockIds: Set<String>) {
        titleStore.removeTitles(readingListNoteId, blockIds)
    }

    /** Returns the ids of the views in the order of their tabs on this device. */
    private fun viewIdsInOrder(block: ReadingListBlock): List<String> =
        block.viewsInOrderOf(deviceTableLayoutStore.currentLayoutOf(block.id)).map { it.id }

    /** Saves changes to a book in the reading list's hidden note. */
    private fun hostFor(readingListNoteId: String): BookBlockHost = object : BookBlockHost {
        /** Changes one book and marks it as edited, unless the change left it the same. */
        override fun changeBookBlock(blockId: String, change: (BookBlock) -> BookBlock) {
            // Runs in the app's scope so the change is saved even when the note is closed right away.
            appScope.launch {
                titleStore.changeTitles(readingListNoteId) { blocks, now ->
                    blocks.map { block ->
                        val changedBlock = if (block.id == blockId && block is BookBlock) change(block) else block
                        if (changedBlock is BookBlock && changedBlock != block) changedBlock.copy(updatedAt = now) else block
                    }
                }
            }
        }

        /** Updates the book in this list, then its copies in other notes. */
        override fun applyReadingStateToBook(blockId: String, state: ReadingState) {
            // Runs in the app's scope so the other notes are updated even when this one is closed right away.
            appScope.launch {
                val blocks = repository.getNoteContent(readingListNoteId)?.blocks.orEmpty()
                val openLibraryId = (blocks.firstOrNull { it.id == blockId } as? BookBlock)?.details?.openLibraryId ?: return@launch
                titleStore.changeTitles(readingListNoteId) { blocksNow, now ->
                    blocksNow.withReadingStateOnAllCopiesOf(openLibraryId, state, now)
                }
                val spaceId = repository.getNoteById(readingListNoteId)?.spaceId ?: return@launch
                val changedBlockIds = blocks.filter { it.showsBook(openLibraryId) }.mapTo(HashSet()) { it.id }
                SyncCoordinator.mutex.withLock {
                    repository.shareReadingStateWithOtherNotes(spaceId, openLibraryId, state, changedBlockIds)
                }
            }
        }

        /** Looks through the whole space, this list included. */
        override suspend fun newestReadingStateInThisSpace(openLibraryId: String): ReadingState? =
            newestReadingState(readingListNoteId, openLibraryId)
    }

    /** Finds the newest status and rating the book already has in the space. */
    private suspend fun newestReadingState(readingListNoteId: String, openLibraryId: String): ReadingState? {
        val spaceId = repository.getNoteById(readingListNoteId)?.spaceId ?: return null
        return repository.findNewestReadingState(spaceId, openLibraryId)
    }
}
