// The watchlist block: a named list of movies and shows with views, filters and search.
package com.emberr.presentation.shared.editor.blockViews.movie

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.WatchlistBlock
import com.emberr.domain.model.WatchlistView
import com.emberr.domain.model.WatchlistViewSettings
import com.emberr.domain.model.titleKey
import com.emberr.domain.movie.boardStatuses
import com.emberr.domain.movie.openViewOn
import com.emberr.domain.movie.shownIn
import com.emberr.domain.movie.takeLoaded
import com.emberr.domain.movie.viewsInOrderOf
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.components.buttons.LoadMoreButton
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.editor.DefaultBlockShape
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.MovieTicketCard
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.MovieTicketLoading
import com.emberr.presentation.shared.editor.blockViews.rememberDeviceTableLayout
import com.emberr.presentation.shared.editor.hidesEditorToolbarWhileFocused
import com.emberr.presentation.shared.editor.move.WithoutBlockGutterLine
import com.emberr.presentation.shared.editor.move.marksBlockGutterLine
import kotlinx.coroutines.delay
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import emberr.shared.generated.resources.editor_block_watchlist
import emberr.shared.generated.resources.movie_watchlist_clear_filters
import emberr.shared.generated.resources.movie_watchlist_clear_search
import emberr.shared.generated.resources.movie_watchlist_empty_hint
import emberr.shared.generated.resources.movie_watchlist_no_titles_match_filters
import emberr.shared.generated.resources.movie_watchlist_no_titles_match_search
import emberr.shared.generated.resources.movie_watchlist_no_titles_yet
import emberr.shared.generated.resources.movie_watchlist_search_placeholder
import emberr.shared.generated.resources.Res
import org.jetbrains.compose.resources.stringResource

private const val NEW_TITLE_HIGHLIGHT_MILLIS = 1_200L
private const val TITLE_RESIZE_MILLIS = 260
private const val TITLE_FADE_MILLIS = 220
private const val TITLE_FADE_DELAY_MILLIS = 80
private const val ALL_TITLES_GROUP = "all"

