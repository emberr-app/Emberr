// The block shared by watchlists and reading lists: a named list with views, filters and search.
package com.emberr.presentation.shared.editor.blockViews.titleList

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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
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
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.WatchlistView
import com.emberr.domain.movie.takeLoaded
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.components.buttons.LoadMoreButton
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.editor.DefaultBlockShape
import com.emberr.presentation.shared.editor.hidesEditorToolbarWhileFocused
import com.emberr.presentation.shared.editor.move.WithoutBlockGutterLine
import com.emberr.presentation.shared.editor.move.marksBlockGutterLine
import com.emberr.presentation.shared.editor.blockViews.movie.FilterChips
import com.emberr.presentation.shared.editor.blockViews.movie.MovieChip
import com.emberr.presentation.shared.editor.blockViews.movie.TitleListBoard
import com.emberr.presentation.shared.editor.blockViews.movie.TitleListGallery
import com.emberr.presentation.shared.editor.blockViews.movie.TitleListToolbar
import kotlinx.coroutines.delay
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import emberr.shared.generated.resources.movie_watchlist_clear_filters
import emberr.shared.generated.resources.movie_watchlist_clear_search
import emberr.shared.generated.resources.Res
import org.jetbrains.compose.resources.stringResource

private const val NEW_TITLE_HIGHLIGHT_MILLIS = 1_200L
private const val TITLE_RESIZE_MILLIS = 260
private const val TITLE_FADE_MILLIS = 220
private const val TITLE_FADE_DELAY_MILLIS = 80
private const val ALL_TITLES_GROUP = "all"

private val ListVerticalPadding = 4.dp
private val ListPartsGap = 14.dp
private val MessageVerticalPadding = 28.dp
private val MessageHorizontalPadding = 16.dp
private val EmptyStateLinesGap = 4.dp
private val MessageToButtonGap = 8.dp

/** Remembers whether the list's own search and the search for a title to add are open. */
@Stable
private class TitleListSearches {
    var isSearchOpen by mutableStateOf(false)
        private set
    var searchText by mutableStateOf("")
    var isAddFieldOpen by mutableStateOf(false)
        private set
    var isAddSheetOpen by mutableStateOf(false)
        private set
    var addFieldFocusNonce by mutableStateOf<String?>(null)
        private set

    /** Opens the search field, or closes it when it is open. */
    fun toggleSearch() {
        if (isSearchOpen) closeSearch() else isSearchOpen = true
    }

    /** Hides the search field and clears what was typed. */
    fun closeSearch() {
        isSearchOpen = false
        searchText = ""
    }

    /** Opens the search for a title to add: inline on desktop, as a sheet on phones. */
    @OptIn(ExperimentalUuidApi::class)
    fun openAddTitle() {
        if (isDesktopPlatform) {
            isAddFieldOpen = true
            addFieldFocusNonce = Uuid.random().toString()
        } else {
            isAddSheetOpen = true
        }
    }

    /** Closes the inline search for a title to add. */
    fun closeAddField() {
        isAddFieldOpen = false
    }

    /** Closes the sheet that searches for a title to add. */
    fun closeAddSheet() {
        isAddSheetOpen = false
    }
}

