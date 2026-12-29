// The watchlist block: a named list of movies and shows.
package com.emberr.presentation.shared.editor.blockViews.movie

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
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.WatchStatus
import com.emberr.domain.model.WatchlistBlock
import com.emberr.domain.model.WatchlistFilterField
import com.emberr.domain.model.WatchlistSortKey
import com.emberr.domain.model.WatchlistView
import com.emberr.domain.model.WatchlistViewSettings
import com.emberr.domain.model.titleKey
import com.emberr.domain.movie.TitleFilterValues
import com.emberr.domain.movie.allViews
import com.emberr.domain.movie.boardStatuses
import com.emberr.domain.movie.changedWith
import com.emberr.domain.movie.newWatchlistFilter
import com.emberr.domain.movie.openViewOn
import com.emberr.domain.movie.shownIn
import com.emberr.domain.movie.viewsInOrderOf
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.BoardTicketCard
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.GalleryTicketCard
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.MovieTicketCard
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.MovieTicketLoading
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.boardTicketShape
import com.emberr.presentation.shared.editor.blockViews.rememberDeviceTableLayout
import com.emberr.presentation.shared.editor.blockViews.titleList.ShownListView
import com.emberr.presentation.shared.editor.blockViews.titleList.ShownTitleList
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleCardSelection
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListActions
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListBlock
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListKind
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListWords
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_block_watchlist
import emberr.shared.generated.resources.movie_watchlist_add_title
import emberr.shared.generated.resources.movie_watchlist_delete_watchlist
import emberr.shared.generated.resources.movie_watchlist_drop_titles_here
import emberr.shared.generated.resources.movie_watchlist_empty_hint
import emberr.shared.generated.resources.movie_watchlist_no_titles_match_filters
import emberr.shared.generated.resources.movie_watchlist_no_titles_match_search
import emberr.shared.generated.resources.movie_watchlist_no_titles_yet
import emberr.shared.generated.resources.movie_watchlist_search_placeholder
import emberr.shared.generated.resources.movie_watchlist_titles_count
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private val GalleryCellMinWidthDesktop = 150.dp
private val GalleryCellMinWidthPhone = 110.dp

private val watchlistWords = TitleListWords(
    listName = Res.string.editor_block_watchlist,
    searchPlaceholder = Res.string.movie_watchlist_search_placeholder,
    addTitle = Res.string.movie_watchlist_add_title,
    deleteList = Res.string.movie_watchlist_delete_watchlist,
    titleCount = Res.plurals.movie_watchlist_titles_count,
    noTitlesYet = Res.string.movie_watchlist_no_titles_yet,
    emptyHint = Res.string.movie_watchlist_empty_hint,
    noMatchesForSearch = Res.string.movie_watchlist_no_titles_match_search,
    noMatchesForFilters = Res.string.movie_watchlist_no_titles_match_filters,
    dropTitlesHere = Res.string.movie_watchlist_drop_titles_here
)

