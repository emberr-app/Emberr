// Desktop left sidebar with search, spaces, folders and the app menu.
package com.emberr.presentation.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.domain.model.NoteContent
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.text.shownSpaceName
import com.emberr.presentation.shared.UserSettings
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopNameMenuWidth
import com.emberr.presentation.shared.components.visuals.EmberrPillShadowAmbientColor
import com.emberr.presentation.shared.components.visuals.EmberrPillShadowSpotColor
import com.emberr.presentation.shared.components.layout.EmberrVerticalScrollbar
import com.emberr.presentation.shared.components.visuals.flippedHorizontally
import com.emberr.domain.util.eventbus.WidgetCalendarItemBus
import com.emberr.presentation.daily.CollapsedWeekStrip
import com.emberr.presentation.desktop.window.LocalTopRowWindowButtons
import com.emberr.presentation.desktop.window.TopRowFreeSpace
import com.emberr.presentation.desktop.window.WindowTopRowHeight
import com.emberr.presentation.home.DesktopSortMenu
import com.emberr.presentation.home.DropInsertPosition
import com.emberr.presentation.home.HomeViewModel
import com.emberr.presentation.inbox.InboxDot
import com.emberr.presentation.inbox.InboxViewModel
import com.emberr.presentation.inbox.openInboxDescription
import com.emberr.presentation.inbox.syncDotColor
import com.emberr.presentation.home.HomeItem
import com.emberr.presentation.home.HomeItemKey
import com.emberr.presentation.home.TemplatesDesktopMenu
import com.emberr.presentation.home.ROOT_TREE_GUIDE_LINES
import com.emberr.presentation.home.TreeRowFadeInSpec
import com.emberr.presentation.home.TreeRowFadeOutSpec
import com.emberr.presentation.home.TreeRowPlacementSpec
import com.emberr.presentation.home.TreeRowPositions
import com.emberr.presentation.home.TreeSelectionMenu
import com.emberr.presentation.home.buildTreeGuideLines
import com.emberr.presentation.home.flattenFolderTree
import com.emberr.presentation.home.rowsBetween
import com.emberr.presentation.home.upload.rememberNoteUpload
import com.emberr.presentation.home.treeSelectionMenu
import com.emberr.presentation.home.overview.OverviewSection
import com.emberr.presentation.search.SearchViewModel
import com.emberr.presentation.search.dailyDateToOpen
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import com.emberr.presentation.shared.components.input.IconTooltipPosition
import com.emberr.presentation.shared.components.buttons.PlainIconButton
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.buttons.TopBarIconButtonGroup
import com.emberr.presentation.shared.components.buttons.TopBarIconButtonItem
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.painter.Painter
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.list_sort_descending
import emberr.shared.generated.resources.astroid
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.inbox
import emberr.shared.generated.resources.inbox_title
import org.koin.compose.viewmodel.koinViewModel
import emberr.shared.generated.resources.sidebar
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.history2
import emberr.shared.generated.resources.pen_square
import emberr.shared.generated.resources.folder_plus
import org.jetbrains.compose.resources.painterResource
import com.emberr.presentation.home.overview.label
import emberr.shared.generated.resources.app_shell_ask_ai
import emberr.shared.generated.resources.daily_open_timeline
import emberr.shared.generated.resources.daily_timeline
import emberr.shared.generated.resources.desktop_collapse_sidebar
import emberr.shared.generated.resources.desktop_hide_sidebar
import emberr.shared.generated.resources.home_calendar
import emberr.shared.generated.resources.home_favorites
import emberr.shared.generated.resources.home_folder_name_placeholder
import emberr.shared.generated.resources.home_more_settings
import emberr.shared.generated.resources.home_new_folder
import emberr.shared.generated.resources.home_new_folder_tooltip
import emberr.shared.generated.resources.home_new_note_tooltip
import emberr.shared.generated.resources.home_notes
import emberr.shared.generated.resources.home_overview_attached
import emberr.shared.generated.resources.home_overview_saved
import emberr.shared.generated.resources.home_overview_tasks_left
import emberr.shared.generated.resources.home_recents
import emberr.shared.generated.resources.home_settings
import emberr.shared.generated.resources.home_sort
import emberr.shared.generated.resources.home_sort_notes
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import androidx.compose.foundation.lazy.LazyListState
import com.emberr.presentation.space.SpaceViewModel
import java.util.UUID

internal val SIDEBAR_BUTTON_ICON_SIZE = 20.dp
private val SIDEBAR_TOP_PADDING = 16.dp
private val SIDEBAR_HORIZONTAL_PADDING = 5.dp

/** The sidebar state that outlives a recomposition: scroll position, open sections and menus, the selection anchor, and the row order held while a name menu is open. */
@Stable
internal class DesktopSidebarState(val listState: LazyListState) {
    val searchFieldFocusRequester = FocusRequester()
    var shouldFocusSearchField by mutableStateOf(false)
    var isFavoritesExpanded by mutableStateOf(true)
    var isNotesExpanded by mutableStateOf(true)
    var isRecentsExpanded by mutableStateOf(true)
    var showSettingsMenu by mutableStateOf(false)
    var showSortMenu by mutableStateOf(false)
    var showAddNotePopup by mutableStateOf(false)
    var showAddFolderPopup by mutableStateOf(false)
    var selectionAnchorKey by mutableStateOf<String?>(null)
    var heldRowOrder by mutableStateOf<SidebarRowOrder?>(null)
}

/** Keeps one sidebar state for as long as the main window is on screen. */
@Composable
internal fun rememberDesktopSidebarState(): DesktopSidebarState {
    val listState = rememberLazyListState()
    return remember(listState) { DesktopSidebarState(listState) }
}

