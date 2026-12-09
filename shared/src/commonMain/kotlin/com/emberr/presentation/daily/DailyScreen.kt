package com.emberr.presentation.daily

import com.emberr.domain.util.eventbus.WidgetComposeRequest
import com.emberr.domain.util.eventbus.WidgetComposeRequestBus
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.CredentialsEdit
import com.emberr.data.local.prefs.SettingsManager
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.daily_calendar
import emberr.shared.generated.resources.daily_click_to_write_your_thoughts
import emberr.shared.generated.resources.daily_more_settings
import emberr.shared.generated.resources.daily_open_calendar
import emberr.shared.generated.resources.daily_open_timeline
import emberr.shared.generated.resources.daily_settings
import emberr.shared.generated.resources.daily_tap_to_write_your_thoughts
import emberr.shared.generated.resources.daily_timeline
import emberr.shared.generated.resources.daily_today
import emberr.shared.generated.resources.note_empty_note_placeholder
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PropertyDateRange
import com.emberr.domain.model.TextAlignment
import com.emberr.presentation.shared.components.KmpBackHandler
import com.emberr.presentation.shared.editor.markdown.copyEmberrBlocks
import com.emberr.presentation.shared.editor.selection.BlockSelectionPill
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.movie.MovieBlockEditor
import com.emberr.presentation.shared.editor.blockViews.movie.WatchlistBlockEditor
import com.emberr.presentation.shared.editor.EditorActions
import com.emberr.presentation.shared.editor.selection.CrossBlockTextRange
import com.emberr.presentation.shared.editor.markdown.MarkdownShortcut
import com.emberr.presentation.shared.editor.move.BlockDropTarget
import com.emberr.presentation.shared.editor.move.BlockMoveDirection
import com.emberr.presentation.shared.editor.EditorScreen
import com.emberr.presentation.shared.editor.selection.SelectionModeObserver
import com.emberr.presentation.shared.editor.toolbar.MobileMenuState
import com.emberr.presentation.shared.editor.EditorEventBus
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlinx.datetime.daysUntil
import com.emberr.presentation.shared.editor.toolbar.EditorToolbar
import com.emberr.presentation.shared.editor.GlobalEditorState
import kotlinx.datetime.LocalDate
import kotlin.math.abs
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.domain.model.TableCellStyle
import com.emberr.domain.quote.DailyQuote
import com.emberr.domain.quote.DailyQuoteLibrary
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.calendar.CalendarViewModel
import com.emberr.presentation.calendar.EventEditorSheetHost
import com.emberr.presentation.calendar.RecurrenceScopeChooser
import com.emberr.presentation.shared.UserSettings
import com.emberr.presentation.shared.components.EmberrBlur
import com.emberr.presentation.shared.components.EmberrBottomSheet
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrTopHeaderBar
import com.emberr.presentation.shared.TopBarFadeStyle
import com.emberr.presentation.shared.components.LocalTopHeaderButtonTint
import com.emberr.presentation.shared.components.TopHeaderButtonTint
import com.emberr.presentation.shared.components.rememberTopBarFadeStyle
import com.emberr.presentation.shared.components.TopHeaderTitlePlacement
import com.emberr.presentation.shared.components.TopBarIconButton
import com.emberr.presentation.shared.components.topHeaderBarPadding
import com.emberr.presentation.shared.components.TopBarIconButtonGroup
import com.emberr.presentation.shared.components.TopBarIconButtonItem
import com.emberr.presentation.shared.components.MobileStartTitleExtraPadding
import com.emberr.presentation.shared.components.mobileMenuArea
import com.emberr.presentation.shared.components.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.mobileMenuTrigger
import com.emberr.presentation.shared.components.rememberMobileMenuAnchor
import com.emberr.presentation.shared.editor.selection.BlockStyleBar
import com.emberr.presentation.shared.editor.columns.NoColumnRowsOnScreen
import com.emberr.ui.theme.NotePaperTextureBox
import com.emberr.ui.theme.PaperTextureArea
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.history2
import org.jetbrains.compose.resources.painterResource
import com.emberr.domain.util.time.shortWeekdayName

private val DailyHeaderBaseBlurHeight = 140.dp
private val DailyHeaderBaseGradientHeight = 240.dp

