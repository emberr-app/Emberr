package com.emberr.presentation.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.emberr.presentation.shared.components.text.OTHERS_FOLDER_NAME
import com.emberr.presentation.shared.components.text.rememberNoteTitleNames
import com.emberr.presentation.shared.components.text.shownFolderName
import com.emberr.presentation.shared.editor.ViewModelEditorActions
import com.emberr.presentation.settings.home.SettingsSubPage
import com.emberr.presentation.shared.components.layout.LocalDesktopSidebarToggle
import com.emberr.presentation.sync.SyncViewModel
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.presentation.whatsnew.EmberrUpdatePeek
import com.emberr.presentation.daily.DailyEditorViewModel
import com.emberr.presentation.daily.DailyTimelineDialog
import com.emberr.presentation.home.HomeViewModel
import com.emberr.presentation.home.overview.OverviewSection
import com.emberr.domain.model.NoteSearchResult
import com.emberr.presentation.search.SearchViewModel
import com.emberr.presentation.search.dailyDateToOpen
import com.emberr.presentation.people.PersonView
import com.emberr.domain.people.personNoteIdOfBirthdayReminder
import dev.chrisbanes.haze.HazeState
import kotlin.time.Clock
import kotlinx.datetime.DateTimeUnit
import com.emberr.domain.reminders.ReminderClickBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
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
    data object Settings : DetailPane
    data object SelfHostSetup : DetailPane
    data object EmberrCloud : DetailPane
    data object About : DetailPane
    data object ColorTheme : DetailPane
    data object ImportNotes : DetailPane
    data object OpenSourceLicenses : DetailPane
    data object ThirdPartyServices : DetailPane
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

internal fun DetailPane?.settingsSubPage(): SettingsSubPage? = when (this) {
    DetailPane.SelfHostSetup -> SettingsSubPage.SELF_HOST
    DetailPane.EmberrCloud -> if (isDebugBuild) SettingsSubPage.EMBERR_CLOUD else null
    DetailPane.ImportNotes -> SettingsSubPage.IMPORT
    DetailPane.About -> SettingsSubPage.ABOUT
    DetailPane.ColorTheme -> SettingsSubPage.COLOR_THEME
    DetailPane.OpenSourceLicenses -> SettingsSubPage.OPEN_SOURCE_LICENSES
    DetailPane.ThirdPartyServices -> SettingsSubPage.THIRD_PARTY_SERVICES
    else -> null
}

internal fun SettingsSubPage?.toDetailPane(): DetailPane = when (this) {
    null -> DetailPane.Settings
    SettingsSubPage.SELF_HOST -> DetailPane.SelfHostSetup
    SettingsSubPage.EMBERR_CLOUD -> if (isDebugBuild) DetailPane.EmberrCloud else DetailPane.Settings
    SettingsSubPage.IMPORT -> DetailPane.ImportNotes
    SettingsSubPage.ABOUT -> DetailPane.About
    SettingsSubPage.COLOR_THEME -> DetailPane.ColorTheme
    SettingsSubPage.OPEN_SOURCE_LICENSES -> DetailPane.OpenSourceLicenses
    SettingsSubPage.THIRD_PARTY_SERVICES -> DetailPane.ThirdPartyServices
}