/** Shows the sidebar: search, the daily week strip, spaces, notes and the app menu. */
@Composable
internal fun DesktopSidebarPanel(
    sidebarState: DesktopSidebarState,
    navigation: DesktopNavigationState,
    homeViewModel: HomeViewModel,
    searchViewModel: SearchViewModel,
    spaceViewModel: SpaceViewModel,
    dragState: DesktopListDragState,
    hazeState: HazeState,
    selectedDailyDate: LocalDate,
    today: LocalDate,
    isDailyNotesEnabled: Boolean,
    isAiDisabled: Boolean,
    onToggleSidebar: () -> Unit,
    onAiIconTap: () -> Unit,
    onOpenTimeline: () -> Unit,
    onOpenPerson: (personNoteId: String) -> Unit,
    onDropNoteOutsideList: (payload: String, cursorInWindow: Offset) -> Unit,
    isInboxOpen: Boolean,
    onToggleInbox: () -> Unit,
    inboxViewModel: InboxViewModel = koinViewModel()
) {
    val heldRowOrder = sidebarState.heldRowOrder
    val storedFavoriteNotes by homeViewModel.favoriteNotes.collectAsState()
    val storedRecentNotes by homeViewModel.recentNotes.collectAsState()
    val favoriteNotes = storedFavoriteNotes.inHeldOrder(heldRowOrder?.favoriteNoteIds) { it.noteId }
    val recentNotes = storedRecentNotes.inHeldOrder(heldRowOrder?.recentNoteIds) { it.noteId }
    val selectedNoteIds by homeViewModel.selectedNoteIds.collectAsState()
    val selectedFolderIds by homeViewModel.selectedFolderIds.collectAsState()
    val foldersByParent by homeViewModel.foldersByParent.collectAsState()
    val notesByFolder by homeViewModel.notesByFolder.collectAsState()
    val expandedFolderIds by homeViewModel.expandedFolderIds.collectAsState()
    val currentSortType by homeViewModel.sortType.collectAsState()
    val currentSortOrder by homeViewModel.sortOrder.collectAsState()
    val remindersCount by homeViewModel.remindersCount.collectAsState()
    val bookmarksCount by homeViewModel.bookmarksCount.collectAsState()
    val imagesCount by homeViewModel.imagesCount.collectAsState()
    val documentsCount by homeViewModel.documentsCount.collectAsState()
    val visibleOverviewSections by homeViewModel.visibleOverviewSections.collectAsState()
    val templates by homeViewModel.filteredTemplates.collectAsState()
    val templateSearchQuery by homeViewModel.templateSearchQuery.collectAsState()
    val moveDestinations by homeViewModel.moveDestinations.collectAsState()
    val otherSpaceDestinations by homeViewModel.otherSpaceDestinations.collectAsState()
    val isSelectionMode = selectedNoteIds.isNotEmpty() || selectedFolderIds.isNotEmpty()

    val searchQuery by searchViewModel.query.collectAsState()
    val searchResults by searchViewModel.results.collectAsState()
    val calendarItemSearchResults by searchViewModel.calendarItemResults.collectAsState()
    val personSearchResults by searchViewModel.personResults.collectAsState()
    val isSearchActive = searchQuery.isNotBlank()

    val spaces by spaceViewModel.spaces.collectAsState()
    val activeSpaceId by spaceViewModel.activeSpaceId.collectAsState()

    val splitState = navigation.splitState
    val sidebarListState = sidebarState.listState
    val searchFieldFocusRequester = sidebarState.searchFieldFocusRequester
    var shouldFocusSearchField by sidebarState::shouldFocusSearchField
    var isFavoritesExpanded by sidebarState::isFavoritesExpanded
    var isNotesExpanded by sidebarState::isNotesExpanded
    var isRecentsExpanded by sidebarState::isRecentsExpanded
    var showSettingsMenu by sidebarState::showSettingsMenu
    var showSortMenu by sidebarState::showSortMenu
    var showAddNotePopup by sidebarState::showAddNotePopup
    var showAddFolderPopup by sidebarState::showAddFolderPopup
    var selectionAnchorKey by sidebarState::selectionAnchorKey
    val rowHeightPx = with(LocalDensity.current) { SIDEBAR_ROW_HEIGHT.toPx() }

    val handleCreateNote = { kind: NoteKind ->
        homeViewModel.createNewNote(title = "", forceHomeFolder = false, kind = kind) { newId -> navigation.openNote(newId) }
    }

    val uploadNotesIntoFolder = rememberNoteUpload(
        onUploadStart = homeViewModel::expandFolder,
        onSingleNoteUploaded = { noteId -> navigation.openNote(noteId) }
    )

    val handleTemplateClick = { templateId: String ->
        homeViewModel.createNoteFromTemplate(templateId) { newId -> navigation.openNote(newId) }
    }
    val handleEditTemplate = { templateId: String -> navigation.openNote(templateId) }
    val handleCreateNewTemplate = {
        homeViewModel.saveAsTemplate(title = "", content = NoteContent(blocks = emptyList())) { newId -> navigation.openNote(newId) }
    }

    val settingsMenuSlot = @Composable {
        UserSettings(
            mobileMenuAnchor = rememberMobileMenuAnchor(),
            expanded = showSettingsMenu,
            onDismiss = { showSettingsMenu = false },
            onNavigateToPeople = { showSettingsMenu = false; navigation.openPane(DetailPane.People) },
            onNavigateToSettings = { showSettingsMenu = false; navigation.openSettings() },
            onNavigateToProperties = { showSettingsMenu = false; navigation.openPane(DetailPane.Properties) },
            onNavigateToTrash = { showSettingsMenu = false; navigation.openPane(DetailPane.Trash) }
        )
    }

    val sortedTreeRows = if (isNotesExpanded) flattenFolderTree(
        null, 0, foldersByParent, notesByFolder, expandedFolderIds,
        sortType = currentSortType,
        sortOrder = currentSortOrder
    ) else emptyList()
    val treeRows = sortedTreeRows.inHeldOrder(heldRowOrder?.treeRowKeys) { it.key }

    val onNameMenuOpenChange: (Boolean) -> Unit = { isNameMenuOpen ->
        sidebarState.heldRowOrder = if (isNameMenuOpen) {
            SidebarRowOrder(
                treeRowKeys = treeRows.map { it.key },
                favoriteNoteIds = favoriteNotes.map { it.noteId },
                recentNoteIds = recentNotes.map { it.noteId }
            )
        } else {
            null
        }
    }

    val treeGuideLines = remember(treeRows) { treeRows.buildTreeGuideLines() }
    val treeRowPositions = remember { TreeRowPositions() }

    val favoriteNoteIds = remember(favoriteNotes) { favoriteNotes.map { it.noteId }.toSet() }

    val favoriteRows = remember(favoriteNotes) { favoriteNotes.map { HomeItem.Note(it) } }

    /** Opens the clicked row, or changes the selection when a modifier key is held. */
    fun handleRowClick(
        rowsInSection: List<HomeItem>,
        rowKey: String,
        modifiers: SidebarClickModifiers,
        openRow: () -> Unit
    ) {
        val anchorKeyInSection =
            selectionAnchorKey?.takeIf { anchor -> rowsInSection.any { it.key == anchor } } ?: rowKey
        val rowsBetweenAnchorAndClick =
            if (modifiers.extendSelection) rowsInSection.rowsBetween(anchorKeyInSection, rowKey)
            else emptyList()

        when {
            modifiers.extendSelection && rowsBetweenAnchorAndClick.isNotEmpty() -> {
                homeViewModel.addToSelection(
                    noteIds = rowsBetweenAnchorAndClick.filterIsInstance<HomeItem.Note>().map { it.note.noteId },
                    folderIds = rowsBetweenAnchorAndClick.filterIsInstance<HomeItem.Folder>().map { it.folder.folderId }
                )
            }

            modifiers.addToSelection -> {
                selectionAnchorKey = rowKey
                if (HomeItemKey.isFolder(rowKey)) homeViewModel.toggleFolderSelection(HomeItemKey.folderIdOf(rowKey))
                else homeViewModel.toggleNoteSelection(HomeItemKey.noteIdOf(rowKey))
            }

            else -> {
                selectionAnchorKey = rowKey
                if (isSelectionMode) homeViewModel.clearSelection()
                openRow()
            }
        }
    }

    val menuForRow = { rowKey: String ->
        val isRowSelected = when {
            HomeItemKey.isFolder(rowKey) -> selectedFolderIds.contains(HomeItemKey.folderIdOf(rowKey))
            else -> selectedNoteIds.contains(HomeItemKey.noteIdOf(rowKey))
        }
        val targetNoteIds = when {
            isRowSelected -> selectedNoteIds
            HomeItemKey.isNote(rowKey) -> setOf(HomeItemKey.noteIdOf(rowKey))
            else -> emptySet<String>()
        }
        val targetFolderIds = when {
            isRowSelected -> selectedFolderIds
            HomeItemKey.isFolder(rowKey) -> setOf(HomeItemKey.folderIdOf(rowKey))
            else -> emptySet<String>()
        }
        TreeRowMenuTarget(
            noteIds = targetNoteIds,
            folderIds = targetFolderIds,
            usesSelection = isRowSelected,
            menu = treeSelectionMenu(targetNoteIds, targetFolderIds) { noteId -> noteId in favoriteNoteIds }
        )
    }

    val rowKeys: List<String?> = buildList {
        if (visibleOverviewSections.isNotEmpty()) add(null)
        add(null)

        if (favoriteNotes.isNotEmpty()) {
            add(null)
            if (isFavoritesExpanded) favoriteNotes.forEach { add("$FAVORITE_ROW_PREFIX${it.noteId}") }
        }

        add(null)

        if (isNotesExpanded && treeRows.isEmpty()) add(null)
        if (isNotesExpanded) treeRows.forEach { add(it.key) }

        if (recentNotes.isNotEmpty()) {
            add(null)
            if (isRecentsExpanded) recentNotes.forEach { add("$RECENT_ROW_PREFIX${it.noteId}") }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        TopRowFreeSpace()
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = SIDEBAR_HORIZONTAL_PADDING)) {

            val leadingButtonsWidth = LocalTopRowWindowButtons.current?.leadingWidth ?: 0.dp
            val topPadding = if (leadingButtonsWidth > 0.dp) WindowTopRowHeight else SIDEBAR_TOP_PADDING
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = topPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sidebarIcon = painterResource(Res.drawable.sidebar)
                PlainIconButton(
                    icon = remember(sidebarIcon) { sidebarIcon.flippedHorizontally() },
                    contentDescription = stringResource(Res.string.desktop_collapse_sidebar),
                    tint = MaterialTheme.colorScheme.primary,
                    iconSize = SIDEBAR_BUTTON_ICON_SIZE,
                    tooltip = stringResource(Res.string.desktop_hide_sidebar),
                    onClick = onToggleSidebar
                )
                Spacer(Modifier.weight(1f))
                if (isDailyNotesEnabled) {
                    Box(modifier = Modifier.padding(end = 8.dp)) {
                        TopBarIconButton(
                            icon = painterResource(Res.drawable.history2),
                            contentDescription = stringResource(Res.string.daily_open_timeline),
                            bgColor = MaterialTheme.colorScheme.background,
                            tint = MaterialTheme.colorScheme.primary,
                            tooltip = stringResource(Res.string.daily_timeline),
                            onClick = {
                                onOpenTimeline()
                            }
                        )
                    }
                }
                Box {
                    val inboxDot by inboxViewModel.inboxDot.collectAsState()
                    TopBarIconButtonGroup(
                        bgColor = MaterialTheme.colorScheme.background,
                        tint = MaterialTheme.colorScheme.primary,
                        items = listOf(
                            TopBarIconButtonItem(
                                icon = painterResource(Res.drawable.inbox),
                                contentDescription = stringResource(inboxDot.openInboxDescription()),
                                onClick = onToggleInbox,
                                isSelected = isInboxOpen,
                                tooltip = stringResource(Res.string.inbox_title),
                                showsDot = inboxDot != InboxDot.NONE,
                                dotColor = inboxDot.syncDotColor()
                            ),
                            TopBarIconButtonItem(
                                icon = painterResource(Res.drawable.calendar),
                                contentDescription = stringResource(Res.string.home_calendar),
                                onClick = { navigation.openPane(DetailPane.Calendar) },
                                tooltip = stringResource(Res.string.home_calendar)
                            ),
                            TopBarIconButtonItem(
                                icon = painterResource(Res.drawable.ellipsis),
                                contentDescription = stringResource(Res.string.home_settings),
                                onClick = { showSettingsMenu = true },
                                tooltip = stringResource(Res.string.home_more_settings)
                            )
                        )
                    )
                    settingsMenuSlot()
                }
            }

            SidebarSearchBar(
                query = searchQuery,
                onQueryChange = searchViewModel::onQueryChange,
                focusRequester = searchFieldFocusRequester,
                shouldRequestFocus = shouldFocusSearchField,
                onFocusRequestHandled = { shouldFocusSearchField = false },
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 14.dp)
            )

            if (isSearchActive) {
                SidebarSearchResults(
                    query = searchQuery,
                    results = searchResults,
                    calendarItemResults = calendarItemSearchResults,
                    personResults = personSearchResults,
                    onResultClick = { result ->
                        if (result.note.isDaily) result.dailyDateToOpen?.let { navigation.openDaily(LocalDate.parse(it)) }
                        else navigation.openNote(result.note.noteId)
                    },
                    onCalendarItemClick = { item ->
                        val birthdayPersonNoteId = item.birthdayPersonNoteId
                        if (birthdayPersonNoteId != null) {
                            onOpenPerson(birthdayPersonNoteId)
                        } else {
                            WidgetCalendarItemBus.requestItem(item.id, item.dateString)
                            navigation.openPane(DetailPane.Calendar)
                        }
                    },
                    onPersonClick = onOpenPerson,
                    openInSplitViewActionFor = { result -> navigation.openInSplitViewAction(paneForSearchResult(result)) },
                    onRenameNote = { noteId, newTitle -> homeViewModel.renameNote(noteId, newTitle) },
                    onRenameNoteDone = { noteId, finalTitle ->
                        homeViewModel.renameNote(noteId, finalTitle, onDone = searchViewModel::refreshResults)
                    },
                    onSetNoteFavorite = { noteId, isFavorite ->
                        homeViewModel.setNotesFavorite(setOf(noteId), isFavorite, onDone = searchViewModel::refreshResults)
                    },
                    onTrashNote = { noteId -> homeViewModel.trashNote(noteId, onDone = searchViewModel::refreshResults) },
                    dragState = dragState,
                    rowHeightPx = rowHeightPx,
                    onDropOutsideList = onDropNoteOutsideList,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            } else {
                if (isDailyNotesEnabled) {
                    CollapsedWeekStrip(
                        selectedDate = selectedDailyDate,
                        today = today,
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 20.dp, bottom = 12.dp),
                        onDateSelected = { navigation.openDaily(it) }
                    )
                } else {
                    Spacer(Modifier.height(12.dp))
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(hazeState)
                            .desktopListDragTracker(
                                dragState = dragState,
                                listState = sidebarListState,
                                rowKeys = rowKeys,
                                rowHeightPx = rowHeightPx,
                                payloadForKey = { key ->
                                    when {
                                        key == null -> null
                                        HomeItemKey.isFolder(key) -> "$DRAG_PREFIX_FOLDER${HomeItemKey.folderIdOf(key)}"
                                        HomeItemKey.isNote(key) -> "$DRAG_PREFIX_NOTE${HomeItemKey.noteIdOf(key)}"
                                        key.startsWith(FAVORITE_ROW_PREFIX) -> "$DRAG_PREFIX_NOTE${key.removePrefix(FAVORITE_ROW_PREFIX)}"
                                        key.startsWith(RECENT_ROW_PREFIX) -> "$DRAG_PREFIX_NOTE${key.removePrefix(RECENT_ROW_PREFIX)}"
                                        else -> null
                                    }
                                },
                                isDropTarget = { key, payload ->
                                    if (key == null) false
                                    else when {
                                        key.startsWith(FAVORITE_ROW_PREFIX) ->
                                            payload.startsWith(DRAG_PREFIX_NOTE) &&
                                                    payload.removePrefix(DRAG_PREFIX_NOTE) in favoriteNoteIds
                                        key.startsWith(RECENT_ROW_PREFIX) -> false
                                        HomeItemKey.isFolder(key) &&
                                                payload == "$DRAG_PREFIX_FOLDER${HomeItemKey.folderIdOf(key)}" -> false
                                        else -> true
                                    }
                                },
                                onDrop = { payload, targetKey, insertBefore ->
                                    when {
                                        targetKey.startsWith(FAVORITE_ROW_PREFIX) &&
                                                payload.startsWith(DRAG_PREFIX_NOTE) -> {
                                            homeViewModel.reorderFavoriteNotes(
                                                draggedNoteId = payload.removePrefix(DRAG_PREFIX_NOTE),
                                                targetNoteId = targetKey.removePrefix(FAVORITE_ROW_PREFIX),
                                                insertBefore = insertBefore,
                                                orderedNoteIds = favoriteNotes.map { it.noteId }
                                            )
                                        }

                                        !insertBefore && HomeItemKey.isFolder(targetKey) &&
                                                dragState.dropPosition == DropInsertPosition.INTO -> {
                                            val folderId = HomeItemKey.folderIdOf(targetKey)
                                            when {
                                                payload.startsWith(DRAG_PREFIX_NOTE) -> homeViewModel.moveNote(payload.removePrefix(DRAG_PREFIX_NOTE), folderId)
                                                payload.startsWith(DRAG_PREFIX_FOLDER) -> homeViewModel.moveFolder(payload.removePrefix(DRAG_PREFIX_FOLDER), folderId)
                                            }
                                        }
                                        else -> {
                                            val draggedKey = when {
                                                payload.startsWith(DRAG_PREFIX_NOTE) -> HomeItemKey.forNote(payload.removePrefix(DRAG_PREFIX_NOTE))
                                                payload.startsWith(DRAG_PREFIX_FOLDER) -> HomeItemKey.forFolder(payload.removePrefix(DRAG_PREFIX_FOLDER))
                                                else -> return@desktopListDragTracker
                                            }
                                            homeViewModel.reorderItems(
                                                draggedKey = draggedKey,
                                                targetKey = targetKey,
                                                insertBefore = insertBefore,
                                                orderedKeys = treeRows.map { it.key }
                                            )
                                        }
                                    }
                                },
                                onDropOutsideList = onDropNoteOutsideList
                            )
                    ) {
                        LazyColumn(
                            state = sidebarListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 80.dp)
                        ) {
                            if (visibleOverviewSections.isNotEmpty()) {
                                item(key = "sb_overview") {
                                    Column(
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = TreeRowFadeInSpec,
                                                fadeOutSpec = TreeRowFadeOutSpec,
                                                placementSpec = null
                                            )
                                            .padding(top = 4.dp, bottom = 8.dp)
                                    ) {
                                        visibleOverviewSections.forEach { section ->
                                            val sectionPane = section.detailPane()
                                            val subtitle = when (section) {
                                                OverviewSection.TASKS -> pluralStringResource(Res.plurals.home_overview_tasks_left, remindersCount, remindersCount)
                                                OverviewSection.BOOKMARKS -> pluralStringResource(Res.plurals.home_overview_saved, bookmarksCount, bookmarksCount)
                                                OverviewSection.IMAGES -> pluralStringResource(Res.plurals.home_overview_saved, imagesCount, imagesCount)
                                                OverviewSection.DOCUMENTS -> pluralStringResource(Res.plurals.home_overview_attached, documentsCount, documentsCount)
                                            }
                                            OverviewRow(
                                                painterResource(section.icon),
                                                section.label(),
                                                subtitle,
                                                isSelected = splitState.isShowing(sectionPane)
                                            ) { navigation.openPane(sectionPane) }
                                        }
                                        SidebarGroupSeparator()
                                    }
                                }
                            }

                            item(key = "sb_space_header") {
                                SidebarSpaceHeader(
                                    displayName = shownSpaceName(spaces.firstOrNull { it.spaceId == activeSpaceId }?.displayName.orEmpty()),
                                    canDelete = spaces.size > 1,
                                    onRename = { name -> spaceViewModel.renameSpace(activeSpaceId, name) },
                                    onDelete = { spaceViewModel.deleteSpace(activeSpaceId) },
                                    modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = TreeRowPlacementSpec)
                                )
                            }

                            if (favoriteNotes.isNotEmpty()) {
                                item(key = "sb_favorites_header") {
                                    SidebarSectionHeader(
                                        stringResource(Res.string.home_favorites),
                                        isFavoritesExpanded,
                                        { isFavoritesExpanded = !isFavoritesExpanded },
                                        modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = TreeRowPlacementSpec)
                                    )
                                }
                                if (isFavoritesExpanded) {
                                    items(favoriteNotes, key = { "$FAVORITE_ROW_PREFIX${it.noteId}" }) { note ->
                                        val favoriteRowKey = HomeItemKey.forNote(note.noteId)
                                        val rowMenuTarget = menuForRow(favoriteRowKey)
                                        SidebarNoteRow(
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = TreeRowFadeInSpec,
                                                fadeOutSpec = TreeRowFadeOutSpec,
                                                placementSpec = TreeRowPlacementSpec
                                            ),
                                            note = note, level = 0,
                                            isActive = splitState.isShowing(DetailPane.Note(note.noteId)),
                                            isSelected = selectedNoteIds.contains(note.noteId),
                                            dragState = dragState,
                                            menu = rowMenuTarget.menu,
                                            onClick = { modifiers ->
                                                handleRowClick(favoriteRows, favoriteRowKey, modifiers) { navigation.openNote(note.noteId) }
                                            },
                                            onOpenInSplitView = navigation.openInSplitViewAction(DetailPane.Note(note.noteId), rowMenuTarget.usesSelection),
                                            onToggleFavorite = {
                                                homeViewModel.setNotesFavorite(rowMenuTarget.noteIds, rowMenuTarget.menu.makeFavorite)
                                            },
                                            onDuplicate = { homeViewModel.duplicateNotes(rowMenuTarget.noteIds) },
                                            moveDestinations = moveDestinations,
                                            otherSpaceDestinations = otherSpaceDestinations,
                                            onMoveTo = { destination -> homeViewModel.moveNotes(rowMenuTarget.noteIds, destination) },
                                            loadMovePlaces = { homeViewModel.movePlaces(rowMenuTarget.noteIds) },
                                            loadMoveTables = { homeViewModel.tablesToMoveNotesTo(rowMenuTarget.noteIds) },
                                            onMoveToTable = { table -> homeViewModel.moveNotesToTable(rowMenuTarget.noteIds, table) },
                                            onCopyToSpace = { destination -> homeViewModel.copyNotesToSpace(rowMenuTarget.noteIds, destination) },
                                            onRename = { newTitle -> homeViewModel.renameNote(note.noteId, newTitle) },
                                            onDelete = {
                                                if (rowMenuTarget.usesSelection) homeViewModel.deleteSelectedItems()
                                                else homeViewModel.trashNote(note.noteId)
                                            },
                                            rowKey = "$FAVORITE_ROW_PREFIX${note.noteId}",
                                            onNameMenuOpenChange = onNameMenuOpenChange
                                        )
                                    }
                                }
                            }

                            item(key = "sb_notes_header") {
                                SidebarSectionHeader(
                                    title = stringResource(Res.string.home_notes), isExpanded = isNotesExpanded,
                                    onToggle = {
                                        if (isNotesExpanded) homeViewModel.closeAllFolders()
                                        isNotesExpanded = !isNotesExpanded
                                    },
                                    modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = TreeRowPlacementSpec),
                                    trailing = {
                                        Box {
                                            TopBarIconButtonGroup(
                                                bgColor = MaterialTheme.colorScheme.background,
                                                tint = MaterialTheme.colorScheme.primary,
                                                hazeState = hazeState,
                                                hazeStyle = EmberrBlur.Regular,
                                                iconSize = 20.dp,
                                                shadowSpotColor = EmberrPillShadowSpotColor,
                                                shadowAmbientColor = EmberrPillShadowAmbientColor,
                                                items = listOf(
                                                    TopBarIconButtonItem(
                                                        icon = painterResource(Res.drawable.list_sort_descending),
                                                        contentDescription = stringResource(Res.string.home_sort),
                                                        onClick = { showSortMenu = true },
                                                        tooltip = stringResource(Res.string.home_sort_notes),
                                                        modifier = Modifier.focusProperties { canFocus = false }
                                                    ),
                                                    TopBarIconButtonItem(
                                                        icon = painterResource(Res.drawable.folder_plus),
                                                        contentDescription = stringResource(Res.string.home_new_folder_tooltip),
                                                        onClick = { showAddFolderPopup = true },
                                                        tooltip = stringResource(Res.string.home_new_folder_tooltip),
                                                        modifier = Modifier.focusProperties { canFocus = false }
                                                    ),
                                                    TopBarIconButtonItem(
                                                        icon = painterResource(Res.drawable.pen_square),
                                                        contentDescription = stringResource(Res.string.home_new_note_tooltip),
                                                        onClick = { showAddNotePopup = true },
                                                        tooltip = stringResource(Res.string.home_new_note_tooltip),
                                                        modifier = Modifier.focusProperties { canFocus = false }
                                                    )
                                                )
                                            )
                                            EmberrDesktopMenu(
                                                expanded = showSortMenu,
                                                onDismissRequest = { showSortMenu = false }) {
                                                DesktopSortMenu(
                                                    currentSortType = currentSortType,
                                                    currentSortOrder = currentSortOrder,
                                                    onDismiss = { showSortMenu = false },
                                                    onSortChanged = { type, order ->
                                                        homeViewModel.updateSort(
                                                            type,
                                                            order
                                                        ); showSortMenu = false
                                                    })
                                            }
                                            DesktopNewNoteMenu(
                                                expanded = showAddNotePopup,
                                                onDismissRequest = { showAddNotePopup = false },
                                                onCreateNote = handleCreateNote,
                                                onUploadNotes = { uploadNotesIntoFolder(null) },
                                                onTemplatesOpened = { homeViewModel.onTemplatesMenuOpened() },
                                                templatesMenu = { isExpanded, onDismiss ->
                                                    TemplatesDesktopMenu(
                                                        expanded = isExpanded,
                                                        templates = templates,
                                                        searchQuery = templateSearchQuery,
                                                        onSearchQueryChange = { homeViewModel.updateTemplateSearchQuery(it) },
                                                        onDismissRequest = onDismiss,
                                                        onTemplateClick = { id -> onDismiss(); handleTemplateClick(id) },
                                                        onEditTemplate = { id -> onDismiss(); handleEditTemplate(id) },
                                                        onDeleteTemplate = { id -> homeViewModel.deleteTemplate(id) },
                                                        onCreateNewTemplate = { onDismiss(); handleCreateNewTemplate() }
                                                    )
                                                }
                                            )
                                            EmberrDesktopMenu(
                                                expanded = showAddFolderPopup,
                                                onDismissRequest = { showAddFolderPopup = false },
                                                modifier = Modifier.width(EmberrDesktopNameMenuWidth)
                                            ) {
                                                val newFolderId = remember { UUID.randomUUID().toString() }
                                                DesktopNamePopup(
                                                    title = stringResource(Res.string.home_new_folder),
                                                    initialValue = "",
                                                    onNameSave = { name -> homeViewModel.saveNewFolderNameInSelectedFolder(newFolderId, name) },
                                                    onDone = { showAddFolderPopup = false },
                                                    placeholder = stringResource(Res.string.home_folder_name_placeholder),
                                                    onOpenChange = onNameMenuOpenChange
                                                )
                                            }
                                        }
                                    }
                                )
                            }

                            if (isNotesExpanded && treeRows.isEmpty()) {
                                item(key = "sidebar_empty_notes") {
                                    SidebarEmptyNotesHint(
                                        onCreateNote = { showAddNotePopup = true },
                                        onCreateFolder = { showAddFolderPopup = true }
                                    )
                                }
                            }

                            if (isNotesExpanded) {
                                itemsIndexed(treeRows, key = { _, row -> row.key }) { index, row ->
                                    val rowMenuTarget = menuForRow(row.key)
                                    when (row) {
                                        is HomeItem.Folder -> SidebarFolderRow(
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = TreeRowFadeInSpec,
                                                fadeOutSpec = TreeRowFadeOutSpec,
                                                placementSpec = TreeRowPlacementSpec
                                            ),
                                            folder = row.folder,
                                            level = row.level,
                                            guideLines = treeGuideLines.getOrElse(index) { ROOT_TREE_GUIDE_LINES },
                                            rowPositions = treeRowPositions,
                                            isExpanded = expandedFolderIds.contains(row.folder.folderId),
                                            isSelected = selectedFolderIds.contains(row.folder.folderId),
                                            dragState = dragState,
                                            menu = rowMenuTarget.menu,
                                            onClick = { modifiers ->
                                                handleRowClick(treeRows, row.key, modifiers) {
                                                    homeViewModel.toggleFolderExpansion(row.folder.folderId)
                                                }
                                            },
                                            onAddNote = { kind -> homeViewModel.createNoteInParent(row.folder.folderId, autoExpand = true, kind = kind) { newId -> navigation.openNote(newId) } },
                                            onUploadNotes = { uploadNotesIntoFolder(row.folder.folderId) },
                                            onOpenTemplates = { homeViewModel.onTemplatesMenuOpened() },
                                            templatesMenu = { isExpanded, onDismiss ->
                                                TemplatesDesktopMenu(
                                                    expanded = isExpanded,
                                                    templates = templates,
                                                    searchQuery = templateSearchQuery,
                                                    onSearchQueryChange = { homeViewModel.updateTemplateSearchQuery(it) },
                                                    onDismissRequest = onDismiss,
                                                    onTemplateClick = { id ->
                                                        onDismiss()
                                                        homeViewModel.createNoteFromTemplate(id, parentFolderId = row.folder.folderId, autoExpand = true) { newId -> navigation.openNote(newId) }
                                                    },
                                                    onEditTemplate = { id -> onDismiss(); handleEditTemplate(id) },
                                                    onDeleteTemplate = { id -> homeViewModel.deleteTemplate(id) },
                                                    onCreateNewTemplate = { onDismiss(); handleCreateNewTemplate() }
                                                )
                                            },
                                            onSubfolderNameSave = { subfolderId, name ->
                                                homeViewModel.saveNewFolderName(subfolderId, name, parentFolderId = row.folder.folderId, autoExpandsParent = true)
                                            },
                                            onRename = { newName -> homeViewModel.renameFolder(row.folder.folderId, newName) },
                                            onDelete = {
                                                if (rowMenuTarget.usesSelection) homeViewModel.deleteSelectedItems()
                                                else homeViewModel.trashFolder(row.folder.folderId)
                                            },
                                            onNameMenuOpenChange = onNameMenuOpenChange
                                        )
                                        is HomeItem.Note -> SidebarNoteRow(
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = TreeRowFadeInSpec,
                                                fadeOutSpec = TreeRowFadeOutSpec,
                                                placementSpec = TreeRowPlacementSpec
                                            ),
                                            note = row.note,
                                            level = row.level,
                                            guideLines = treeGuideLines.getOrElse(index) { ROOT_TREE_GUIDE_LINES },
                                            rowPositions = treeRowPositions,
                                            isActive = splitState.isShowing(DetailPane.Note(row.note.noteId)),
                                            isSelected = selectedNoteIds.contains(row.note.noteId),
                                            dragState = dragState,
                                            menu = rowMenuTarget.menu,
                                            onClick = { modifiers ->
                                                handleRowClick(treeRows, row.key, modifiers) { navigation.openNote(row.note.noteId) }
                                            },
                                            onOpenInSplitView = navigation.openInSplitViewAction(DetailPane.Note(row.note.noteId), rowMenuTarget.usesSelection),
                                            onToggleFavorite = {
                                                homeViewModel.setNotesFavorite(rowMenuTarget.noteIds, rowMenuTarget.menu.makeFavorite)
                                            },
                                            onDuplicate = { homeViewModel.duplicateNotes(rowMenuTarget.noteIds) },
                                            moveDestinations = moveDestinations,
                                            otherSpaceDestinations = otherSpaceDestinations,
                                            onMoveTo = { destination -> homeViewModel.moveNotes(rowMenuTarget.noteIds, destination) },
                                            loadMovePlaces = { homeViewModel.movePlaces(rowMenuTarget.noteIds) },
                                            loadMoveTables = { homeViewModel.tablesToMoveNotesTo(rowMenuTarget.noteIds) },
                                            onMoveToTable = { table -> homeViewModel.moveNotesToTable(rowMenuTarget.noteIds, table) },
                                            onCopyToSpace = { destination -> homeViewModel.copyNotesToSpace(rowMenuTarget.noteIds, destination) },
                                            onRename = { newTitle -> homeViewModel.renameNote(row.note.noteId, newTitle) },
                                            onDelete = {
                                                if (rowMenuTarget.usesSelection) homeViewModel.deleteSelectedItems()
                                                else homeViewModel.trashNote(row.note.noteId)
                                            },
                                            onNameMenuOpenChange = onNameMenuOpenChange
                                        )
                                    }
                                }
                            }

                            if (recentNotes.isNotEmpty()) {
                                item(key = "sb_recents_header") {
                                    SidebarSectionHeader(
                                        stringResource(Res.string.home_recents),
                                        isRecentsExpanded,
                                        { isRecentsExpanded = !isRecentsExpanded },
                                        modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = TreeRowPlacementSpec)
                                    )
                                }
                                if (isRecentsExpanded) {
                                    items(recentNotes, key = { "$RECENT_ROW_PREFIX${it.noteId}" }) { note ->
                                        SidebarNoteRow(
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = TreeRowFadeInSpec,
                                                fadeOutSpec = TreeRowFadeOutSpec,
                                                placementSpec = TreeRowPlacementSpec
                                            ),
                                            note = note, level = 0,
                                            isActive = splitState.isShowing(DetailPane.Note(note.noteId)),
                                            isSelected = false,
                                            dragState = dragState,
                                            onClick = { navigation.openNote(note.noteId) },
                                            onOpenInSplitView = navigation.openInSplitViewAction(DetailPane.Note(note.noteId)),
                                            onDuplicate = { homeViewModel.duplicateNotes(setOf(note.noteId)) },
                                            moveDestinations = moveDestinations,
                                            otherSpaceDestinations = otherSpaceDestinations,
                                            onMoveTo = { destination -> homeViewModel.moveNotes(setOf(note.noteId), destination) },
                                            loadMovePlaces = { homeViewModel.movePlaces(setOf(note.noteId)) },
                                            loadMoveTables = { homeViewModel.tablesToMoveNotesTo(setOf(note.noteId)) },
                                            onMoveToTable = { table -> homeViewModel.moveNotesToTable(setOf(note.noteId), table) },
                                            onCopyToSpace = { destination -> homeViewModel.copyNotesToSpace(setOf(note.noteId), destination) },
                                            onRename = { newTitle -> homeViewModel.renameNote(note.noteId, newTitle) },
                                            onDelete = { homeViewModel.trashNote(note.noteId) },
                                            rowKey = "$RECENT_ROW_PREFIX${note.noteId}",
                                            onNameMenuOpenChange = onNameMenuOpenChange
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val hasScrolledList by remember { derivedStateOf { sidebarListState.canScrollBackward } }
                    val topEdgeVisibility by animateFloatAsState(
                        if (hasScrolledList) 1f else 0f,
                        tween(180, easing = FastOutSlowInEasing),
                        label = "sidebar_top_edge"
                    )
                    val topEdgeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f).orHighContrastLine()
                    HorizontalDivider(
                        modifier = Modifier.align(Alignment.TopCenter),
                        thickness = 1.dp,
                        color = topEdgeColor.copy(alpha = topEdgeColor.alpha * topEdgeVisibility)
                    )

                    EmberrVerticalScrollbar(
                        listState = sidebarListState,
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 4.dp)
                    )
                }
            }

            DesktopSpaceBar(
                spaces = spaces,
                activeSpaceId = activeSpaceId,
                onOpenSpace = { spaceId -> spaceViewModel.openSpace(spaceId) },
                onNewSpaceNameSave = { spaceId, name -> spaceViewModel.saveNewSpaceName(spaceId, name) },
                onReorderSpaces = { orderedIds -> spaceViewModel.reorderSpaces(orderedIds) }
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = SIDEBAR_HORIZONTAL_PADDING + 16.dp, bottom = DESKTOP_SPACE_BAR_HEIGHT + 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isAiDisabled) {
                TopBarIconButton(
                    icon = painterResource(Res.drawable.astroid),
                    contentDescription = stringResource(Res.string.app_shell_ask_ai),
                    bgColor = MaterialTheme.colorScheme.background,
                    tint = MaterialTheme.colorScheme.primary,
                    tooltip = stringResource(Res.string.app_shell_ask_ai),
                    tooltipPosition = IconTooltipPosition.Above,
                    onClick = onAiIconTap
                )
            }
        }
    }
}