/** Shows a watchlist or reading list: its name, toolbar, filters, search and the titles in the open view. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun <T : NoteBlock, Status : Enum<Status>, SearchResult> TitleListBlock(
    list: ShownTitleList<T>,
    statuses: List<Status>,
    kind: TitleListKind<T, Status>,
    actions: TitleListActions,
    titleSearch: TitleSearch<SearchResult>,
    titleKeysInList: Set<String>,
    onAddTitle: (SearchResult) -> Unit,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    onDelete: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit,
    onSearchOpening: () -> Unit = {},
    isLoadingNewTitle: Boolean = false,
    loadingCard: @Composable () -> Unit = {}
) {
    val pinnableContainer = LocalPinnableContainer.current
    // Keeps the list composed while scrolled off screen, and lets it go when it leaves the note.
    DisposableEffect(pinnableContainer) {
        val keepComposedWhileOffScreen = pinnableContainer?.pin()
        onDispose { keepComposedWhileOffScreen?.release() }
    }

    val openView = list.openView
    val searches = remember { TitleListSearches() }
    val titleSelection = remember(list.blockId) { TitleSelection() }
    val titleIdsAddedHere = remember(list.blockId) { mutableStateListOf<String>() }
    val shownTitles = list.titlesMatching(searches.searchText)
    val loadedTitleCounts = remember(openView.id, openView.loadLimit) { mutableStateMapOf<String, Int>() }

    /** Returns how many titles a group shows before its Load more button. */
    fun loadedTitleCountOf(groupKey: String): Int = loadedTitleCounts[groupKey] ?: openView.loadLimit

    /** Shows one more page of titles in a group. */
    fun loadMoreTitles(groupKey: String) {
        loadedTitleCounts[groupKey] = loadedTitleCountOf(groupKey) + openView.loadLimit
    }

    KmpBackHandler(enabled = titleSelection.isSelecting) { titleSelection.stop() }

    // Ends title selection on the board view or when the note's block selection starts.
    LaunchedEffect(openView.layout, inSelectionMode) {
        if (openView.layout == WatchlistView.BOARD || inSelectionMode) titleSelection.stop()
    }

    // Unselects titles that the open view or the search no longer shows.
    LaunchedEffect(shownTitles) {
        titleSelection.keepOnly(shownTitles.map { it.id })
    }

    /** Opens the search for a title to add; while selecting blocks it selects this one. */
    fun startAddingTitle() {
        if (inSelectionMode) {
            onToggleSelection()
            return
        }
        onSearchOpening()
        searches.openAddTitle()
    }

    // Keeps a just-added title in view and ends its highlight after a moment.
    LaunchedEffect(list.lastAddedBlockId) {
        val addedTitleId = list.lastAddedBlockId ?: return@LaunchedEffect
        if (addedTitleId !in titleIdsAddedHere) titleIdsAddedHere += addedTitleId
        delay(NEW_TITLE_HIGHLIGHT_MILLIS)
        actions.forgetLastAddedTitle()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ListVerticalPadding)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (inSelectionMode) onToggleSelection() }
            ),
        verticalArrangement = Arrangement.spacedBy(ListPartsGap)
    ) {
        TitleListHeader(
            blockId = list.blockId,
            name = list.name,
            placeholder = stringResource(kind.words.listName),
            inSelectionMode = inSelectionMode,
            onToggleSelection = onToggleSelection,
            onRename = { name -> actions.rename(name) }
        )
        TitleListToolbar(
            list = list,
            words = kind.words,
            actions = actions,
            isEnabled = !inSelectionMode,
            isSearchActive = searches.searchText.isNotBlank(),
            onSearchClick = { searches.toggleSearch() },
            onAddTitle = { runAfterKeyboardCloses { startAddingTitle() } },
            onDelete = onDelete,
            runAfterKeyboardCloses = runAfterKeyboardCloses
        )
        if (searches.isSearchOpen) {
            ListSearchField(
                searchText = searches.searchText,
                placeholder = stringResource(kind.words.searchPlaceholder),
                onSearchTextChange = { searches.searchText = it },
                onClose = { searches.closeSearch() }
            )
        }
        FilterChips(filters = list.filters, onRemove = { filterId -> actions.removeFilter(filterId) }, isEnabled = !inSelectionMode)
        if (titleSelection.isSelecting) {
            SelectedTitlesBar(list = list, kind = kind, actions = actions, titleSelection = titleSelection)
        }
        AddTitleSearch(
            searches = searches,
            titleSearch = titleSearch,
            titleKeysInList = titleKeysInList,
            onAddTitle = onAddTitle
        )

        AnimatedVisibility(
            visible = isLoadingNewTitle,
            enter = expandVertically(tween(TITLE_RESIZE_MILLIS)) + fadeIn(tween(TITLE_FADE_MILLIS)),
            exit = shrinkVertically(tween(TITLE_RESIZE_MILLIS)) + fadeOut(tween(TITLE_FADE_MILLIS))
        ) {
            loadingCard()
        }

        WithoutBlockGutterLine {
            TitleListTitles(
                list = list,
                shownTitles = shownTitles,
                statuses = statuses,
                kind = kind,
                actions = actions,
                searchText = searches.searchText,
                isAddingTitle = searches.isAddFieldOpen || isLoadingNewTitle,
                titleSelection = titleSelection,
                titleIdsAddedHere = titleIdsAddedHere,
                inSelectionMode = inSelectionMode,
                onToggleSelection = onToggleSelection,
                loadedCountOf = { groupKey -> loadedTitleCountOf(groupKey) },
                onLoadMore = { groupKey -> loadMoreTitles(groupKey) },
                onAddTitle = { startAddingTitle() },
                onClearSearch = { searches.closeSearch() },
                runAfterKeyboardCloses = runAfterKeyboardCloses
            )
        }
    }
}