@Composable
fun DailyScreen(
    onSelectionModeChange: (Boolean) -> Unit = {},
    bottomContentPadding: Dp = 0.dp,
    onPickImage: (onPathSelected: (String) -> Unit) -> Unit = {},
    onTakePhoto: (onPathSelected: (String) -> Unit) -> Unit = {},
    onPickDocument: (onPathSelected: (String) -> Unit) -> Unit = {},
    onOpenFile: (filePath: String, mimeType: String) -> Unit = { _, _ -> },
    onNavigateToEditor: (String) -> Unit = {},
    onNavigateToCalendar: () -> Unit = {},
    onNavigateToPeople: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToProperties: () -> Unit = {},
    onNavigateToTrash: () -> Unit = {},
    showAddNoteDialog: Boolean = false,
    isSearchActive: Boolean = false,
    dateArg: String? = null,
    viewModel: DailyEditorViewModel = koinViewModel(),
    calendarViewModel: CalendarViewModel = koinViewModel()
) {
    val hazeState = remember { HazeState() }

    val allLinkableNotes by viewModel.allLinkableNotes.collectAsState()

    val clipboardManager = LocalClipboardManager.current
    val blocks by viewModel.visibleBlocks.collectAsState()
    val columnRowsOnScreen by viewModel.columnRowsOnScreen.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val selectedBlockIds by viewModel.selectedBlockIds.collectAsState()
    val focusRequest by viewModel.focusRequest.collectAsState()
    val selectionRequest by viewModel.selectionRequest.collectAsState()
    val loadedDateString by viewModel.loadedDateString.collectAsState()
    val previewCache by viewModel.previewCache.collectAsState()
    val previewColumnRows by viewModel.previewColumnRows.collectAsState()
    val canUndo by viewModel.canUndo.collectAsState()
    val canRedo by viewModel.canRedo.collectAsState()
    val pendingRecurringDeletion by viewModel.pendingRecurringDeletion.collectAsState()

    val initialDate = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val initialPage = remember { Int.MAX_VALUE / 2 }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { Int.MAX_VALUE })

    val isSelectionMode = selectedBlockIds.isNotEmpty()
    val selectedBlocksList = blocks.filter { it.id in selectedBlockIds }
    val isSelectionPinned = selectedBlocksList.isNotEmpty() && selectedBlocksList.all { it.isPinned }

    var showBlockStyleBar by remember { mutableStateOf(false) }
    LaunchedEffect(isSelectionMode) {
        if (!isSelectionMode) showBlockStyleBar = false
    }

    var showCalendarSheet by remember { mutableStateOf(false) }
    var showTimelineDialog by remember { mutableStateOf(false) }
    val timelineDays by viewModel.timelineDays.collectAsState()
    val isTimelineLoading by viewModel.isTimelineLoading.collectAsState()

    // User Settings
    var showSettingsMenu by remember { mutableStateOf(false) }
    val userSettingsMenuAnchor = rememberMobileMenuAnchor()

    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)

    var isKeyboardOpen by remember { mutableStateOf(false) }
    var previousImeBottom by remember { mutableIntStateOf(0) }

    LaunchedEffect(imeBottom) {
        if (imeBottom > 0 && imeBottom >= previousImeBottom) {
            isKeyboardOpen = true
        } else if (imeBottom < previousImeBottom) {
            isKeyboardOpen = false
        }

        if (imeBottom == 0) {
            isKeyboardOpen = false
        }
        previousImeBottom = imeBottom
    }

    val pendingWidgetRequest by WidgetComposeRequestBus.pendingRequests.collectAsState()
    var startTypingAtEndOnDate by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingWidgetRequest) {
        if (WidgetComposeRequestBus.consume(WidgetComposeRequest.CONTINUE_DAILY)) {
            startTypingAtEndOnDate = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
        }
    }

    // Lets a search result (or any other future deep link) jump straight to a specific day.
    // Mirrors what the in-screen calendar picker already does: calling viewModel.selectDate()
    // updates _selectedDate, which the LaunchedEffect(selectedDate) below picks up to scroll
    // the pager. Keyed on dateArg so re-tapping the same search result while already on this
    // screen re-triggers the jump even though the composable itself isn't recreated.
    LaunchedEffect(dateArg) {
        dateArg?.let { viewModel.selectDate(LocalDate.parse(it)) }
    }

    val showToolbar = !isSelectionMode && !showAddNoteDialog && !showTimelineDialog &&
        !isSearchActive && isKeyboardOpen && GlobalEditorState.focusedFieldsHidingToolbar == 0

    val calendarTaskMap by viewModel.calendarTaskMap.collectAsState()
    var showNoteLinkMenu by remember { mutableStateOf(false) }
    var showCanvasLinkMenu by remember { mutableStateOf(false) }
    var showDatabaseLinkMenu by remember { mutableStateOf(false) }

    var eventOptionsTargetBlockId by remember { mutableStateOf<String?>(null) }
    var eventOptionsOccurrenceDate by remember { mutableStateOf<String?>(null) }

    SelectionModeObserver(
        isSelectionMode || GlobalEditorState.clearTextSelectionAcrossBlocks != null || GlobalEditorState.isDraggingBlocks,
        onSelectionModeChange
    )

    KmpBackHandler(enabled = showSettingsMenu) {
        showSettingsMenu = false
    }
    KmpBackHandler(enabled = showCalendarSheet) {
        showCalendarSheet = false
    }
    KmpBackHandler(enabled = isSelectionMode) {
        viewModel.clearSelection()
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                viewModel.selectDate(initialDate.plus((page - initialPage).toLong(), DateTimeUnit.DAY))
            }
    }

    LaunchedEffect(selectedDate) {
        GlobalEditorState.currentlyFocusedBlockId = null
        val targetPage = initialPage + initialDate.daysUntil(selectedDate)
        if (pagerState.currentPage != targetPage && !pagerState.isScrollInProgress) {
            if (abs(pagerState.currentPage - targetPage) > 3) {
                pagerState.scrollToPage(targetPage)
            } else {
                pagerState.animateScrollToPage(targetPage)
            }
        }
        val keepDates = (-2..2).map { offset ->
            selectedDate.plus(offset.toLong(), DateTimeUnit.DAY).toString()
        }.toSet()
        viewModel.evictPreviewCache(keepDates)
    }

    val sharedEditorActions = remember(viewModel, onOpenFile) {
        object : EditorActions {
            override fun onClearSlashQuery() = viewModel.clearActiveSlashQuery()
            override fun onReplaceSlashQuery(replacement: String) = viewModel.replaceActiveSlashQuery(replacement)
            override fun onClearFocusRequest() = viewModel.clearFocusRequest()
            override fun onUpdateText(id: String, text: String) = viewModel.updateBlockText(id, text)
            override fun onToggleCheckbox(id: String, checked: Boolean) = viewModel.toggleCheckbox(id, checked)
            override fun onToggleExpand(id: String) = viewModel.toggleFoldedState(id)
            override fun onFocusBlock(id: String) = viewModel.setFocusedBlock(id)
            override fun onChangeBlockType(type: String) = viewModel.changeFocusedBlockType(type)
            override fun onToggleFormat(format: String) = viewModel.toggleFormat(format)
            override fun onFormattingShortcut(format: String) = viewModel.toggleFormatFromShortcut(format)
            override fun onAdjustIndentation(increase: Boolean) = viewModel.adjustIndentation(increase)
            override fun onSetBlockAlignment(alignment: TextAlignment) = viewModel.setFocusedBlockAlignment(alignment)
            override fun onEnterPressed(id: String, before: String, after: String) = viewModel.handleEnter(id, before, after)
            override fun onShiftEnterPressed(id: String, before: String, after: String) = viewModel.handleShiftEnter(id, before, after)
            override fun onBackspaceOnEmpty(id: String) = viewModel.handleBackspaceOnEmpty(id)
            override fun onBackspaceAtStartOfText(id: String) = viewModel.handleBackspaceAtStartOfText(id)
            override fun onDeleteAtEndOfText(id: String) = viewModel.handleDeleteAtEndOfText(id)
            override val canEditTextAcrossBlocks = true
            override fun onBlocksToCopy(range: CrossBlockTextRange, visibleBlocksInRange: List<NoteBlock>) =
                viewModel.blocksToCopy(range, visibleBlocksInRange)
            override fun onReplaceTextAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>, replacement: String) =
                viewModel.replaceTextAcrossBlocks(range, blockIdsInRange, replacement)
            override fun onPasteMarkdown(blockId: String, replacedStart: Int, replacedEnd: Int, markdown: String) =
                viewModel.pasteMarkdown(blockId, replacedStart, replacedEnd, markdown)
            override fun onMarkdownShortcut(blockId: String, literalText: String, shortcut: MarkdownShortcut) =
                viewModel.applyMarkdownShortcut(blockId, literalText, shortcut)
            override fun onPasteOverTextAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>, pastedText: String) =
                viewModel.pasteOverTextAcrossBlocks(range, blockIdsInRange, pastedText)
            override fun onToggleFormatAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>, format: String) =
                viewModel.toggleFormatAcrossBlocks(range, blockIdsInRange, format)
            override fun onSplitAtTextAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>) =
                viewModel.splitAtTextAcrossBlocks(range, blockIdsInRange)
            override fun onAdjustIndentationOfBlocks(blockIds: Set<String>, increase: Boolean) =
                viewModel.adjustIndentationOfBlocks(blockIds, increase)
            override fun canMoveBlock(blockId: String) = viewModel.canMoveBlock(blockId)
            override fun onMoveBlocks(blockIds: Set<String>, target: BlockDropTarget) =
                viewModel.moveBlocks(blockIds, target)
            override fun indentationLevelAfterDrop(blockIds: Set<String>, target: BlockDropTarget) =
                viewModel.indentationLevelAfterDrop(blockIds, target)
            override fun onSetColumnWidthShares(widthSharesByColumnId: Map<String, Float>) =
                viewModel.setColumnWidthShares(widthSharesByColumnId)
            override fun onMoveBlocksOneStep(blockIds: Set<String>, direction: BlockMoveDirection) =
                viewModel.moveBlocksOneStep(blockIds, direction)
            override fun onToggleSelection(id: String) = viewModel.toggleSelection(id)
            override fun onUpdateReminder(id: String, timestamp: Long?, allDay: AllDaySpan?) = viewModel.updateReminder(id, timestamp, allDay)
            override fun onOpenEventOptions(blockId: String, occurrenceDate: String?) {
                eventOptionsTargetBlockId = blockId
                eventOptionsOccurrenceDate = occurrenceDate
            }
            override fun onUrlSubmit(id: String, url: String) = viewModel.handleUrlSubmit(id, url)
            override fun onImagePicked(id: String, uri: String) = viewModel.handleImagePicked(id, uri)
            override fun onPasteImage(blockId: String): Boolean {
                viewModel.pasteImageFromClipboard(blockId)
                return true
            }
            override fun onFillImageFromClipboard(blockId: String) = viewModel.fillImageBlockFromClipboard(blockId)
            override fun onImageFromKeyboard(blockId: String, uriString: String, onImageSaved: () -> Unit): Boolean {
                viewModel.pasteImageFromKeyboard(blockId, uriString, onImageSaved)
                return true
            }
            override fun onDocumentPicked(id: String, uri: String) = viewModel.handleDocumentPicked(id, uri)
            override fun onAddBlankBlock() = viewModel.addBlankBlockBelowFocused()
            override fun onInsertMediaBlock(type: String) {
                when (type) {
                    "linked_note" -> showNoteLinkMenu = true
                    "linked_canvas" -> showCanvasLinkMenu = true
                    "linked_database" -> showDatabaseLinkMenu = true
                    else -> viewModel.insertNewMediaBlock(type)
                }
            }
            override fun canInsertColumnsAt(blockId: String) = viewModel.canInsertColumnsAt(blockId)
            override fun onInsertColumns(columnCount: Int) = viewModel.insertColumns(columnCount)
            override fun onInsertLinkedNoteBlock(noteId: String) =
                viewModel.insertNewMediaBlock("linked_note", linkedNoteId = noteId)
            override fun onInsertCanvasBlock(canvasNoteId: String) =
                viewModel.insertNewMediaBlock("canvas", canvasNoteId = canvasNoteId)
            override suspend fun getLinkableCanvases() = viewModel.getLinkableCanvases()
            override fun onInsertLinkedDatabaseBlock(databaseId: String) =
                viewModel.insertNewMediaBlock("linked_database", databaseId = databaseId)
            override suspend fun getLinkableDatabases() = viewModel.getLinkableDatabases()
            override fun onOutsideTap() {}
            override fun onVoiceRecorded(id: String, filePath: String, duration: Int) = viewModel.handleVoiceRecorded(id, filePath, duration)
            override fun onRemoveVoice(id: String) = viewModel.handleRemoveVoice(id)
            override fun onDeleteBlock(id: String) = viewModel.deleteBlock(id)
            override fun onImageLinkSubmitted(blockId: String, address: String) = viewModel.handleImageLinkSubmitted(blockId, address)
            override val imageLinkFetches get() = viewModel.imageLinkFetches
            override fun onRequestImagePicker(blockId: String) {
                onPickImage { path -> viewModel.handleImagePicked(blockId, path) }
            }
            override fun onRequestCamera(blockId: String) {
                onTakePhoto { path -> viewModel.handleImagePicked(blockId, path) }
            }
            override fun onRequestDocumentPicker(blockId: String) {
                onPickDocument { path -> viewModel.handleDocumentPicked(blockId, path) }
            }
            override fun onOpenFile(filePath: String, mimeType: String) {
                onOpenFile(filePath, mimeType)
            }
            override fun onStartRecording() = viewModel.startHardwareRecording()
            override fun onStopRecording(blockId: String, cancel: Boolean) = viewModel.stopHardwareRecording(blockId, cancel)
            override fun onPlayAudio(filePath: String, onComplete: () -> Unit) = viewModel.playAudio(filePath, onComplete)
            override fun onStopAudio() = viewModel.stopAudio()
            override fun onTogglePin() = viewModel.togglePinSelectedBlocks()
            override fun onUpdateTable(id: String, rows: List<List<String>>) =
                viewModel.updateTable(id, rows)
            override fun onChangeTableShape(id: String, rows: List<List<String>>, rowIds: List<String>, columnIds: List<String>) =
                viewModel.changeTableShape(id, rows, rowIds, columnIds)
            override fun onUpdateCredentials(id: String, edit: CredentialsEdit) =
                viewModel.updateCredentials(id, edit)
            override fun onUpdateTableStyle(
                id: String,
                cellStyles: Map<String, TableCellStyle>,
                rowStyles: Map<String, TableCellStyle>,
                columnStyles: Map<String, TableCellStyle>
            ) = viewModel.updateTableStyle(id, cellStyles, rowStyles, columnStyles)
            override fun onAddBlockAbove(id: String) = viewModel.addBlockAbove(id)
            override fun onAddBlockBelow(id: String) = viewModel.addBlockBelow(id)
            override fun onNoteLinkClick(noteId: String) = onNavigateToEditor(noteId)
            override fun onCreateLinkedNote(title: String): String {
                return viewModel.createLinkedNote(title)
            }
            override suspend fun getNoteMetadata(noteId: String) = viewModel.getNoteMetadata(noteId)
            override fun onUpdateLinkedNoteOptions(id: String, showIcon: Boolean, showCoverImage: Boolean) =
                viewModel.updateLinkedNoteOptions(id, showIcon, showCoverImage)
            override fun onUpdateCalloutStyle(id: String, calloutType: CalloutType, isFoldable: Boolean) =
                viewModel.updateCalloutStyle(id, calloutType, isFoldable)
            override fun onUpdateCodeBlockOptions(id: String, language: String, wrapsLines: Boolean, showsLineNumbers: Boolean) =
                viewModel.updateCodeBlockOptions(id, language, wrapsLines, showsLineNumbers)
            override fun onUpdatePropertyText(id: String, text: String) = viewModel.updatePropertyText(id, text)
            override fun onUpdatePropertyDate(id: String, range: PropertyDateRange) = viewModel.updatePropertyDate(id, range)
            override fun onUpdatePropertyTags(id: String, tags: List<String>) = viewModel.updatePropertyTags(id, tags)
            override fun onUpdatePropertyChecked(id: String, isChecked: Boolean) = viewModel.updatePropertyChecked(id, isChecked)
            override fun onUpdatePropertyPeople(id: String, personNoteIds: List<String>) = viewModel.updatePropertyPeople(id, personNoteIds)
            override val databaseBlockEditor: DatabaseBlockEditor get() = viewModel.databaseBlockEditor
            override val movieBlockEditor: MovieBlockEditor get() = viewModel.movieBlockEditor
            override val watchlistBlockEditor: WatchlistBlockEditor get() = viewModel.watchlistBlockEditor
        }
    }

    var activeListState by remember { mutableStateOf<LazyListState?>(null) }
    val topEdgeFadeAlpha by remember {
        derivedStateOf {
            val listState = activeListState
            if (listState != null && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
                1f
            } else {
                0f
            }
        }
    }

    var mobileMenuState by remember { mutableStateOf(MobileMenuState.MAIN) }
    var slashQuery by remember { mutableStateOf("") }
    var mentionQuery by remember { mutableStateOf<String?>(null) }

    val onMobileMenuStateChange: (MobileMenuState) -> Unit = { newState ->
        if (mobileMenuState == MobileMenuState.MENTION && newState != MobileMenuState.MENTION) {
            EditorEventBus.cancelMentionEvent.tryEmit(Unit)
        }
        mobileMenuState = newState
    }

    LaunchedEffect(isKeyboardOpen) {
        if (isKeyboardOpen) return@LaunchedEffect
        delay(250.milliseconds)
        if (!isKeyboardOpen && mobileMenuState != MobileMenuState.MAIN) {
            onMobileMenuStateChange(MobileMenuState.MAIN)
        }
    }

    val isToolbarShown = showToolbar || mobileMenuState != MobileMenuState.MAIN

    val dailyToolbar: @Composable BoxScope.() -> Unit = {
        AnimatedVisibility(
            visible = isToolbarShown,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(durationMillis = 250, delayMillis = 100, easing = FastOutSlowInEasing)
            ) + fadeIn(tween(durationMillis = 250, delayMillis = 100)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
            ) + fadeOut(tween(durationMillis = 200)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = 8.dp, start = 6.dp, end = 6.dp)
        ) {
            EditorToolbar(
                mobileMenuState = mobileMenuState,
                onMenuStateChange = onMobileMenuStateChange,
                query = slashQuery,
                hazeState = hazeState,
                onChangeBlockType = { sharedEditorActions.onChangeBlockType(it) },
                onToggleFormat = { sharedEditorActions.onToggleFormat(it) },
                onAdjustIndentation = { sharedEditorActions.onAdjustIndentation(it) },
                onSetAlignment = { sharedEditorActions.onSetBlockAlignment(it) },
                onInsertMediaBlock = { sharedEditorActions.onInsertMediaBlock(it) },
                allLinkableNotes = allLinkableNotes,
                mentionQuery = mentionQuery ?: "",
                onMentionNoteSelected = { noteId ->
                    val note = allLinkableNotes.find { it.noteId == noteId }
                    val safeTitle = (note?.title ?: "").replace("[", "").replace("]", "").ifEmpty { "Untitled" }
                    EditorEventBus.confirmMentionEvent.tryEmit(safeTitle to noteId)
                },
                onMentionCreateNote = { title ->
                    val safeTitle = title.replace("[", "").replace("]", "").trim().ifEmpty { "Untitled" }
                    val newNoteId = sharedEditorActions.onCreateLinkedNote(safeTitle)
                    EditorEventBus.confirmMentionEvent.tryEmit(safeTitle to newNoteId)
                },
                onMentionCreateBlank = {
                    val newNoteId = sharedEditorActions.onCreateLinkedNote("Untitled")
                    EditorEventBus.confirmMentionAndOpenEvent.tryEmit("Untitled" to newNoteId)
                },
                onNoteLinkSelected = { noteId -> sharedEditorActions.onInsertLinkedNoteBlock(noteId) },
                onNoteLinkCreateNote = { title ->
                    val newNoteId = sharedEditorActions.onCreateLinkedNote(title)
                    sharedEditorActions.onInsertLinkedNoteBlock(newNoteId)
                },
                onNoteLinkCreateBlank = {
                    val newNoteId = sharedEditorActions.onCreateLinkedNote("Untitled")
                    sharedEditorActions.onInsertLinkedNoteBlock(newNoteId)
                    sharedEditorActions.onNoteLinkClick(newNoteId)
                },
                onCanvasLinkSelected = { canvasNoteId -> sharedEditorActions.onInsertCanvasBlock(canvasNoteId) },
                loadLinkableCanvases = { sharedEditorActions.getLinkableCanvases() },
                onDatabaseLinkSelected = { databaseId -> sharedEditorActions.onInsertLinkedDatabaseBlock(databaseId) },
                loadLinkableDatabases = { sharedEditorActions.getLinkableDatabases() },
                onSelectCurrentBlock = {
                    GlobalEditorState.currentlyFocusedBlockId?.let { id ->
                        sharedEditorActions.onToggleSelection(id)
                    }
                },
                onClearSlashQuery = { sharedEditorActions.onClearSlashQuery() },
                onReplaceSlashQuery = { sharedEditorActions.onReplaceSlashQuery(it) },
                canUndo = canUndo,
                canRedo = canRedo,
                onUndo = { viewModel.undo() },
                onRedo = { viewModel.redo() },
                showHistory = true
            )
        }
    }

    val settingsManager: SettingsManager = koinInject()
    val isDailyQuoteVisible by settingsManager.dailyQuoteVisibleFlow.collectAsState(
        initial = settingsManager.isDailyQuoteVisible()
    )

    val rightPanelContent: @Composable (Dp) -> Unit = { editorTopContentPadding ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {

            Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState).background(MaterialTheme.colorScheme.background)) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize(),
                    userScrollEnabled = false,
                    beyondViewportPageCount = 1,
                    key = { page ->
                        initialDate.plus(
                            (page - initialPage).toLong(),
                            DateTimeUnit.DAY
                        ).toString()
                    }
                ) { page ->
                    val pageDate = initialDate.plus((page - initialPage).toLong(), DateTimeUnit.DAY)
                    val pageDateString = pageDate.toString()

                    LaunchedEffect(pageDateString) {
                        viewModel.prefetchDateIfNeeded(pageDateString)
                    }

                    val isCurrentActivePage =
                        pageDate == selectedDate && loadedDateString == pageDateString

                    val displayBlocks: List<NoteBlock> = if (isCurrentActivePage) {
                        blocks
                    } else {
                        previewCache[pageDateString] ?: emptyList()
                    }

                    val pageListState = remember(pageDateString) { LazyListState() }

                    LaunchedEffect(isCurrentActivePage, pageListState) {
                        if (isCurrentActivePage) activeListState = pageListState
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        EditorScreen(
                            blocks = displayBlocks,
                            columnRowsOnScreen = if (isCurrentActivePage) columnRowsOnScreen else previewColumnRows[pageDateString] ?: NoColumnRowsOnScreen,
                            allLinkableNotes = allLinkableNotes,
                            actions = sharedEditorActions,
                            focusRequest = if (isCurrentActivePage) focusRequest else null,
                            selectionRequest = if (isCurrentActivePage) selectionRequest else null,
                            topBarClearancePx = with(density) { editorTopContentPadding.toPx() },
                            listState = pageListState,
                            selectedBlockIds = selectedBlockIds,
                            onClearSelection = { viewModel.clearSelection() },
                            onDeleteSelectedBlocks = { viewModel.deleteSelectedBlocksWithHiddenChildren() },
                            onToggleFormatOfSelectedBlocks = { viewModel.toggleFormatForSelectedBlocks(it) },
                            mobileMenuState = mobileMenuState,
                            onMobileMenuStateChange = onMobileMenuStateChange,
                            slashQuery = slashQuery,
                            onSlashQueryChange = { slashQuery = it },
                            showNoteLinkMenu = showNoteLinkMenu,
                            onDismissNoteLinkMenu = { showNoteLinkMenu = false },
                            showCanvasLinkMenu = showCanvasLinkMenu,
                            onDismissCanvasLinkMenu = { showCanvasLinkMenu = false },
                            showDatabaseLinkMenu = showDatabaseLinkMenu,
                            onDismissDatabaseLinkMenu = { showDatabaseLinkMenu = false },
                            onMentionQueryChange = { newQuery ->
                                mentionQuery = newQuery
                                if (!isDesktopPlatform) {
                                    mobileMenuState = when {
                                        newQuery != null -> MobileMenuState.MENTION
                                        mobileMenuState == MobileMenuState.MENTION -> MobileMenuState.MAIN
                                        else -> mobileMenuState
                                    }
                                }
                            },
                            bottomContentPadding = bottomContentPadding +
                                if (bottomContentPadding > 0.dp) 60.dp else 0.dp,
                            isCurrentActivePage = isCurrentActivePage,
                            topContentPadding = editorTopContentPadding,
                            onUndo = { viewModel.undo() },
                            onRedo = { viewModel.redo() },
                            emptyNotePlaceholder = if (isDailyQuoteVisible) "" else stringResource(Res.string.note_empty_note_placeholder),
                            singleTapStartsTyping = true,
                            startTypingAtEndRequested = isCurrentActivePage && pageDateString == startTypingAtEndOnDate,
                            onStartedTypingAtEnd = { startTypingAtEndOnDate = null },
                            emptyContent = if (isDailyQuoteVisible) {
                                {
                                    DailyEmptyDayMessage(
                                        date = pageDate,
                                        topPadding = editorTopContentPadding,
                                        bottomPadding = bottomContentPadding +
                                                if (bottomContentPadding > 0.dp) 40.dp else 0.dp
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .imePadding()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                var selectionBarWidth by remember { mutableStateOf(Dp.Unspecified) }
                BlockStyleBar(
                    isVisible = isSelectionMode && showBlockStyleBar,
                    onChangeBlockType = { viewModel.changeBlockTypeForSelectedBlocks(it) },
                    onToggleFormat = { viewModel.toggleFormatForSelectedBlocks(it) },
                    onAdjustIndentation = { viewModel.adjustIndentationForSelectedBlocks(it) },
                    onSetAlignment = { viewModel.setSelectedBlocksAlignment(it) },
                    hazeState = hazeState,
                    width = selectionBarWidth
                )
                BlockSelectionPill(
                    onSelectionBarWidthChange = { width -> selectionBarWidth = width },
                    isVisible = isSelectionMode,
                    selectedCount = selectedBlockIds.size,
                    onClearSelection = { viewModel.clearSelection() },
                    onSelectAll = { viewModel.selectAllBlocks() },
                    onCopy = {
                        clipboardManager.copyEmberrBlocks(viewModel.selectedBlocksWithHiddenChildren(), allLinkableNotes)
                        viewModel.clearSelection()
                    },
                    onCut = {
                        clipboardManager.copyEmberrBlocks(viewModel.selectedBlocksWithHiddenChildren(), allLinkableNotes)
                        viewModel.deleteSelectedBlocksWithHiddenChildren()
                    },
                    onAddBlockAbove = { viewModel.addBlockAboveSelection() },
                    onAddBlockBelow = { viewModel.addBlockBelowSelection() },
                    onDelete = { viewModel.deleteSelectedBlocksWithHiddenChildren() },
                    onTogglePin = { sharedEditorActions.onTogglePin() },
                    isSelectionPinned = isSelectionPinned,
                    selectedBlocks = selectedBlocksList,
                    onUpdateLinkedNoteOptions = { id, showIcon, showCoverImage -> viewModel.updateLinkedNoteOptions(id, showIcon, showCoverImage) },
                    showStyleButton = true,
                    isStyleBarOpen = showBlockStyleBar,
                    onToggleStyleBar = { showBlockStyleBar = !showBlockStyleBar },
                    onSetBackgroundColor = { viewModel.setSelectedBlocksBackgroundColor(it) },
                    onSetTextColor = { viewModel.setSelectedBlocksTextColor(it) },
                    hazeState = hazeState
                )
            }

            EventEditorSheetHost(
                targetBlockId = eventOptionsTargetBlockId,
                targetOccurrenceDate = eventOptionsOccurrenceDate,
                onDismissTarget = {
                    eventOptionsTargetBlockId = null
                    eventOptionsOccurrenceDate = null
                },
                calendarViewModel = calendarViewModel
            )

            if (pendingRecurringDeletion != null) {
                RecurrenceScopeChooser(
                    onDismiss = { viewModel.dismissRecurringDeletion() },
                    onScopeSelected = { scope -> viewModel.confirmRecurringDeletion(scope) }
                )
            }
        }
    }

    NotePaperTextureBox(area = PaperTextureArea.DAILY_NOTES, modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0),
            topBar = {
                val calendarStripHeightAllowance = 44.dp
                val headerBlurHeight = DailyHeaderBaseBlurHeight + calendarStripHeightAllowance
                val headerGradientHeight = DailyHeaderBaseGradientHeight + calendarStripHeightAllowance
                var headerWithStripHeightPx by remember { mutableIntStateOf(0) }

                Column(modifier = Modifier.onSizeChanged { headerWithStripHeightPx = it.height }) {
                    EmberrTopHeaderBar(
                        modifier = Modifier.pointerInput(Unit) { detectTapGestures {} },
                        title = dailyHeaderTitle(selectedDate),
                        titlePlacement = TopHeaderTitlePlacement.Start,
                        titleStyle = MaterialTheme.typography.titleLarge,
                        titleColor = MaterialTheme.colorScheme.onBackground,
                        titlePadding = PaddingValues(top = 10.dp, bottom = 8.dp),
                        titleModifier = if (isDesktopPlatform) Modifier else Modifier.padding(start = MobileStartTitleExtraPadding),
                        onTitleClick = { showCalendarSheet = true },
                        showBackButton = false,
                        reserveBackButtonSpace = false,
                        hazeState = hazeState,
                        applyStatusBarPadding = true,
                        contentPadding = topHeaderBarPadding(top = 8.dp, bottom = 14.dp),
                        topEdgeBlurHeight = headerBlurHeight,
                        topEdgeGradientHeight = headerGradientHeight,
                        flatFadeHeight = with(density) { headerWithStripHeightPx.toDp() },
                        topEdgeFadeAlpha = topEdgeFadeAlpha,
                        actions = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TopBarIconButton(
                                    icon = painterResource(Res.drawable.history2),
                                    contentDescription = stringResource(Res.string.daily_open_timeline),
                                    bgColor = Color.Transparent,
                                    tint = MaterialTheme.colorScheme.primary,
                                    hazeState = hazeState,
                                    hazeStyle = EmberrBlur.Regular,
                                    tooltip = stringResource(Res.string.daily_timeline),
                                    onClick = {
                                        viewModel.loadTimeline()
                                        showTimelineDialog = true
                                    }
                                )

                                Box(modifier = Modifier.mobileMenuArea(userSettingsMenuAnchor).mobileMenuTrigger(userSettingsMenuAnchor)) {
                                    TopBarIconButtonGroup(
                                        bgColor = Color.Transparent,
                                        tint = MaterialTheme.colorScheme.primary,
                                        hazeState = hazeState,
                                        hazeStyle = EmberrBlur.Regular,
                                        items = listOf(
                                            TopBarIconButtonItem(
                                                icon = painterResource(Res.drawable.calendar),
                                                contentDescription = stringResource(Res.string.daily_open_calendar),
                                                onClick = onNavigateToCalendar,
                                                tooltip = stringResource(Res.string.daily_calendar)
                                            ),
                                            TopBarIconButtonItem(
                                                icon = painterResource(Res.drawable.ellipsis),
                                                contentDescription = stringResource(Res.string.daily_settings),
                                                onClick = { showSettingsMenu = true },
                                                tooltip = stringResource(Res.string.daily_more_settings),
                                                modifier = Modifier.opensMobileMenuOnHold(userSettingsMenuAnchor) { showSettingsMenu = true }
                                            )
                                        )
                                    )

                                    UserSettings(
                                        mobileMenuAnchor = userSettingsMenuAnchor,
                                        expanded = showSettingsMenu,
                                        onDismiss = { showSettingsMenu = false },
                                        onNavigateToPeople = onNavigateToPeople,
                                        onNavigateToSettings = onNavigateToSettings,
                                        onNavigateToProperties = onNavigateToProperties,
                                        onNavigateToTrash = onNavigateToTrash
                                    )
                                }
                            }
                        }
                    )

                    val fadeStyle = rememberTopBarFadeStyle()
                    CompositionLocalProvider(
                        LocalTopHeaderButtonTint provides TopHeaderButtonTint(
                            fadeProgress = if (fadeStyle != TopBarFadeStyle.NONE) topEdgeFadeAlpha else 0f,
                            fullTintAlpha = if (fadeStyle == TopBarFadeStyle.COLOR) 0.75f else 0.55f
                        )
                    ) {
                        DailyBottomWeekStrip(
                            modifier = Modifier.padding(bottom = 12.dp),
                            selectedDate = selectedDate,
                            onDateSelected = { viewModel.selectDate(it) },
                            hazeState = hazeState
                        )
                    }
                }
            }
        ) { paddingValues ->
            Box(modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        rightPanelContent(paddingValues.calculateTopPadding())
                    }
                }

                if (showTimelineDialog) {
                    DailyTimelineDialog(
                        days = timelineDays,
                        isLoading = isTimelineLoading,
                        anchorDate = selectedDate,
                        today = initialDate,
                        editorActions = sharedEditorActions,
                        onDismiss = {
                            showTimelineDialog = false
                            viewModel.clearTimeline()
                        },
                        onBlockClick = { date, blockId ->
                            showTimelineDialog = false
                            viewModel.clearTimeline()
                            viewModel.openTimelineBlock(date, blockId)
                        }
                    )
                }

                if (showCalendarSheet) {
                    DailyCalendarSheet(
                        selectedDate = selectedDate,
                        initialDate = initialDate,
                        calendarTaskMap = calendarTaskMap,
                        onDismiss = { showCalendarSheet = false },
                        onDateSelected = { viewModel.selectDate(it) },
                        onGoToToday = { viewModel.selectDate(initialDate) }
                    )
                }
            }
        }

        dailyToolbar()
    }
}