/** Shows a watchlist block: its title, toolbar, filters, title search and the titles in the open view. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalUuidApi::class)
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

    val pinnableContainer = LocalPinnableContainer.current
    // Keeps the watchlist composed while scrolled off screen, and lets it go when it leaves the note.
    DisposableEffect(pinnableContainer) {
        val keepComposedWhileOffScreen = pinnableContainer?.pin()
        onDispose { keepComposedWhileOffScreen?.release() }
    }

    val titles by remember(block.watchlistNoteId) { editor.titlesOf(block.watchlistNoteId) }.collectAsState(initial = null)
    val titleKeysInWatchlist = titles.orEmpty().mapNotNullTo(HashSet()) { it.titleKey() }
    val addingToWatchlistIds by editor.addingToWatchlistIds.collectAsState()
    val lastAddedBlockId by editor.lastAddedBlockId.collectAsState()
    val movieEditor = remember(block.watchlistNoteId) { editor.movieEditorFor(block.watchlistNoteId) }
    var isAddingTitle by remember { mutableStateOf(false) }
    var isSearchSheetOpen by remember { mutableStateOf(false) }
    var searchFocusNonce by remember { mutableStateOf<String?>(null) }
    val isLoadingNewTitle = block.watchlistNoteId in addingToWatchlistIds
    val titleSelection = remember(block.watchlistNoteId) { WatchlistSelection() }
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    val deviceLayout = rememberDeviceTableLayout(block.id)
    val viewsHere = block.viewsInOrderOf(deviceLayout)
    val openView = block.openViewOn(deviceLayout)
    val titleIdsAddedHere = remember(block.watchlistNoteId) { mutableStateListOf<String>() }
    val loadedTitleCounts = remember(openView.id, openView.loadLimit) { mutableStateMapOf<String, Int>() }

    /** Returns how many titles a group shows before its Load more button. */
    fun loadedTitleCountOf(groupKey: String): Int = loadedTitleCounts[groupKey] ?: openView.loadLimit

    /** Shows one more page of titles in a group. */
    fun loadMoreTitles(groupKey: String) {
        loadedTitleCounts[groupKey] = loadedTitleCountOf(groupKey) + openView.loadLimit
    }

    /** Hides the search field and clears what was typed. */
    fun closeSearch() {
        isSearchOpen = false
        searchText = ""
    }

    KmpBackHandler(enabled = titleSelection.isSelecting) { titleSelection.stop() }

    // Ends title selection on the board view or when the note's block selection starts.
    LaunchedEffect(openView.layout, inSelectionMode) {
        if (openView.layout == WatchlistView.BOARD || inSelectionMode) titleSelection.stop()
    }

    // Unselects titles that the open view or the search no longer shows.
    LaunchedEffect(titles, openView, searchText) {
        titleSelection.keepOnly(titles.orEmpty().shownIn(openView, searchText).map { it.id })
    }

    // Puts the cursor in the search field one frame after it opens.
    LaunchedEffect(isSearchOpen) {
        if (!isSearchOpen) return@LaunchedEffect
        withFrameNanos { }
        runCatching { searchFocusRequester.requestFocus() }
    }

    /** Opens the title search: inline on desktop, as a sheet on phones; while selecting blocks it selects this one. */
    fun startAddingTitle() {
        if (inSelectionMode) {
            onToggleSelection()
            return
        }
        editor.loadSuggestionsEarly()
        if (isDesktopPlatform) {
            isAddingTitle = true
            searchFocusNonce = Uuid.random().toString()
        } else {
            isSearchSheetOpen = true
        }
    }

    // Keeps a just-added title in view and ends its highlight after a moment.
    LaunchedEffect(lastAddedBlockId) {
        val addedTitleId = lastAddedBlockId ?: return@LaunchedEffect
        if (addedTitleId !in titleIdsAddedHere) titleIdsAddedHere += addedTitleId
        delay(NEW_TITLE_HIGHLIGHT_MILLIS)
        editor.forgetLastAddedTitle()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (inSelectionMode) onToggleSelection() }
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        WatchlistHeader(
            block = block,
            inSelectionMode = inSelectionMode,
            onToggleSelection = onToggleSelection,
            onRename = { title -> editor.rename(block.id, title) }
        )
        WatchlistToolbar(
            block = block,
            views = viewsHere,
            openView = openView,
            titles = titles.orEmpty(),
            editor = editor,
            isEnabled = !inSelectionMode,
            isSearchActive = searchText.isNotBlank(),
            onSearchClick = { if (isSearchOpen) closeSearch() else isSearchOpen = true },
            onAddTitle = { runAfterKeyboardCloses { startAddingTitle() } },
            onDelete = onDelete,
            runAfterKeyboardCloses = runAfterKeyboardCloses
        )
        if (isSearchOpen) {
            MovieSearchField(
                query = searchText,
                onQueryChange = { searchText = it },
                onClose = { closeSearch() },
                onSearchAction = {},
                placeholder = stringResource(Res.string.movie_watchlist_search_placeholder),
                fieldModifier = Modifier
                    .focusRequester(searchFocusRequester)
                    .hidesEditorToolbarWhileFocused()
                    .onPreviewKeyEvent { event ->
                        val isEscapePress = event.key == Key.Escape && event.type == KeyEventType.KeyDown
                        if (isEscapePress) closeSearch()
                        isEscapePress
                    }
            )
        }
        WatchlistFilterChips(block = block, openView = openView, editor = editor, isEnabled = !inSelectionMode)
        if (titleSelection.isSelecting) {
            WatchlistSelectionBar(
                selectedCount = titleSelection.selectedTitleIds.size,
                onRefresh = {
                    titles.orEmpty()
                        .filter { titleSelection.isSelected(it.id) }
                        .forEach { title -> title.details?.let { movieEditor.refreshDetails(title.id, it) } }
                    titleSelection.stop()
                },
                onRemove = {
                    editor.removeTitles(block.watchlistNoteId, titleSelection.selectedTitleIds)
                    titleSelection.stop()
                },
                onClear = titleSelection::stop
            )
        }

        if (isAddingTitle) {
            MovieSearchBox(
                search = editor::search,
                onChoose = { result ->
                    editor.addTitle(block.watchlistNoteId, result)
                    isAddingTitle = false
                },
                focusRequestNonce = searchFocusNonce,
                excludedTitleKeys = titleKeysInWatchlist,
                onClose = { isAddingTitle = false }
            )
        }

        MovieSearchSheet(
            expanded = isSearchSheetOpen,
            search = editor::search,
            excludedTitleKeys = titleKeysInWatchlist,
            onChoose = { result -> editor.addTitle(block.watchlistNoteId, result) },
            onDismiss = { isSearchSheetOpen = false }
        )

        AnimatedVisibility(
            visible = isLoadingNewTitle,
            enter = expandVertically(tween(TITLE_RESIZE_MILLIS)) + fadeIn(tween(TITLE_FADE_MILLIS)),
            exit = shrinkVertically(tween(TITLE_RESIZE_MILLIS)) + fadeOut(tween(TITLE_FADE_MILLIS))
        ) {
            MovieTicketLoading()
        }

        val watchlistAdder = remember(titleKeysInWatchlist, isLoadingNewTitle, block.watchlistNoteId) {
            WatchlistAdder(
                titleKeysInWatchlist = titleKeysInWatchlist,
                isAdding = isLoadingNewTitle,
                add = { result -> editor.addTitle(block.watchlistNoteId, result) }
            )
        }
        CompositionLocalProvider(LocalWatchlistAdder provides watchlistAdder) {
            WithoutBlockGutterLine {
                WatchlistTitles(
                    block = block,
                    openView = openView,
                    titles = titles,
                    searchText = searchText,
                    isAddingTitle = isAddingTitle || isLoadingNewTitle,
                    editor = editor,
                    movieEditor = movieEditor,
                    titleSelection = titleSelection,
                    lastAddedBlockId = lastAddedBlockId,
                    titleIdsAddedHere = titleIdsAddedHere,
                    inSelectionMode = inSelectionMode,
                    onToggleSelection = onToggleSelection,
                    loadedCountOf = { groupKey -> loadedTitleCountOf(groupKey) },
                    onLoadMore = { groupKey -> loadMoreTitles(groupKey) },
                    onAddTitle = { startAddingTitle() },
                    onClearSearch = { closeSearch() },
                    runAfterKeyboardCloses = runAfterKeyboardCloses
                )
            }
        }
    }
}