/** Shows a watchlist block; it needs an editor, so read-only pages leave it out. */
@Composable
fun WatchlistBlockView(
    block: WatchlistBlock,
    editor: WatchlistBlockEditor?,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    onDelete: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit = { it() }
) {
    if (editor == null) return

    val titles by remember(block.watchlistNoteId) { editor.titlesOf(block.watchlistNoteId) }.collectAsState(initial = null)
    val titleKeysInWatchlist = titles.orEmpty().mapNotNullTo(HashSet()) { it.titleKey() }
    val addingToWatchlistIds by editor.addingToWatchlistIds.collectAsState()
    val isLoadingNewTitle = block.watchlistNoteId in addingToWatchlistIds
    val lastAddedBlockId by editor.lastAddedBlockId.collectAsState()
    val kind = remember(block.watchlistNoteId) { WatchlistKind(editor.movieEditorFor(block.watchlistNoteId)) }
    val titleSearch = remember(editor) { movieTitleSearch(editor::search) }
    val deviceLayout = rememberDeviceTableLayout(block.id)
    val openView = block.openViewOn(deviceLayout)
    val watchlistAdder = remember(titleKeysInWatchlist, isLoadingNewTitle, block.watchlistNoteId) {
        WatchlistAdder(
            titleKeysInWatchlist = titleKeysInWatchlist,
            isAdding = isLoadingNewTitle,
            add = { result -> editor.addTitle(block.watchlistNoteId, result) }
        )
    }

    CompositionLocalProvider(LocalWatchlistAdder provides watchlistAdder) {
        TitleListBlock(
            list = shownWatchlist(
                block = block,
                viewsHere = block.viewsInOrderOf(deviceLayout),
                openView = openView,
                titles = titles,
                lastAddedBlockId = lastAddedBlockId
            ),
            statuses = openView.boardStatuses(),
            kind = kind,
            actions = WatchlistActions(block, openView, editor),
            titleSearch = titleSearch,
            titleKeysInList = titleKeysInWatchlist,
            onAddTitle = { result -> editor.addTitle(block.watchlistNoteId, result) },
            inSelectionMode = inSelectionMode,
            onToggleSelection = onToggleSelection,
            onDelete = onDelete,
            runAfterKeyboardCloses = runAfterKeyboardCloses,
            onSearchOpening = { editor.loadSuggestionsEarly() },
            isLoadingNewTitle = isLoadingNewTitle,
            loadingCard = { MovieTicketLoading() }
        )
    }
}

/** Describes the watchlist for the shared list block. */
@Composable
private fun shownWatchlist(
    block: WatchlistBlock,
    viewsHere: List<WatchlistViewSettings>,
    openView: WatchlistViewSettings,
    titles: List<MovieBlock>?,
    lastAddedBlockId: String?
): ShownTitleList<MovieBlock> =
    ShownTitleList(
        blockId = block.id,
        name = block.title,
        views = viewsHere.map { view -> view.shown() },
        openView = openView.shown(),
        sortNames = WatchlistSortKey.entries.map { sortKey -> sortKey.displayName() },
        chosenSortIndex = openView.sortKey.ordinal,
        sortsDescending = openView.sortsDescending,
        filterFieldNames = WatchlistFilterField.entries.map { field -> field.displayName() },
        filters = openView.filters.map { filter -> filter.shown(titles.orEmpty()) },
        titles = titles,
        lastAddedBlockId = lastAddedBlockId,
        titlesMatching = { searchText -> titles.orEmpty().shownIn(openView, searchText) }
    )

/** Describes one view for its tab. */
@Composable
private fun WatchlistViewSettings.shown(): ShownListView =
    ShownListView(id = id, name = shownListViewName(name), layout = layout, loadLimit = loadLimit)

/** Saves what the user changes in the watchlist's toolbar and menus. */
private class WatchlistActions(
    private val block: WatchlistBlock,
    private val openView: WatchlistViewSettings,
    private val editor: WatchlistBlockEditor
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
        val sortKey = WatchlistSortKey.entries[sortIndex]
        changeOpenView { it.copy(sortKey = sortKey, sortsDescending = sortKey.sortsDescendingFirst) }
    }

    /** Changes the sort direction. */
    override fun changeSortDirection(sortsDescending: Boolean) = changeOpenView { it.copy(sortsDescending = sortsDescending) }

    /** Changes how many titles load at a time. */
    override fun changeLoadLimit(loadLimit: Int) = changeOpenView { it.copy(loadLimit = loadLimit) }

    /** Adds an empty filter. */
    @OptIn(ExperimentalUuidApi::class)
    override fun addFilter(fieldIndex: Int) {
        val newFilter = newWatchlistFilter(Uuid.random().toString(), WatchlistFilterField.entries[fieldIndex])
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
    override fun removeTitles(blockIds: Set<String>) = editor.removeTitles(block.watchlistNoteId, blockIds)

    /** Ends the highlight of the title added last. */
    override fun forgetLastAddedTitle() = editor.forgetLastAddedTitle()

    /** Changes the settings of the open view. */
    private fun changeOpenView(change: (WatchlistViewSettings) -> WatchlistViewSettings) = editor.changeView(block.id, openView.id, change)
}