internal fun DetailPane.encode(): String = when (this) {
    is DetailPane.Daily -> "DAILY:${date}"
    DetailPane.Empty -> "PANEL:EMPTY"
    is DetailPane.Note -> "NOTE:${noteId}"
    DetailPane.Settings -> "PANEL:SETTINGS"
    DetailPane.SelfHostSetup -> "PANEL:SELFHOST"
    DetailPane.EmberrCloud -> "PANEL:EMBERR_CLOUD"
    DetailPane.About -> "PANEL:ABOUT"
    DetailPane.ColorTheme -> "PANEL:COLOR_THEME"
    DetailPane.ImportNotes -> "PANEL:IMPORT_NOTES"
    DetailPane.OpenSourceLicenses -> "PANEL:LICENSES"
    DetailPane.ThirdPartyServices -> "PANEL:THIRD_PARTY_SERVICES"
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
    raw == "PANEL:SETTINGS" -> DetailPane.Settings
    raw == "PANEL:SELFHOST" -> DetailPane.SelfHostSetup
    raw == "PANEL:EMBERR_CLOUD" -> if (isDebugBuild) DetailPane.EmberrCloud else DetailPane.Settings
    raw == "PANEL:ABOUT" -> DetailPane.About
    raw == "PANEL:COLOR_THEME" -> DetailPane.ColorTheme
    raw == "PANEL:IMPORT_NOTES" -> DetailPane.ImportNotes
    raw == "PANEL:LICENSES" -> DetailPane.OpenSourceLicenses
    raw == "PANEL:THIRD_PARTY_SERVICES" -> DetailPane.ThirdPartyServices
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

    LaunchedEffect(savedWidth) {
        if (!hasLoadedWidth) {
            panelWidth = savedWidth.dp
            hasLoadedWidth = true
        }
    }
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }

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

    LaunchedEffect(selectedDate) {
        val nearbyDateStrings = (-NEARBY_DAILY_PREFETCH_RADIUS..NEARBY_DAILY_PREFETCH_RADIUS).map { dayOffset ->
            selectedDate.plus(dayOffset, DateTimeUnit.DAY).toString()
        }
        dailyViewModel.evictPreviewCache(nearbyDateStrings.toSet())
        nearbyDateStrings.forEach { dateString -> dailyViewModel.prefetchDateIfNeeded(dateString) }
    }

    val isSelectionMode = selectedNoteIds.isNotEmpty() || selectedFolderIds.isNotEmpty()

    // Right panel state
    val lastOpenedState by settingsManager.lastOpenedDesktopStateFlow.collectAsState(initial = "")
    val activeSpaceId by spaceViewModel.activeSpaceId.collectAsState()

    val navigation = rememberDesktopNavigationState(
        settingsManager = settingsManager,
        isDailyNotesEnabled = isDailyNotesEnabled,
        selectedDailyDate = selectedDate,
        isSidebarVisible = isSidebarVisible,
        onSelectDailyDate = { date -> dailyViewModel.selectDate(date) }
    )
    val splitState = navigation.splitState
    var isPeeking by navigation::isPeeking

    LaunchedEffect(splitState.focusedPane) {
        SlowFrameReporter.currentScreenName = splitState.focusedPane?.let { pane -> pane::class.simpleName } ?: "Unknown"
    }

    LaunchedEffect(lastOpenedState, isLoading) {
        if (isLoading) return@LaunchedEffect
        fun restorablePane(decoded: DetailPane): DetailPane {
            val decodedOverviewSection = OverviewSection.entries.firstOrNull { section -> section.detailPane() == decoded }
            return when {
                decoded is DetailPane.Daily && !isDailyNotesEnabled -> DetailPane.Empty
                decoded is DetailPane.Empty && isDailyNotesEnabled -> DetailPane.Daily(today)
                decodedOverviewSection != null && decodedOverviewSection !in visibleOverviewSections ->
                    if (isDailyNotesEnabled) DetailPane.Daily(today) else DetailPane.Empty
                else -> decoded
            }
        }
        navigation.restoreOnce(lastOpenedState, today, ::restorablePane)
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
    LaunchedEffect(Unit) {
        DesktopSearchShortcutBus.requests.collect {
            if (!isSidebarVisibleNow) onToggleSidebar()
            sidebarState.shouldFocusSearchField = true
        }
    }

    val trashedNoteIds by remember {
        noteRepository.getTrashedNotes().map { trashedNotes -> trashedNotes.mapTo(HashSet()) { note -> note.noteId } }
    }.collectAsState(initial = emptySet())
    LaunchedEffect(trashedNoteIds) {
        splitState.panes
            .filter { pane -> pane is DetailPane.Note && pane.noteId in trashedNoteIds }
            .forEach(navigation::closePane)
    }

    LaunchedEffect(isSelectionMode) { onSelectionModeChange(isSelectionMode) }

    // Drag
    val dragState = rememberDesktopListDragState()
    var screenOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    val splitDropTarget by remember {
        derivedStateOf {
            val isDraggingNoteOverContent = dragState.dragging &&
                    dragState.isOutsideList &&
                    dragState.payload?.startsWith(DRAG_PREFIX_NOTE) == true
            if (isDraggingNoteOverContent) splitState.dropTargetAt(dragState.cursorInWindow) else null
        }
    }
    val hasOverviewRows = visibleOverviewSections.isNotEmpty()
    DisposableEffect(hasOverviewRows) {
        val isSidebarAtTop = sidebarState.listState.firstVisibleItemIndex == 0 &&
                sidebarState.listState.firstVisibleItemScrollOffset == 0
        if (isSidebarAtTop) sidebarState.listState.requestScrollToItem(0)
        onDispose {}
    }

    var previousSpaceId by remember { mutableStateOf(activeSpaceId) }

    var isOpeningReminderTarget by remember { mutableStateOf(false) }

    LaunchedEffect(activeSpaceId) {
        if (previousSpaceId == activeSpaceId) return@LaunchedEffect
        previousSpaceId = activeSpaceId

        val keepCurrentPane = isOpeningReminderTarget
        isOpeningReminderTarget = false

        splitState.closeUnfocusedPanesWhere { pane -> pane is DetailPane.Note }
        if (splitState.focusedPane is DetailPane.Note && !keepCurrentPane) {
            if (isDailyNotesEnabled) {
                dailyViewModel.selectDate(today)
                navigation.showPane(DetailPane.Daily(today))
            } else {
                navigation.showPane(DetailPane.Empty)
            }
        }
        sidebarState.listState.scrollToItem(0)
    }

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
                navigation.showPane(DetailPane.Calendar)
                isPeeking = false
                return@collect
            }
            if (target !is ReminderTarget.TaskNote) return@collect

            val isPersonNote = withContext(Dispatchers.IO) { noteRepository.getNoteById(target.noteId)?.kind == NoteKind.PERSON }
            if (isPersonNote) {
                openedPersonNoteId = target.noteId
                isPeeking = false
                return@collect
            }

            if (target.spaceId != activeSpaceId && target.spaceId != ACCOUNT_SPACE_ID) {
                isOpeningReminderTarget = true
                spaceViewModel.openSpace(target.spaceId)
            }

            val targetDate = target.dateString?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (target.isDaily && targetDate != null) {
                navigation.openDaily(targetDate)
            } else {
                navigation.showPane(DetailPane.Note(target.noteId))
                isPeeking = false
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
    LaunchedEffect(splitState.focusedPane) { isInboxOpen = false }

    // RIGHT PANEL
    val detailPaneContent = @Composable { pane: DetailPane? ->
        val isLeftmostPane = splitState.panes.isEmpty() || splitState.panes.first() == pane
        CompositionLocalProvider(
            LocalDesktopSidebarToggle provides if (!isSidebarVisible && isLeftmostPane) onToggleSidebar else null
        ) {
            DesktopDetailPane(
                pane = pane,
                hazeState = hazeState,
                isSidebarVisible = isSidebarVisible,
                isUpdatePeekShowing = isUpdatePeekShowing,
                dailyViewModel = dailyViewModel,
                syncViewModel = syncViewModel,
                noteRepository = noteRepository,
                navigation = navigation,
                onSelectionModeChange = onSelectionModeChange,
                onPickImage = onPickImage,
                onTakePhoto = onTakePhoto,
                onPickDocument = onPickDocument,
                onOpenFile = onOpenFile,
                onExportMarkdown = onExportMarkdown,
                onExportPdf = onExportPdf,
                onExportBackup = onExportBackup,
                onExportMarkdownVault = onExportMarkdownVault
            )
        }
    }

    CompositionLocalProvider(LocalEmberrBlurSource provides hazeState) {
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
                    panel = {
                        var canvasFullScreenContent by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
                        CompositionLocalProvider(LocalCanvasFullScreenOverlay provides { content -> canvasFullScreenContent = content }) {
                            Box(Modifier.fillMaxSize()) {
                                DesktopSplitLayout(
                                    splitState = splitState,
                                    hazeState = hazeState,
                                    dropTarget = splitDropTarget,
                                    onDividerDragEnd = navigation::saveOpenedState,
                                    paneContent = detailPaneContent
                                )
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