/** Shows the field that searches inside the list, with the cursor in it; Escape closes it. */
@Composable
private fun ListSearchField(
    searchText: String,
    placeholder: String,
    onSearchTextChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }

    // Puts the cursor in the field one frame after it opens.
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { focusRequester.requestFocus() }
    }

    TitleSearchField(
        query = searchText,
        onQueryChange = onSearchTextChange,
        onClose = onClose,
        onSearchAction = {},
        placeholder = placeholder,
        fieldModifier = Modifier
            .focusRequester(focusRequester)
            .hidesEditorToolbarWhileFocused()
            .onPreviewKeyEvent { event ->
                val isEscapePress = event.key == Key.Escape && event.type == KeyEventType.KeyDown
                if (isEscapePress) onClose()
                isEscapePress
            }
    )
}

/** Shows the bar that refreshes or removes the selected titles. */
@Composable
private fun <T : NoteBlock, Status : Enum<Status>> SelectedTitlesBar(
    list: ShownTitleList<T>,
    kind: TitleListKind<T, Status>,
    actions: TitleListActions,
    titleSelection: TitleSelection
) {
    TitleSelectionBar(
        selectedCount = titleSelection.selectedTitleIds.size,
        onRefresh = {
            list.titles.orEmpty()
                .filter { titleSelection.isSelected(it.id) }
                .forEach { title -> kind.refreshDetails(title) }
            titleSelection.stop()
        },
        onRemove = {
            actions.removeTitles(titleSelection.selectedTitleIds)
            titleSelection.stop()
        },
        onClear = titleSelection::stop
    )
}

/** Shows the search for a title to add while it is open, as an inline field or a sheet. */
@Composable
private fun <SearchResult> AddTitleSearch(
    searches: TitleListSearches,
    titleSearch: TitleSearch<SearchResult>,
    titleKeysInList: Set<String>,
    onAddTitle: (SearchResult) -> Unit
) {
    if (searches.isAddFieldOpen) {
        TitleSearchBox(
            titleSearch = titleSearch,
            onChoose = { result ->
                onAddTitle(result)
                searches.closeAddField()
            },
            focusRequestNonce = searches.addFieldFocusNonce,
            excludedTitleKeys = titleKeysInList,
            onClose = { searches.closeAddField() }
        )
    }
    TitleSearchSheet(
        expanded = searches.isAddSheetOpen,
        titleSearch = titleSearch,
        excludedTitleKeys = titleKeysInList,
        onChoose = onAddTitle,
        onDismiss = { searches.closeAddSheet() }
    )
}