/** One sidebar row with an icon, a title and a small text at its end. */
@Composable
private fun OverviewRow(
    icon: Painter,
    title: String,
    subtitle: String,
    isSelected: Boolean = false,
    iconSize: Dp = 22.dp,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val rowBackground by animateColorAsState(
        sidebarRowBackground(isActive = isSelected, isSelected = false, isHovered = isHovered),
        tween(180, easing = FastOutSlowInEasing),
        label = "overview_bg_$title"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(rowBackground)
            .noRippleClickable(interactionSource, onClick)
            .heightIn(min = 40.dp)
            .padding(start = 4.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(8.dp))
        Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isSelected || isHovered) 0.9f else 0.55f),
                modifier = Modifier.size(iconSize)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            style = sidebarRowTextStyle,
            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isSelected) 1f else 0.82f),
            modifier = Modifier.weight(1f)
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
        )
    }
}

/** The thin line between two groups of sidebar rows. */
@Composable
private fun SidebarGroupSeparator() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f).orHighContrastLine()
    )
}

private const val FAVORITE_ROW_PREFIX = "sb_fav_"
private const val RECENT_ROW_PREFIX = "sb_recent_"

/** The notes and folders a right-click menu acts on, and the menu to show for them. */
private data class TreeRowMenuTarget(
    val noteIds: Set<String>,
    val folderIds: Set<String>,
    val usesSelection: Boolean,
    val menu: TreeSelectionMenu
)
