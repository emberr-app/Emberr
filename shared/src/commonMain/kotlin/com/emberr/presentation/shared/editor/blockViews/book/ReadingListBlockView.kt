// The reading list block: a named list of books.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.book.allViews
import com.emberr.domain.book.boardStatuses
import com.emberr.domain.book.changedWith
import com.emberr.domain.book.newReadingListFilter
import com.emberr.domain.book.openViewOn
import com.emberr.domain.book.shownIn
import com.emberr.domain.book.viewsInOrderOf
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.ReadingListFilterField
import com.emberr.domain.model.ReadingListSortKey
import com.emberr.domain.model.ReadingListViewSettings
import com.emberr.domain.model.ReadingStatus
import com.emberr.domain.model.WatchlistView
import com.emberr.domain.movie.TitleFilterValues
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.blockViews.titleList.ShownListView
import com.emberr.presentation.shared.editor.blockViews.titleList.ShownTitleList
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleCardSelection
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListActions
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListBlock
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListKind
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListWords
import com.emberr.presentation.shared.editor.blockViews.movie.shownListViewName
import com.emberr.presentation.shared.editor.blockViews.rememberDeviceTableLayout
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book_add_book
import emberr.shared.generated.resources.book_count
import emberr.shared.generated.resources.book_list_delete
import emberr.shared.generated.resources.book_list_drop_books_here
import emberr.shared.generated.resources.book_list_empty_hint
import emberr.shared.generated.resources.book_list_no_books_match_filters
import emberr.shared.generated.resources.book_list_no_books_match_search
import emberr.shared.generated.resources.book_list_no_books_yet
import emberr.shared.generated.resources.book_list_search_placeholder
import emberr.shared.generated.resources.editor_block_reading_list
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private val GalleryCellMinWidthDesktop = 180.dp
private val GalleryCellMinWidthPhone = 140.dp
internal val ReadingListGalleryCellMinWidth = if (isDesktopPlatform) GalleryCellMinWidthDesktop else GalleryCellMinWidthPhone

internal val readingListWords = TitleListWords(
    listName = Res.string.editor_block_reading_list,
    searchPlaceholder = Res.string.book_list_search_placeholder,
    addTitle = Res.string.book_add_book,
    deleteList = Res.string.book_list_delete,
    titleCount = Res.plurals.book_count,
    noTitlesYet = Res.string.book_list_no_books_yet,
    emptyHint = Res.string.book_list_empty_hint,
    noMatchesForSearch = Res.string.book_list_no_books_match_search,
    noMatchesForFilters = Res.string.book_list_no_books_match_filters,
    dropTitlesHere = Res.string.book_list_drop_books_here
)

/** Shows a reading list block; it needs an editor, so read-only pages leave it out. */
@Composable
fun ReadingListBlockView(
    block: ReadingListBlock,
    editor: ReadingListBlockEditor?,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    onDelete: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit = { it() }
) {
    if (editor == null) return

    val books by remember(block.readingListNoteId) { editor.booksOf(block.readingListNoteId) }.collectAsState(initial = null)
    val lastAddedBlockId by editor.lastAddedBlockId.collectAsState()
    val kind = remember(block.readingListNoteId) { ReadingListKind(editor.bookEditorFor(block.readingListNoteId)) }
    val titleSearch = remember(editor) { bookTitleSearch(editor::search) }
    val deviceLayout = rememberDeviceTableLayout(block.id)
    val openView = block.openViewOn(deviceLayout)

    val bookIdsInList = books.orEmpty().mapNotNullTo(HashSet()) { it.details?.openLibraryId }
    val readingListAdder = remember(editor, bookIdsInList, block.readingListNoteId) {
        ReadingListAdder(bookIdsInList = bookIdsInList, add = { result -> editor.addBook(block.readingListNoteId, result) })
    }

    CompositionLocalProvider(LocalReadingListAdder provides readingListAdder) {
        TitleListBlock(
            list = shownReadingList(
                block = block,
                viewsHere = block.viewsInOrderOf(deviceLayout),
                openView = openView,
                books = books,
                lastAddedBlockId = lastAddedBlockId
            ),
            statuses = openView.boardStatuses(),
            kind = kind,
            actions = ReadingListActions(block, openView, editor),
            titleSearch = titleSearch,
            titleKeysInList = bookIdsInList,
            onAddTitle = { result -> editor.addBook(block.readingListNoteId, result) },
            inSelectionMode = inSelectionMode,
            onToggleSelection = onToggleSelection,
            onDelete = onDelete,
            runAfterKeyboardCloses = runAfterKeyboardCloses,
            onSearchOpening = { editor.loadSuggestionsEarly() }
        )
    }
}