@Composable
private fun WatchlistTitles(
    block: WatchlistBlock,
    openView: WatchlistViewSettings,
    titles: List<MovieBlock>?,
    searchText: String,
    isAddingTitle: Boolean,
    editor: WatchlistBlockEditor,
    movieEditor: MovieBlockEditor,
    titleSelection: WatchlistSelection,
    lastAddedBlockId: String?,
    titleIdsAddedHere: List<String>,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    loadedCountOf: (groupKey: String) -> Int,
    onLoadMore: (groupKey: String) -> Unit,
    onAddTitle: () -> Unit,
    onClearSearch: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    val shownTitles = titles.orEmpty().shownIn(openView, searchText)
    val titlesUpToLimit = shownTitles.takeLoaded(loadedCountOf(ALL_TITLES_GROUP), titleIdsAddedHere)
    val titleIdsUpToLimit = titlesUpToLimit.map { it.id }
    when {
        titles == null -> Unit
        titles.isEmpty() && !isAddingTitle -> WatchlistEmptyState(onAddTitle = onAddTitle)
        shownTitles.isEmpty() && titles.isNotEmpty() && searchText.isNotBlank() -> WatchlistNoMatches(
            message = stringResource(Res.string.movie_watchlist_no_titles_match_search, searchText.trim()),
            clearLabel = stringResource(Res.string.movie_watchlist_clear_search),
            onClear = onClearSearch
        )
        shownTitles.isEmpty() && titles.isNotEmpty() -> WatchlistNoMatches(
            message = stringResource(Res.string.movie_watchlist_no_titles_match_filters),
            clearLabel = stringResource(Res.string.movie_watchlist_clear_filters),
            onClear = { editor.changeView(block.id, openView.id) { it.copy(filters = emptyList()) } }
        )
        openView.layout == WatchlistView.BOARD -> WatchlistBoard(
            titles = shownTitles,
            statuses = openView.boardStatuses(),
            movieEditor = movieEditor,
            inSelectionMode = inSelectionMode,
            onToggleSelection = onToggleSelection,
            loadedCountOf = { status -> loadedCountOf(status.name) },
            onLoadMore = { status -> onLoadMore(status.name) },
            alwaysShownTitleIds = titleIdsAddedHere
        )
        openView.layout == WatchlistView.GALLERY -> WatchlistGallery(
            titles = titlesUpToLimit,
            movieEditor = movieEditor,
            inSelectionMode = inSelectionMode,
            onToggleSelection = onToggleSelection,
            titleSelection = titleSelection
        )
        else -> titlesUpToLimit.forEach { title ->
            key(title.id) {
                val isNewlyAdded = title.id == lastAddedBlockId
                val appearance = remember { MutableTransitionState(!isNewlyAdded).apply { targetState = true } }
                AnimatedVisibility(
                    visibleState = appearance,
                    enter = expandVertically(tween(TITLE_RESIZE_MILLIS)) + fadeIn(tween(TITLE_FADE_MILLIS, delayMillis = TITLE_FADE_DELAY_MILLIS))
                ) {
                    WatchlistTitle(
                        title = title,
                        movieEditor = movieEditor,
                        isNewlyAdded = isNewlyAdded,
                        inSelectionMode = inSelectionMode,
                        onToggleSelection = onToggleSelection,
                        onRemove = { editor.removeTitle(block.watchlistNoteId, title.id) },
                        selection = if (inSelectionMode) null else titleSelection.forTitle(title.id, titleIdsUpToLimit),
                        runAfterKeyboardCloses = runAfterKeyboardCloses
                    )
                }
            }
        }
    }
    if (openView.layout != WatchlistView.BOARD && titlesUpToLimit.size < shownTitles.size) {
        LoadMoreButton(onClick = { onLoadMore(ALL_TITLES_GROUP) })
    }
}