/** Shows the titles in the open view, or a message when there is nothing to show. */
@Composable
private fun <T : NoteBlock, Status : Enum<Status>> TitleListTitles(
    list: ShownTitleList<T>,
    shownTitles: List<T>,
    statuses: List<Status>,
    kind: TitleListKind<T, Status>,
    actions: TitleListActions,
    searchText: String,
    isAddingTitle: Boolean,
    titleSelection: TitleSelection,
    titleIdsAddedHere: List<String>,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    loadedCountOf: (groupKey: String) -> Int,
    onLoadMore: (groupKey: String) -> Unit,
    onAddTitle: () -> Unit,
    onClearSearch: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    val titles = list.titles
    val openView = list.openView
    val titlesUpToLimit = shownTitles.takeLoaded(loadedCountOf(ALL_TITLES_GROUP), titleIdsAddedHere)
    when {
        titles == null -> Unit
        titles.isEmpty() && !isAddingTitle -> TitleListEmptyState(words = kind.words, onAddTitle = onAddTitle)
        shownTitles.isEmpty() && titles.isNotEmpty() && searchText.isNotBlank() -> TitleListNoMatches(
            message = stringResource(kind.words.noMatchesForSearch, searchText.trim()),
            clearLabel = stringResource(Res.string.movie_watchlist_clear_search),
            onClear = onClearSearch
        )
        shownTitles.isEmpty() && titles.isNotEmpty() -> TitleListNoMatches(
            message = stringResource(kind.words.noMatchesForFilters),
            clearLabel = stringResource(Res.string.movie_watchlist_clear_filters),
            onClear = { actions.clearFilters() }
        )
        openView.layout == WatchlistView.BOARD -> TitleListBoard(
            titles = shownTitles,
            statuses = statuses,
            kind = kind,
            inSelectionMode = inSelectionMode,
            onToggleSelection = onToggleSelection,
            loadedCountOf = { status -> loadedCountOf(status.name) },
            onLoadMore = { status -> onLoadMore(status.name) },
            alwaysShownTitleIds = titleIdsAddedHere
        )
        openView.layout == WatchlistView.GALLERY -> TitleListGallery(
            titles = titlesUpToLimit,
            kind = kind,
            inSelectionMode = inSelectionMode,
            onToggleSelection = onToggleSelection,
            titleSelection = titleSelection
        )
        else -> TitleListCards(
            titles = titlesUpToLimit,
            lastAddedBlockId = list.lastAddedBlockId,
            kind = kind,
            actions = actions,
            titleSelection = titleSelection,
            inSelectionMode = inSelectionMode,
            onToggleSelection = onToggleSelection,
            runAfterKeyboardCloses = runAfterKeyboardCloses
        )
    }
    if (openView.layout != WatchlistView.BOARD && titlesUpToLimit.size < shownTitles.size) {
        LoadMoreButton(onClick = { onLoadMore(ALL_TITLES_GROUP) })
    }
}

/** Shows the titles as cards below each other; a title that was just added unfolds into place. */
@Composable
private fun <T : NoteBlock, Status : Enum<Status>> TitleListCards(
    titles: List<T>,
    lastAddedBlockId: String?,
    kind: TitleListKind<T, Status>,
    actions: TitleListActions,
    titleSelection: TitleSelection,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    val titleIds = titles.map { it.id }
    titles.forEach { title ->
        key(title.id) {
            val isNewlyAdded = title.id == lastAddedBlockId
            val appearance = remember { MutableTransitionState(!isNewlyAdded).apply { targetState = true } }
            AnimatedVisibility(
                visibleState = appearance,
                enter = expandVertically(tween(TITLE_RESIZE_MILLIS)) + fadeIn(tween(TITLE_FADE_MILLIS, delayMillis = TITLE_FADE_DELAY_MILLIS))
            ) {
                kind.ListCard(
                    title = title,
                    isNewlyAdded = isNewlyAdded,
                    inBlockSelectionMode = inSelectionMode,
                    onToggleBlockSelection = onToggleSelection,
                    onRemove = { actions.removeTitles(setOf(title.id)) },
                    selection = if (inSelectionMode) null else titleSelection.forTitle(title.id, titleIds),
                    runAfterKeyboardCloses = runAfterKeyboardCloses
                )
            }
        }
    }
}

/** Shows the list's editable name. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TitleListHeader(
    blockId: String,
    name: String,
    placeholder: String,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    onRename: (String) -> Unit
) {
    var titleText by remember(blockId) { mutableStateOf(name) }

    // Shows the list's name when it changes elsewhere, such as by sync.
    LaunchedEffect(name) {
        if (name != titleText) titleText = name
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
                    text = placeholder,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            innerTextField()
        }
    )
}

/** Invites the user to add a first title. */
@Composable
private fun TitleListEmptyState(words: TitleListWords, onAddTitle: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DefaultBlockShape)
            .emberrBorder(DefaultBlockShape)
            .clickable(onClick = onAddTitle)
            .padding(vertical = MessageVerticalPadding, horizontal = MessageHorizontalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EmptyStateLinesGap)
    ) {
        Text(
            text = stringResource(words.noTitlesYet),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(words.emptyHint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center
        )
    }
}

/** Says that nothing matches, with a button to clear the search or filters. */
@Composable
private fun TitleListNoMatches(message: String, clearLabel: String, onClear: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DefaultBlockShape)
            .emberrBorder(DefaultBlockShape)
            .padding(vertical = MessageVerticalPadding, horizontal = MessageHorizontalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MessageToButtonGap)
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