/** Describes the reading list for the shared list block. */
@Composable
private fun shownReadingList(
    block: ReadingListBlock,
    viewsHere: List<ReadingListViewSettings>,
    openView: ReadingListViewSettings,
    books: List<BookBlock>?,
    lastAddedBlockId: String?
): ShownTitleList<BookBlock> =
    ShownTitleList(
        blockId = block.id,
        name = block.title,
        views = viewsHere.map { view -> view.shown() },
        openView = openView.shown(),
        sortNames = ReadingListSortKey.entries.map { sortKey -> sortKey.displayName() },
        chosenSortIndex = openView.sortKey.ordinal,
        sortsDescending = openView.sortsDescending,
        filterFieldNames = ReadingListFilterField.entries.map { field -> field.displayName() },
        filters = openView.filters.map { filter -> filter.shown(books.orEmpty()) },
        titles = books,
        lastAddedBlockId = lastAddedBlockId,
        titlesMatching = { searchText -> books.orEmpty().shownIn(openView, searchText) }
    )

/** Describes one view for its tab. */
@Composable
private fun ReadingListViewSettings.shown(): ShownListView =
    ShownListView(id = id, name = shownListViewName(name), layout = layout, loadLimit = loadLimit)

/** Saves what the user changes in the reading list's toolbar and menus. */
private class ReadingListActions(
    private val block: ReadingListBlock,
    private val openView: ReadingListViewSettings,
    private val editor: ReadingListBlockEditor
) : TitleListActions {
    /** Renames the list. */
    override fun rename(name: String) = editor.rename(block.id, name)

    /** Opens a view on this device. */
    override fun showView(viewId: String) = editor.showView(block.id, viewId)

    /** Saves the order of the view tabs on this device. */
    override fun reorderViews(viewIds: List<String>) = editor.reorderViews(block.id, viewIds)

    /** Adds a view and opens it. */
    override fun addView(layout: WatchlistView) = editor.addView(block, layout)

    /** Copies a view and opens the copy. */
    override fun duplicateView(viewId: String) {
        block.allViews().firstOrNull { it.id == viewId }?.let { view -> editor.duplicateView(block, view) }
    }

    /** Renames a view. */
    override fun renameView(viewId: String, name: String) = editor.changeView(block.id, viewId) { it.copy(name = name) }

    /** Deletes a view. */
    override fun removeView(viewId: String) = editor.removeView(block.id, viewId)

    /** Sorts by another key, in the direction that suits it. */
    override fun sortBy(sortIndex: Int) {
        val sortKey = ReadingListSortKey.entries[sortIndex]
        changeOpenView { it.copy(sortKey = sortKey, sortsDescending = sortKey.sortsDescendingFirst) }
    }

    /** Changes the sort direction. */
    override fun changeSortDirection(sortsDescending: Boolean) = changeOpenView { it.copy(sortsDescending = sortsDescending) }

    /** Changes how many titles load at a time. */
    override fun changeLoadLimit(loadLimit: Int) = changeOpenView { it.copy(loadLimit = loadLimit) }

    /** Adds an empty filter. */
    @OptIn(ExperimentalUuidApi::class)
    override fun addFilter(fieldIndex: Int) {
        val newFilter = newReadingListFilter(Uuid.random().toString(), ReadingListFilterField.entries[fieldIndex])
        changeOpenView { view -> view.copy(filters = view.filters + newFilter) }
    }

    /** Changes one filter. */
    override fun changeFilter(filterId: String, change: (TitleFilterValues) -> TitleFilterValues) = changeOpenView { view ->
        view.copy(filters = view.filters.map { filter -> if (filter.id == filterId) filter.changedWith(change) else filter })
    }

    /** Removes one filter. */
    override fun removeFilter(filterId: String) = changeOpenView { view -> view.copy(filters = view.filters.filter { it.id != filterId }) }

    /** Removes every filter. */
    override fun clearFilters() = changeOpenView { it.copy(filters = emptyList()) }

    /** Removes titles from the list. */
    override fun removeTitles(blockIds: Set<String>) = editor.removeBooks(block.readingListNoteId, blockIds)

    /** Ends the highlight of the title added last. */
    override fun forgetLastAddedTitle() = editor.forgetLastAddedBook()

    /** Changes the settings of the open view. */
    private fun changeOpenView(change: (ReadingListViewSettings) -> ReadingListViewSettings) = editor.changeView(block.id, openView.id, change)
}

