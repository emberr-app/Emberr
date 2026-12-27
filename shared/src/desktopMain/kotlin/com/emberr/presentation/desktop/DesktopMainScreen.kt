// Desktop main window: sidebar, right panes, AI panel and the overlays drawn above them.
package com.emberr.presentation.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.domain.backup.manual.BackupContentChoice
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.util.export.MarkdownExport
import com.emberr.presentation.LocalCanvasFullScreenOverlay
import com.emberr.presentation.shared.components.layout.LocalIsTitleShownInTab
import com.emberr.presentation.shared.components.layout.LocalWindowOverlayHost
import com.emberr.presentation.shared.components.layout.WindowOverlayHost
import com.emberr.presentation.shared.components.text.OTHERS_FOLDER_NAME
import com.emberr.presentation.shared.components.text.rememberNoteTitleNames
import com.emberr.presentation.shared.components.text.shownFolderName
import com.emberr.presentation.shared.editor.ViewModelEditorActions
import com.emberr.presentation.sync.SyncViewModel
import com.emberr.presentation.whatsnew.EmberrUpdatePeek
import com.emberr.presentation.daily.DailyEditorViewModel
import com.emberr.presentation.daily.DailyTimelineDialog
import com.emberr.presentation.desktop.tabs.DesktopTabBar
import com.emberr.presentation.desktop.tabs.DesktopTabDragChip
import com.emberr.presentation.desktop.tabs.DesktopTabDragState
import com.emberr.presentation.desktop.tabs.DesktopTabShortcutBus
import com.emberr.presentation.desktop.tabs.loadShowableTabs
import com.emberr.presentation.home.note.LocalNoteTabOpener
import com.emberr.presentation.home.HomeViewModel
import com.emberr.presentation.home.overview.OverviewSection
import com.emberr.presentation.home.upload.UploadQuestionDialog
import com.emberr.domain.model.NoteSearchResult
import com.emberr.presentation.search.SearchViewModel
import com.emberr.presentation.search.dailyDateToOpen
import com.emberr.presentation.people.PersonView
import com.emberr.domain.people.personNoteIdOfBirthdayReminder
import dev.chrisbanes.haze.HazeState
import kotlinx.datetime.DateTimeUnit
import com.emberr.domain.reminders.ReminderClickBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import com.emberr.domain.reminders.ReminderTarget
import com.emberr.domain.reminders.ReminderTargetResolver
import com.emberr.domain.util.eventbus.WidgetCalendarItemBus
import com.emberr.presentation.shared.components.visuals.LocalEmberrBlurSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.sidebar
import emberr.shared.generated.resources.desktop_folder
import emberr.shared.generated.resources.home_note
import org.jetbrains.compose.resources.stringResource

// Right-panel state. Replaces Home's boolean flags.
sealed interface DetailPane {
    data class Daily(val date: LocalDate) : DetailPane
    data object Empty : DetailPane
    data class Note(val noteId: String) : DetailPane
    data object Trash : DetailPane
    data object People : DetailPane
    data object Properties : DetailPane
    data object Reminders : DetailPane
    data object Bookmarks : DetailPane
    data object Images : DetailPane
    data object Documents : DetailPane
    data object Calendar : DetailPane
    data object WhatsNew : DetailPane
}

internal fun paneForSearchResult(result: NoteSearchResult): DetailPane {
    val dailyDateString = result.dailyDateToOpen
    return if (dailyDateString != null) DetailPane.Daily(LocalDate.parse(dailyDateString)) else DetailPane.Note(result.note.noteId)
}