@Composable
private fun dailyHeaderTitle(selectedDate: LocalDate): String {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    if (selectedDate == today) return stringResource(Res.string.daily_today)

    return "${shortWeekdayName(selectedDate.dayOfWeek)} ${selectedDate.day}"
}

@Composable
private fun DailyCalendarSheet(
    selectedDate: LocalDate,
    initialDate: LocalDate,
    calendarTaskMap: Map<LocalDate, List<CalendarTaskEntity>>,
    onDismiss: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onGoToToday: () -> Unit
) {
    EmberrBottomSheet(
        expanded = true,
        onDismiss = onDismiss,
        title = null,
        subtitle = null
    ) { closeAnd ->
        Column(modifier = Modifier.fillMaxWidth()) {
            BottomSheetMonthCalendar(
                selectedDate = selectedDate,
                today = initialDate,
                taskMap = calendarTaskMap,
                onDateSelected = {
                    onDateSelected(it)
                    closeAnd { onDismiss() }
                },
                onGoToToday = {
                    onGoToToday()
                    closeAnd { onDismiss() }
                }
            )

            EmberrButtonPrimary(
                text = stringResource(Res.string.common_close),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
                    .padding(top = 12.dp, start = 20.dp, end = 20.dp)
            )
        }
    }
}

@Composable
fun DailyEmptyDayMessage(
    date: LocalDate,
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp
) {
    val quoteOfTheDay by produceState<DailyQuote?>(initialValue = null, key1 = date) {
        value = DailyQuoteLibrary.quoteForDate(date)
    }

    val textColor = MaterialTheme.colorScheme.onSurface
    val halfwayBetweenQuoteAndBottom = BiasAlignment(horizontalBias = 0f, verticalBias = 0.5f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topPadding, bottom = bottomPadding)
    ) {
        AnimatedVisibility(
            visible = quoteOfTheDay != null,
            enter = fadeIn(tween(durationMillis = 350)),
            exit = fadeOut(tween(durationMillis = 150)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            quoteOfTheDay?.let { quote ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isDesktopPlatform) 72.dp else 44.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = quote.text,
                        style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                        color = textColor.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center
                    )
                    if (quote.author.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = quote.author,
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.35f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        Text(
            text = if (isDesktopPlatform) stringResource(Res.string.daily_click_to_write_your_thoughts) else stringResource(Res.string.daily_tap_to_write_your_thoughts),
            style = MaterialTheme.typography.labelSmall,
            color = textColor.copy(alpha = 0.3f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(halfwayBetweenQuoteAndBottom)
                .padding(horizontal = 24.dp)
        )
    }
}