/** Shows books as tickets, and changes their reading status. */
private class ReadingListKind(private val bookEditor: BookBlockEditor) : TitleListKind<BookBlock, ReadingStatus> {
    override val words = readingListWords
    override val galleryCellMinWidth = ReadingListGalleryCellMinWidth

    /** Returns the reading status. */
    override fun statusOf(title: BookBlock) = title.readingStatus

    /** Returns when the reading status or rating last changed. */
    override fun statusChangedAt(title: BookBlock) = title.readingStateChangedAt

    /** Saves a reading status. */
    override fun changeStatus(title: BookBlock, status: ReadingStatus) = bookEditor.setReadingStatus(title, status)

    /** Saves the next reading status. */
    override fun moveToNextStatus(title: BookBlock) = bookEditor.moveToNextReadingStatus(title)

    /** Downloads the description and cover again. */
    override fun refreshDetails(title: BookBlock) {
        title.details?.let { details -> bookEditor.refreshDetails(title.id, details) }
    }

    /** Returns the reading status name. */
    @Composable
    override fun statusName(status: ReadingStatus): String = status.displayName()

    /** Returns the reading status color. */
    @Composable
    override fun statusColor(status: ReadingStatus): Color = status.dotColor()

    /** Shows the wide ticket card. */
    @Composable
    override fun ListCard(
        title: BookBlock,
        isNewlyAdded: Boolean,
        inBlockSelectionMode: Boolean,
        onToggleBlockSelection: () -> Unit,
        onRemove: () -> Unit,
        selection: TitleCardSelection?,
        runAfterKeyboardCloses: (() -> Unit) -> Unit
    ) {
        title.details?.let { details ->
            BookTicketCard(
                block = title,
                details = details,
                editor = bookEditor,
                inBlockSelectionMode = inBlockSelectionMode,
                onToggleBlockSelection = onToggleBlockSelection,
                onDelete = onRemove,
                runAfterKeyboardCloses = runAfterKeyboardCloses,
                isInReadingList = true,
                isNewlyAdded = isNewlyAdded,
                listSelection = selection
            )
        }
    }

    /** Shows the small ticket card. */
    @Composable
    override fun BoardCard(title: BookBlock, modifier: Modifier) {
        title.details?.let { details -> BookBoardCard(block = title, details = details, modifier = modifier) }
    }

    /** Returns the small card's outline. */
    @Composable
    override fun boardCardShape(): Shape = BookTicketShape

    /** Shows the tall cover card. */
    @Composable
    override fun GalleryCard(title: BookBlock, width: Dp, selection: TitleCardSelection?, onStatusClick: () -> Unit, clickModifier: Modifier) {
        title.details?.let { details ->
            BookGalleryCard(
                block = title,
                details = details,
                width = width,
                selection = selection,
                onStatusClick = onStatusClick,
                clickModifier = clickModifier
            )
        }
    }

    /** Shows the book's details. */
    @Composable
    override fun Details(title: BookBlock, onDismiss: () -> Unit) {
        title.details?.let { details -> BookDetailsDialog(block = title, details = details, editor = bookEditor, onDismiss = onDismiss) }
    }
}