internal fun DetailPane.encode(): String = when (this) {
    is DetailPane.Daily -> "DAILY:${date}"
    DetailPane.Empty -> "PANEL:EMPTY"
    is DetailPane.Note -> "NOTE:${noteId}"
    DetailPane.Trash -> "PANEL:TRASH"
    DetailPane.People -> "PANEL:PEOPLE"
    DetailPane.Properties -> "PANEL:PROPERTIES"
    DetailPane.Reminders -> "PANEL:REMINDERS"
    DetailPane.Bookmarks -> "PANEL:BOOKMARKS"
    DetailPane.Images -> "PANEL:IMAGES"
    DetailPane.Documents -> "PANEL:DOCUMENTS"
    DetailPane.Calendar -> "PANEL:CALENDAR"
    DetailPane.WhatsNew -> "PANEL:WHATS_NEW"
}

internal fun decodeDetailPane(raw: String, today: LocalDate): DetailPane = when {
    raw.startsWith("DAILY:") -> runCatching { DetailPane.Daily(LocalDate.parse(raw.removePrefix("DAILY:"))) }
        .getOrElse { DetailPane.Daily(today) }
    raw.startsWith("NOTE:") -> DetailPane.Note(raw.removePrefix("NOTE:"))
    raw == "PANEL:EMPTY" -> DetailPane.Empty
    raw == "PANEL:TRASH" -> DetailPane.Trash
    raw == "PANEL:PEOPLE" -> DetailPane.People
    raw == "PANEL:PROPERTIES" -> DetailPane.Properties
    raw == "PANEL:REMINDERS" -> DetailPane.Reminders
    raw == "PANEL:BOOKMARKS" -> DetailPane.Bookmarks
    raw == "PANEL:IMAGES" -> DetailPane.Images
    raw == "PANEL:DOCUMENTS" -> DetailPane.Documents
    raw == "PANEL:CALENDAR" -> DetailPane.Calendar
    raw == "PANEL:WHATS_NEW" -> DetailPane.WhatsNew
    else -> DetailPane.Daily(today)
}

internal fun OverviewSection.detailPane(): DetailPane = when (this) {
    OverviewSection.TASKS -> DetailPane.Reminders
    OverviewSection.BOOKMARKS -> DetailPane.Bookmarks
    OverviewSection.IMAGES -> DetailPane.Images
    OverviewSection.DOCUMENTS -> DetailPane.Documents
}

private val DEFAULT_RAG_PANEL_WIDTH = 400.dp

private const val NEARBY_DAILY_PREFETCH_RADIUS = 3