/** Shows the watchlist's editable title. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WatchlistHeader(
    block: WatchlistBlock,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    onRename: (String) -> Unit
) {
    var titleText by remember(block.id) { mutableStateOf(block.title) }

    // Shows the watchlist name when it changes elsewhere, such as by sync.
    LaunchedEffect(block.title) {
        if (block.title != titleText) titleText = block.title
    }

    BasicTextField(
        value = titleText,
        onValueChange = { newTitle ->
            titleText = newTitle
            onRename(newTitle)
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
        modifier = Modifier
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (inSelectionMode) onToggleSelection() },
                onLongClick = if (isDesktopPlatform) null else onToggleSelection
            )
            .hidesEditorToolbarWhileFocused()
            .marksBlockGutterLine(),
        decorationBox = { innerTextField ->
            if (titleText.isEmpty()) {
                Text(
                    text = stringResource(Res.string.editor_block_watchlist),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            innerTextField()
        }
    )
}

@Composable
private fun WatchlistTitle(
    title: MovieBlock,
    movieEditor: MovieBlockEditor,
    isNewlyAdded: Boolean,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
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
        inBlockSelectionMode = inSelectionMode,
        onToggleBlockSelection = onToggleSelection,
        onDelete = onRemove,
        runAfterKeyboardCloses = runAfterKeyboardCloses,
        isInWatchlist = true,
        isNewlyAdded = isNewlyAdded,
        watchlistSelection = selection
    )
}

@Composable
private fun WatchlistEmptyState(onAddTitle: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DefaultBlockShape)
            .emberrBorder(DefaultBlockShape)
            .clickable(onClick = onAddTitle)
            .padding(vertical = 28.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(Res.string.movie_watchlist_no_titles_yet),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(Res.string.movie_watchlist_empty_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun WatchlistNoMatches(message: String, clearLabel: String, onClear: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DefaultBlockShape)
            .emberrBorder(DefaultBlockShape)
            .padding(vertical = 28.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center
        )
        MovieChip(label = clearLabel, onClick = onClear)
    }
}