/** Shows movies and shows as tickets, and changes their watch status. */
private class WatchlistKind(private val movieEditor: MovieBlockEditor) : TitleListKind<MovieBlock, WatchStatus> {
    override val words = watchlistWords
    override val galleryCellMinWidth = if (isDesktopPlatform) GalleryCellMinWidthDesktop else GalleryCellMinWidthPhone

    /** Returns the watch status. */
    override fun statusOf(title: MovieBlock) = title.watchStatus

    /** Returns when the watch status or rating last changed. */
    override fun statusChangedAt(title: MovieBlock) = title.watchStateChangedAt

    /** Saves a watch status. */
    override fun changeStatus(title: MovieBlock, status: WatchStatus) = movieEditor.setWatchStatus(title, status)

    /** Saves the next watch status. */
    override fun moveToNextStatus(title: MovieBlock) = movieEditor.moveToNextWatchStatus(title)

    /** Downloads the details from TMDB again. */
    override fun refreshDetails(title: MovieBlock) {
        title.details?.let { details -> movieEditor.refreshDetails(title.id, details) }
    }

    /** Returns the watch status name. */
    @Composable
    override fun statusName(status: WatchStatus): String = status.displayName()

    /** Returns the watch status color. */
    @Composable
    override fun statusColor(status: WatchStatus): Color = status.dotColor()

    /** Shows the wide ticket, or its placeholder while the details load. */
    @Composable
    override fun ListCard(
        title: MovieBlock,
        isNewlyAdded: Boolean,
        inBlockSelectionMode: Boolean,
        onToggleBlockSelection: () -> Unit,
        onRemove: () -> Unit,
        selection: TitleCardSelection?,
        runAfterKeyboardCloses: (() -> Unit) -> Unit
    ) {
        val loadingBlockIds by movieEditor.loadingBlockIds.collectAsState()
        val details = title.details ?: return
        if (title.id in loadingBlockIds) {
            MovieTicketLoading()
            return
        }
        MovieTicketCard(
            block = title,
            details = details,
            editor = movieEditor,
            inBlockSelectionMode = inBlockSelectionMode,
            onToggleBlockSelection = onToggleBlockSelection,
            onDelete = onRemove,
            runAfterKeyboardCloses = runAfterKeyboardCloses,
            isInWatchlist = true,
            isNewlyAdded = isNewlyAdded,
            watchlistSelection = selection
        )
    }

    /** Shows the small ticket. */
    @Composable
    override fun BoardCard(title: MovieBlock, modifier: Modifier) {
        title.details?.let { details -> BoardTicketCard(block = title, details = details, modifier = modifier) }
    }

    /** Returns the small ticket's outline. */
    @Composable
    override fun boardCardShape(): Shape = boardTicketShape()

    /** Shows the tall poster ticket. */
    @Composable
    override fun GalleryCard(title: MovieBlock, width: Dp, selection: TitleCardSelection?, onStatusClick: () -> Unit, clickModifier: Modifier) {
        title.details?.let { details ->
            GalleryTicketCard(
                block = title,
                details = details,
                width = width,
                selection = selection,
                onStatusClick = onStatusClick,
                clickModifier = clickModifier
            )
        }
    }

    /** Shows the movie's details. */
    @Composable
    override fun Details(title: MovieBlock, onDismiss: () -> Unit) {
        title.details?.let { details -> MovieDetailsDialog(block = title, details = details, editor = movieEditor, onDismiss = onDismiss) }
    }
}