/** Lays out the desktop window and routes sidebar actions to the panes they open. */
@Composable
fun DesktopMainScreen(
    homeViewModel: HomeViewModel = koinViewModel(),
    dailyViewModel: DailyEditorViewModel = koinViewModel(),
    syncViewModel: SyncViewModel = koinViewModel(),
    spaceViewModel: com.emberr.presentation.space.SpaceViewModel = koinViewModel(),
    searchViewModel: SearchViewModel = koinViewModel(),
    reminderTargetResolver: ReminderTargetResolver = koinInject(),
    settingsManager: SettingsManager = koinInject(),
    noteRepository: com.emberr.domain.repository.NoteRepository = koinInject(),
    isSidebarVisible: Boolean = true,
    sidebarWidth: Dp = 340.dp,
    onToggleSidebar: () -> Unit = {},
    onSelectionModeChange: (Boolean) -> Unit = {},
    onPickImage: (onPathSelected: (String) -> Unit) -> Unit = {},
    onTakePhoto: (onPathSelected: (String) -> Unit) -> Unit = {},
    onPickDocument: (onPathSelected: (String) -> Unit) -> Unit = {},
    onOpenFile: (filePath: String, mimeType: String) -> Unit = { _, _ -> },
    onExportMarkdown: (MarkdownExport) -> Unit = {},
    onExportPdf: (fileName: String, title: String, blocks: List<NoteBlock>) -> Unit = { _, _, _ -> },
    onExportBackup: (choice: BackupContentChoice) -> Unit = {},
    onExportMarkdownVault: (spaceIds: Set<String>) -> Unit = {},
    onAiIconTap: () -> Unit = {},
    isAiChatVisible: Boolean = false,
    ragViewModel: com.emberr.presentation.ai.RagViewModel? = null,
    onDismissAiChat: () -> Unit = {},
    isUpdatePeekDue: Boolean = false,
) {
    val hazeState = remember { HazeState() }
    var isUpdatePeekShowing by remember { mutableStateOf(false) }
    val savedWidth by settingsManager.desktopSidebarWidthFlow.collectAsState(initial = sidebarWidth.value)
    val isAiDisabled by settingsManager.aiFeaturesDisabledFlow.collectAsState(
        initial = settingsManager.isAiFeaturesDisabled()
    )
    val isDailyNotesEnabled by settingsManager.dailyNotesEnabledFlow.collectAsState(
        initial = settingsManager.isDailyNotesEnabled()
    )
    val isPanelBorderEnabled by settingsManager.panelBorderEnabledFlow.collectAsState(
        initial = settingsManager.isPanelBorderEnabled()
    )
    val panelBorderWidth by settingsManager.panelBorderWidthFlow.collectAsState(
        initial = settingsManager.getPanelBorderWidth()
    )
    var panelWidth by remember { mutableStateOf(sidebarWidth) }
    var hasLoadedWidth by remember { mutableStateOf(false) }
    var ragPanelWidth by remember { mutableStateOf(DEFAULT_RAG_PANEL_WIDTH) }

    // Takes over the saved sidebar width once.
    LaunchedEffect(savedWidth) {
        if (!hasLoadedWidth) {
            panelWidth = savedWidth.dp
            hasLoadedWidth = true
        }
    }
    val today by dailyViewModel.today.collectAsStateWithLifecycle()

    // Home data
    val isLoading by homeViewModel.isLoading.collectAsState()
    val favoriteNotes by homeViewModel.favoriteNotes.collectAsState()
    val recentNotes by homeViewModel.recentNotes.collectAsState()
    val selectedNoteIds by homeViewModel.selectedNoteIds.collectAsState()
    val selectedFolderIds by homeViewModel.selectedFolderIds.collectAsState()
    val foldersByParent by homeViewModel.foldersByParent.collectAsState()
    val notesByFolder by homeViewModel.notesByFolder.collectAsState()
    val visibleOverviewSections by homeViewModel.visibleOverviewSections.collectAsState()

    // Daily data (for strip + sheets)
    val selectedDate by dailyViewModel.selectedDate.collectAsState()

    // Loads the days around the shown one, so they open at once.
    LaunchedEffect(selectedDate) {
        val nearbyDateStrings = (-NEARBY_DAILY_PREFETCH_RADIUS..NEARBY_DAILY_PREFETCH_RADIUS).map { dayOffset ->
            selectedDate.plus(dayOffset, DateTimeUnit.DAY).toString()
        }
        dailyViewModel.evictPreviewCache(nearbyDateStrings.toSet())
        nearbyDateStrings.forEach { dateString -> dailyViewModel.prefetchDateIfNeeded(dateString) }
    }

    val isSelectionMode = selectedNoteIds.isNotEmpty() || selectedFolderIds.isNotEmpty()

    // Right panel state
    val activeSpaceId by spaceViewModel.activeSpaceId.collectAsState()

    val navigation = rememberDesktopNavigationState(
        settingsManager = settingsManager,
        isDailyNotesEnabled = isDailyNotesEnabled,
        selectedDailyDate = selectedDate,
        today = today,
        activeSpaceId = activeSpaceId,
        isSidebarVisible = isSidebarVisible,
        onSelectDailyDate = { date -> dailyViewModel.selectDate(date) }
    )
    val activeTab = navigation.activeTab
    val splitState = activeTab.splitState
    val tabStateHolder = rememberSaveableStateHolder()
    var isPeeking by navigation::isPeeking

    // Names the screen for the reports about slow frames.
    LaunchedEffect(splitState.focusedPane) {
        SlowFrameReporter.currentScreenName = splitState.focusedPane?.let { pane -> pane::class.simpleName } ?: "Unknown"
    }

    // Sheets
    var showTimelineDialog by remember { mutableStateOf(false) }
    val timelineLinkScope = rememberCoroutineScope()
    val timelineDays by dailyViewModel.timelineDays.collectAsState()
    val isTimelineLoading by dailyViewModel.isTimelineLoading.collectAsState()
    // Sidebar search
    val sidebarState = rememberDesktopSidebarState()
    val searchResults by searchViewModel.results.collectAsState()
    var openedPersonNoteId by remember { mutableStateOf<String?>(null) }
    val isSidebarVisibleNow by rememberUpdatedState(isSidebarVisible)
    // Shows the sidebar and focuses its search field when the search shortcut is pressed.
    LaunchedEffect(Unit) {
        DesktopSearchShortcutBus.requests.collect {
            if (!isSidebarVisibleNow) onToggleSidebar()
            sidebarState.shouldFocusSearchField = true
        }
    }

    val trashedNoteIds by remember {
        noteRepository.getTrashedNotes().map { trashedNotes -> trashedNotes.mapTo(HashSet()) { note -> note.noteId } }
    }.collectAsState(initial = emptySet())
    // Closes notes that were moved to the trash, in every tab.
    LaunchedEffect(trashedNoteIds) {
        navigation.closePanesWhere { pane -> pane is DetailPane.Note && pane.noteId in trashedNoteIds }
    }

    // Reports when notes or folders are selected in the sidebar.
    LaunchedEffect(isSelectionMode) { onSelectionModeChange(isSelectionMode) }

    // Drag
    val dragState = rememberDesktopListDragState()
    var screenOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    val splitDropTarget by remember {
        derivedStateOf {
            val isDraggingNoteOverContent = dragState.dragging &&
                    dragState.isOutsideList &&
                    dragState.payload?.startsWith(DRAG_PREFIX_NOTE) == true
            if (isDraggingNoteOverContent) navigation.splitState.dropTargetAt(dragState.cursorInWindow) else null
        }
    }
    val tabDragState = remember { DesktopTabDragState() }
    val tabDropTarget by remember { derivedStateOf { navigation.dropTargetOf(tabDragState) } }
    val hasOverviewRows = visibleOverviewSections.isNotEmpty()
    // Keeps the sidebar at its top when the overview rows come or go.
    DisposableEffect(hasOverviewRows) {
        val isSidebarAtTop = sidebarState.listState.firstVisibleItemIndex == 0 &&
                sidebarState.listState.firstVisibleItemScrollOffset == 0
        if (isSidebarAtTop) sidebarState.listState.requestScrollToItem(0)
        onDispose {}
    }

    // Loads the tabs of the active space at start and on every switch, without notes and screens that are gone or hidden.
    LaunchedEffect(isLoading, activeSpaceId) {
        if (isLoading || navigation.spaceIdOfTabs == activeSpaceId) return@LaunchedEffect
        val tabsToShow = loadShowableTabs(
            spaceId = activeSpaceId,
            settingsManager = settingsManager,
            noteRepository = noteRepository,
            today = today,
            isDailyNotesEnabled = isDailyNotesEnabled,
            visibleOverviewSections = visibleOverviewSections
        )
        if (navigation.hasLoadedTabs) {
            navigation.switchToTabsOf(activeSpaceId, tabsToShow, shownDailyDate = selectedDate)
            sidebarState.listState.requestScrollToItem(0)
        } else {
            navigation.showFirstTabs(activeSpaceId, tabsToShow)
        }
    }

    // Opens the event, person or note of a clicked reminder.
    LaunchedEffect(Unit) {
        ReminderClickBus.pendingReminderId.filterNotNull().collect { reminderId ->
            val birthdayPersonNoteId = personNoteIdOfBirthdayReminder(reminderId)
            if (birthdayPersonNoteId != null) {
                ReminderClickBus.consumePendingReminderId()
                openedPersonNoteId = birthdayPersonNoteId
                isPeeking = false
                return@collect
            }

            val target = withContext(Dispatchers.IO) { reminderTargetResolver.resolve(reminderId) }
            ReminderClickBus.consumePendingReminderId()
            if (target is ReminderTarget.Event) {
                WidgetCalendarItemBus.requestItem(target.eventId, target.shownDateString)
                navigation.openPane(DetailPane.Calendar)
                return@collect
            }
            if (target !is ReminderTarget.TaskNote) return@collect

            val isPersonNote = withContext(Dispatchers.IO) { noteRepository.getNoteById(target.noteId)?.kind == NoteKind.PERSON }
            if (isPersonNote) {
                openedPersonNoteId = target.noteId
                isPeeking = false
                return@collect
            }

            val targetDate = target.dateString?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val targetPane = if (target.isDaily && targetDate != null) DetailPane.Daily(targetDate) else DetailPane.Note(target.noteId)
            if (target.spaceId != activeSpaceId && target.spaceId != ACCOUNT_SPACE_ID) {
                navigation.openPaneAfterEntering(target.spaceId, targetPane)
                spaceViewModel.openSpace(target.spaceId)
            } else {
                navigation.openPane(targetPane)
            }
        }
    }

    val dropNoteOnContent: (String, Offset) -> Unit = { payload, cursorInWindow ->
        val dropTarget = splitState.dropTargetAt(cursorInWindow)
        if (payload.startsWith(DRAG_PREFIX_NOTE) && dropTarget != null) {
            val droppedNoteId = payload.removePrefix(DRAG_PREFIX_NOTE)
            val droppedPane = searchResults.firstOrNull { result -> result.note.noteId == droppedNoteId }
                ?.let { result -> paneForSearchResult(result) }
                ?: DetailPane.Note(droppedNoteId)
            splitState.dropPane(droppedPane, dropTarget)
            if (droppedPane is DetailPane.Daily && splitState.isShowing(droppedPane)) dailyViewModel.selectDate(droppedPane.date)
            isPeeking = false
        }
    }

    var isInboxOpen by remember { mutableStateOf(false) }
    // Closes the Inbox when another screen opens.
    LaunchedEffect(splitState.focusedPane) { isInboxOpen = false }

    // RIGHT PANEL
    val detailPaneContent = @Composable { pane: DetailPane? ->
        CompositionLocalProvider(LocalIsTitleShownInTab provides !splitState.isSplit) {
            DesktopDetailPane(
                pane = pane,
                hazeState = hazeState,
                isUpdatePeekShowing = isUpdatePeekShowing,
                dailyViewModel = dailyViewModel,
                noteRepository = noteRepository,
                navigation = navigation,
                onSelectionModeChange = onSelectionModeChange,
                onPickImage = onPickImage,
                onTakePhoto = onTakePhoto,
                onPickDocument = onPickDocument,
                onOpenFile = onOpenFile,
                onExportMarkdown = onExportMarkdown,
                onExportPdf = onExportPdf
            )
        }
    }

    val windowOverlayHost = remember { WindowOverlayHost() }
    // Runs the tab shortcuts, but not while the Inbox or a dialog is on top.
    LaunchedEffect(Unit) {
        DesktopTabShortcutBus.presses.collect { shortcut ->
            val isScreenCovered = navigation.settingsDialog.isOpen ||
                isInboxOpen ||
                showTimelineDialog ||
                openedPersonNoteId != null ||
                windowOverlayHost.overlays.isNotEmpty()
            if (!isScreenCovered) navigation.runTabShortcut(shortcut)
        }
    }

    val openNoteInTab: (String) -> Unit = remember(navigation) { { noteId -> navigation.openNote(noteId) } }
    CompositionLocalProvider(
        LocalNoteTabOpener provides openNoteInTab,
        LocalEmberrBlurSource provides hazeState,
        LocalWindowOverlayHost provides windowOverlayHost
    ) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coordinates -> screenOriginInWindow = coordinates.positionInWindow() }
            ) {
                DesktopMainLayout(
                    isSidebarVisible = isSidebarVisible,
                    sidebarWidth = panelWidth,
                    onSidebarWidthChange = { newWidth -> panelWidth = newWidth },
                    onSidebarResizeFinished = { settingsManager.saveDesktopSidebarWidth(panelWidth.value) },
                    isPeeking = isPeeking,
                    onPeekingChange = { shouldPeek -> isPeeking = shouldPeek },
                    isPanelBorderEnabled = isPanelBorderEnabled,
                    panelBorderWidth = panelBorderWidth.dp,
                    isAiPanelVisible = isAiChatVisible && ragViewModel != null,
                    aiPanelWidth = ragPanelWidth,
                    onAiPanelWidthChange = { newWidth -> ragPanelWidth = newWidth },
                    hazeState = hazeState,
                    sidebar = {
                        DesktopSidebarPanel(
                            sidebarState = sidebarState,
                            navigation = navigation,
                            homeViewModel = homeViewModel,
                            searchViewModel = searchViewModel,
                            spaceViewModel = spaceViewModel,
                            dragState = dragState,
                            hazeState = hazeState,
                            selectedDailyDate = selectedDate,
                            today = today,
                            isDailyNotesEnabled = isDailyNotesEnabled,
                            isAiDisabled = isAiDisabled,
                            onToggleSidebar = onToggleSidebar,
                            onAiIconTap = onAiIconTap,
                            onOpenTimeline = {
                                dailyViewModel.loadTimeline()
                                showTimelineDialog = true
                            },
                            onOpenPerson = { personNoteId -> openedPersonNoteId = personNoteId },
                            onDropNoteOutsideList = dropNoteOnContent,
                            isInboxOpen = isInboxOpen,
                            onToggleInbox = {
                                isInboxOpen = !isInboxOpen
                                isPeeking = false
                            }
                        )
                    },
                    tabBar = {
                        DesktopTabBar(
                            navigation = navigation,
                            noteRepository = noteRepository,
                            today = today,
                            isSidebarVisible = isSidebarVisible,
                            onShowSidebar = onToggleSidebar,
                            dragState = tabDragState
                        )
                    },
                    panel = {
                        var canvasFullScreenContent by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
                        CompositionLocalProvider(LocalCanvasFullScreenOverlay provides { content -> canvasFullScreenContent = content }) {
                            Box(Modifier.fillMaxSize()) {
                                key(activeTab.id) {
                                    tabStateHolder.SaveableStateProvider(activeTab.id) {
                                        DesktopSplitLayout(
                                            splitState = splitState,
                                            hazeState = hazeState,
                                            dropTarget = splitDropTarget ?: tabDropTarget,
                                            onDividerDragEnd = navigation::saveOpenedState,
                                            paneContent = detailPaneContent
                                        )
                                    }
                                }
                            }
                        }
                        DesktopInboxPanel(
                            isOpen = isInboxOpen,
                            onClose = { isInboxOpen = false },
                            navigation = navigation
                        )
                        canvasFullScreenContent?.let { content ->
                            Box(Modifier.zIndex(11f)) { content() }
                        }
                        EmberrUpdatePeek(
                            isDue = isUpdatePeekDue,
                            canShow = true,
                            isWhatsNewOpen = DetailPane.WhatsNew in splitState.panes,
                            onOpenWhatsNew = navigation::openWhatsNew,
                            hazeState = hazeState,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 32.dp),
                            onPeekingChange = { isPeeking -> isUpdatePeekShowing = isPeeking }
                        )
                    },
                    aiPanel = {
                        if (ragViewModel != null) {
                            com.emberr.presentation.ai.AiChatPanel(
                                onDismiss = onDismissAiChat,
                                viewModel = ragViewModel,
                                modifier = Modifier.fillMaxSize(),
                                onPickDocument = onPickDocument
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                DesktopSettingsDialog(
                    navigation = navigation,
                    syncViewModel = syncViewModel,
                    onExportBackup = onExportBackup,
                    onExportMarkdownVault = onExportMarkdownVault
                )
                UploadQuestionDialog()
                windowOverlayHost.DrawOverlays()

                val noteTitleNames = rememberNoteTitleNames()
                val noteDragLabel = stringResource(Res.string.home_note)
                val folderDragLabel = stringResource(Res.string.desktop_folder)
                val othersFolderLabel = shownFolderName(OTHERS_FOLDER_NAME)
                DesktopListDragChip(
                    dragState = dragState,
                    containerOriginInWindow = screenOriginInWindow,
                    labelForPayload = { payload ->
                        when {
                            payload.startsWith(DRAG_PREFIX_NOTE) -> {
                                val id = payload.removePrefix(DRAG_PREFIX_NOTE)
                                (notesByFolder.values.flatten() + favoriteNotes + recentNotes + searchResults.map { it.note })
                                    .find { it.noteId == id }?.title?.let { noteTitleNames.shown(it) } ?: noteDragLabel
                            }
                            payload.startsWith(DRAG_PREFIX_FOLDER) -> {
                                val id = payload.removePrefix(DRAG_PREFIX_FOLDER)
                                foldersByParent.values.flatten().find { it.folderId == id }?.name?.let { if (it == OTHERS_FOLDER_NAME) othersFolderLabel else it } ?: folderDragLabel
                            }
                            else -> ""
                        }
                    }
                )

                DesktopTabDragChip(
                    dragState = tabDragState,
                    isOverPage = tabDropTarget != null,
                    containerOriginInWindow = screenOriginInWindow,
                    noteRepository = noteRepository,
                    today = today
                )

                openedPersonNoteId?.let { personNoteId ->
                    PersonView(personNoteId = personNoteId, onDismiss = { openedPersonNoteId = null })
                }

                // Sheets
                if (showTimelineDialog) {
                    val timelineEditorActions = remember(dailyViewModel, onOpenFile) {
                        object : ViewModelEditorActions(dailyViewModel, onPickImage, onTakePhoto, onPickDocument, onOpenFile) {
                            override fun onOpenTaskOptions(blockId: String, occurrenceDate: String?) {}
                            override fun onInsertMediaBlock(type: String) = dailyViewModel.insertNewMediaBlock(type)
                            override fun onNoteLinkClick(noteId: String) {
                                showTimelineDialog = false
                                dailyViewModel.clearTimeline()
                                // Opens the linked note, or the page of a person.
                                timelineLinkScope.launch {
                                    val isPersonNote = withContext(Dispatchers.IO) {
                                        runCatching { noteRepository.getNoteById(noteId)?.kind == NoteKind.PERSON }.getOrDefault(false)
                                    }
                                    if (isPersonNote) openedPersonNoteId = noteId else navigation.openNote(noteId)
                                }
                            }
                        }
                    }

                    DailyTimelineDialog(
                        days = timelineDays,
                        isLoading = isTimelineLoading,
                        anchorDate = selectedDate,
                        today = today,
                        editorActions = timelineEditorActions,
                        onDismiss = {
                            showTimelineDialog = false
                            dailyViewModel.clearTimeline()
                        },
                        onBlockClick = { date, blockId ->
                            showTimelineDialog = false
                            dailyViewModel.clearTimeline()
                            navigation.openDaily(date)
                            dailyViewModel.openTimelineBlock(date, blockId)
                        }
                    )
                }
            }
        }
    }
}
