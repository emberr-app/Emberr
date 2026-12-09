package com.emberr.presentation.daily

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.domain.model.CredentialsEdit
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.note_empty_note_placeholder
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.prefs.SyncConstants
import com.emberr.presentation.shared.rememberStableStatusBarsPadding
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.util.export.MarkdownExport
import com.emberr.domain.model.PropertyDateRange
import com.emberr.domain.model.TableCellStyle
import com.emberr.domain.model.TextAlignment
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.markdown.copyEmberrBlocks
import com.emberr.presentation.shared.editor.selection.BlockSelectionMenuContent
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
import com.emberr.presentation.shared.editor.toolbar.EditorToolbar
import com.emberr.presentation.shared.editor.GlobalEditorState
import com.emberr.presentation.shared.editor.toolbar.MobileMenuState
import com.emberr.presentation.shared.editor.EditorEventBus
import com.emberr.presentation.calendar.EventEditorSheetHost
import com.emberr.presentation.people.PersonView
import com.emberr.presentation.calendar.RecurrenceScopeChooser
import com.emberr.presentation.shared.SubNoteOpenMode
import com.emberr.presentation.shared.editor.selection.BlockStyleBar
import com.emberr.presentation.shared.editor.columns.NoColumnRowsOnScreen
import com.emberr.ui.theme.NotePaperTextureBox
import com.emberr.ui.theme.PaperTextureArea
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val DesktopDailySidePadding = 44.dp

/**
 * Single-day daily editor pane. The caller selects the day via viewModel.selectDate(date);
 * this renders viewModel.visibleBlocks for whatever day is currently loaded. No pager.
 *
 * Used by the desktop merged screen (right panel). Owns its own editor menu/keyboard state,
 * its sub-note panel, and - like DailyScreen - the event editor sheet + recurrence scope
 * chooser, since both are driven by state that lives in this composable's EditorActions.
 */
@Composable
fun DailyEditorPane(
    modifier: Modifier = Modifier,
    viewModel: DailyEditorViewModel,
    hazeState: HazeState,
    bottomContentPadding: Dp = 0.dp,
    isSidebarVisible: Boolean = true,
    onPickImage: (onPathSelected: (String) -> Unit) -> Unit = {},
    onTakePhoto: (onPathSelected: (String) -> Unit) -> Unit = {},
    onPickDocument: (onPathSelected: (String) -> Unit) -> Unit = {},
    onOpenFile: (filePath: String, mimeType: String) -> Unit = { _, _ -> },
    onNavigateToEditor: (String) -> Unit = {},
    onExportMarkdown: (MarkdownExport) -> Unit = {},
    onExportPdf: (fileName: String, title: String, blocks: List<NoteBlock>) -> Unit = { _, _, _ -> },
    onSelectionModeChange: (Boolean) -> Unit = {}
) {
    val allLinkableNotes by viewModel.allLinkableNotes.collectAsState()
    val clipboardManager = LocalClipboardManager.current

    val loadedBlocks by viewModel.visibleBlocks.collectAsState()
    val columnRowsOnScreen by viewModel.columnRowsOnScreen.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val loadedDateString by viewModel.loadedDateString.collectAsState()
    val previewCache by viewModel.previewCache.collectAsState()
    val previewColumnRows by viewModel.previewColumnRows.collectAsState()

    val selectedDateString = selectedDate.toString()
    val isSelectedDayLive = loadedDateString == selectedDateString
    val blocks = if (isSelectedDayLive) loadedBlocks else previewCache[selectedDateString] ?: emptyList()
    val selectedBlockIds by viewModel.selectedBlockIds.collectAsState()
    val focusRequest by viewModel.focusRequest.collectAsState()
    val selectionRequest by viewModel.selectionRequest.collectAsState()
    val canUndo by viewModel.canUndo.collectAsState()
    val canRedo by viewModel.canRedo.collectAsState()
    val pendingRecurringDeletion by viewModel.pendingRecurringDeletion.collectAsState()
    var showNoteLinkMenu by remember { mutableStateOf(false) }
    var showCanvasLinkMenu by remember { mutableStateOf(false) }
    var showDatabaseLinkMenu by remember { mutableStateOf(false) }

    val isSelectionMode = selectedBlockIds.isNotEmpty()
    val selectedBlocksList = blocks.filter { it.id in selectedBlockIds }
    val isSelectionPinned = selectedBlocksList.isNotEmpty() && selectedBlocksList.all { it.isPinned }

    var showBlockStyleBar by remember { mutableStateOf(false) }
    LaunchedEffect(isSelectionMode) {
        onSelectionModeChange(isSelectionMode)
        if (!isSelectionMode) showBlockStyleBar = false
    }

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

    val showToolbar = !isSelectionMode && GlobalEditorState.focusedFieldsHidingToolbar == 0 &&
        (isKeyboardOpen || isDesktopPlatform || mobileMenuState != MobileMenuState.MAIN)

    var subNotePanelId by remember { mutableStateOf<String?>(null) }
    var linkedPersonNoteId by remember { mutableStateOf<String?>(null) }

    // Mirrors DailyScreen: the checkbox row's three-dot menu routes through
    // EditorActions.onOpenEventOptions, which just parks the target blockId here for
    // EventEditorSheetHost (below) to resolve into a CalendarEvent and open the sheet.
    var eventOptionsTargetBlockId by remember { mutableStateOf<String?>(null) }
    var eventOptionsOccurrenceDate by remember { mutableStateOf<String?>(null) }

    val settingsManager: SettingsManager = koinInject()
    val subNoteOpenModeName by settingsManager.subNoteOpenModeFlow.collectAsState(
        initial = SyncConstants.DEFAULT_SUBNOTE_OPEN_MODE
    )
    val subNoteOpenMode = runCatching { SubNoteOpenMode.valueOf(subNoteOpenModeName) }
        .getOrDefault(SubNoteOpenMode.SIDE_PANEL)
    val isDailyQuoteVisible by settingsManager.dailyQuoteVisibleFlow.collectAsState(
        initial = settingsManager.isDailyQuoteVisible()
    )

    val actions = remember(viewModel, onOpenFile) {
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
            override fun onNoteLinkClick(noteId: String) {
                if (isDesktopPlatform) {
                    val isPersonNote = allLinkableNotes.any { note -> note.noteId == noteId && note.kind == NoteKind.PERSON }
                    if (isPersonNote) linkedPersonNoteId = noteId else subNotePanelId = noteId
                } else {
                    onNavigateToEditor(noteId)
                }
            }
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

    NotePaperTextureBox(
        area = PaperTextureArea.DAILY_NOTES,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val editorTopPadding = if (isDesktopPlatform) {
            if (!isSidebarVisible) 72.dp else 24.dp
        } else {
            rememberStableStatusBarsPadding().calculateTopPadding() + 150.dp
        }

        EditorScreen(
            blocks = blocks,
            columnRowsOnScreen = if (isSelectedDayLive) columnRowsOnScreen else previewColumnRows[selectedDateString] ?: NoColumnRowsOnScreen,
            allLinkableNotes = allLinkableNotes,
            actions = actions,
            focusRequest = if (isSelectedDayLive) focusRequest else null,
            selectionRequest = if (isSelectedDayLive) selectionRequest else null,
            selectedBlockIds = selectedBlockIds,
            onClearSelection = { viewModel.clearSelection() },
            onDeleteSelectedBlocks = { viewModel.deleteSelectedBlocksWithHiddenChildren() },
            onToggleFormatOfSelectedBlocks = { viewModel.toggleFormatForSelectedBlocks(it) },
            onSelectBlocks = { viewModel.selectBlocks(it) },
            selectionMenuContent = { closeMenu ->
                BlockSelectionMenuContent(
                    selectedCount = selectedBlockIds.size,
                    onCloseMenu = closeMenu,
                    onCopy = {
                        clipboardManager.copyEmberrBlocks(viewModel.selectedBlocksWithHiddenChildren(), allLinkableNotes)
                        viewModel.clearSelection()
                    },
                    onCut = {
                        clipboardManager.copyEmberrBlocks(viewModel.selectedBlocksWithHiddenChildren(), allLinkableNotes)
                        viewModel.deleteSelectedBlocksWithHiddenChildren()
                    },
                    onDelete = { viewModel.deleteSelectedBlocksWithHiddenChildren() },
                    onSelectAll = { viewModel.selectAllBlocks() },
                    onClearSelection = { viewModel.clearSelection() },
                    selectedBlocks = selectedBlocksList,
                    isSelectionPinned = isSelectionPinned,
                    onTogglePin = { actions.onTogglePin() },
                    onAddBlockAbove = { viewModel.addBlockAboveSelection() },
                    onAddBlockBelow = { viewModel.addBlockBelowSelection() },
                    onChangeBlockType = { viewModel.changeBlockTypeForSelectedBlocks(it) },
                    onToggleFormat = { viewModel.toggleFormatForSelectedBlocks(it) },
                    onSetAlignment = { viewModel.setSelectedBlocksAlignment(it) },
                    onAdjustIndentation = { viewModel.adjustIndentationForSelectedBlocks(it) },
                    onSetBackgroundColor = { viewModel.setSelectedBlocksBackgroundColor(it) },
                    onSetTextColor = { viewModel.setSelectedBlocksTextColor(it) },
                    onUpdateLinkedNoteOptions = { id, showIcon, showCoverImage ->
                        viewModel.updateLinkedNoteOptions(id, showIcon, showCoverImage)
                    }
                )
            },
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
            bottomContentPadding = bottomContentPadding,
            topContentPadding = editorTopPadding,
            extraBlockSidePadding = if (isDesktopPlatform) DesktopDailySidePadding else 0.dp,
            modifier = Modifier.fillMaxSize().hazeSource(state = hazeState),
            onUndo = { viewModel.undo() },
            onRedo = { viewModel.redo() },
            emptyNotePlaceholder = if (isDailyQuoteVisible) "" else stringResource(Res.string.note_empty_note_placeholder),
            singleTapStartsTyping = true,
            emptyContent = if (isDailyQuoteVisible) {
                {
                    DailyEmptyDayMessage(
                        date = selectedDate,
                        topPadding = editorTopPadding,
                        bottomPadding = bottomContentPadding
                    )
                }
            } else {
                null
            }
        )

        AnimatedVisibility(
            visible = showToolbar,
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
                .then(if (isDesktopPlatform) Modifier else Modifier.navigationBarsPadding())
                .padding(bottom = 8.dp, start = if (isDesktopPlatform) 16.dp else 6.dp, end = if (isDesktopPlatform) 16.dp else 6.dp)
        ) {
            EditorToolbar(
                mobileMenuState = mobileMenuState,
                onMenuStateChange = onMobileMenuStateChange,
                query = slashQuery,
                hazeState = hazeState,
                onChangeBlockType = { actions.onChangeBlockType(it) },
                onToggleFormat = { actions.onToggleFormat(it) },
                onAdjustIndentation = { actions.onAdjustIndentation(it) },
                onSetAlignment = { actions.onSetBlockAlignment(it) },
                onInsertMediaBlock = { actions.onInsertMediaBlock(it) },
                allLinkableNotes = allLinkableNotes,
                mentionQuery = mentionQuery ?: "",
                onMentionNoteSelected = { noteId ->
                    val note = allLinkableNotes.find { it.noteId == noteId }
                    val safeTitle = (note?.title ?: "").replace("[", "").replace("]", "").ifEmpty { "Untitled" }
                    EditorEventBus.confirmMentionEvent.tryEmit(safeTitle to noteId)
                },
                onMentionCreateNote = { title ->
                    val safeTitle = title.replace("[", "").replace("]", "").trim().ifEmpty { "Untitled" }
                    val newNoteId = actions.onCreateLinkedNote(safeTitle)
                    EditorEventBus.confirmMentionEvent.tryEmit(safeTitle to newNoteId)
                },
                onMentionCreateBlank = {
                    val newNoteId = actions.onCreateLinkedNote("Untitled")
                    EditorEventBus.confirmMentionAndOpenEvent.tryEmit("Untitled" to newNoteId)
                },
                onNoteLinkSelected = { noteId -> actions.onInsertLinkedNoteBlock(noteId) },
                onNoteLinkCreateNote = { title ->
                    val newNoteId = actions.onCreateLinkedNote(title)
                    actions.onInsertLinkedNoteBlock(newNoteId)
                },
                onNoteLinkCreateBlank = {
                    val newNoteId = actions.onCreateLinkedNote("Untitled")
                    actions.onInsertLinkedNoteBlock(newNoteId)
                    actions.onNoteLinkClick(newNoteId)
                },
                onCanvasLinkSelected = { canvasNoteId -> actions.onInsertCanvasBlock(canvasNoteId) },
                loadLinkableCanvases = { actions.getLinkableCanvases() },
                onDatabaseLinkSelected = { databaseId -> actions.onInsertLinkedDatabaseBlock(databaseId) },
                loadLinkableDatabases = { actions.getLinkableDatabases() },
                onSelectCurrentBlock = {
                    GlobalEditorState.currentlyFocusedBlockId?.let { id ->
                        actions.onToggleSelection(id)
                    }
                },
                canUndo = canUndo,
                canRedo = canRedo,
                onUndo = { viewModel.undo() },
                onRedo = { viewModel.redo() },
                showHistory = true
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .then(if (isDesktopPlatform) Modifier.padding(bottom = 16.dp) else Modifier.navigationBarsPadding()),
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
                isVisible = isSelectionMode && !isDesktopPlatform,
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
                onTogglePin = { actions.onTogglePin() },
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

        if (subNotePanelId != null) {
            com.emberr.presentation.home.note.SubNotePanel(
                noteId = subNotePanelId!!,
                onClose = { subNotePanelId = null },
                onExpand = { noteId ->
                    subNotePanelId = null
                    onNavigateToEditor(noteId)
                },
                onPickImage = onPickImage,
                onPickDocument = onPickDocument,
                onOpenFile = onOpenFile,
                onExportMarkdown = onExportMarkdown,
                onExportPdf = onExportPdf,
                openMode = subNoteOpenMode
            )
        }

        linkedPersonNoteId?.let { personNoteId ->
            PersonView(personNoteId = personNoteId, onDismiss = { linkedPersonNoteId = null })
        }

        EventEditorSheetHost(
            targetBlockId = eventOptionsTargetBlockId,
            targetOccurrenceDate = eventOptionsOccurrenceDate,
            onDismissTarget = {
                eventOptionsTargetBlockId = null
                eventOptionsOccurrenceDate = null
            }
        )

        if (pendingRecurringDeletion != null) {
            RecurrenceScopeChooser(
                onDismiss = { viewModel.dismissRecurringDeletion() },
                onScopeSelected = { scope -> viewModel.confirmRecurringDeletion(scope) }
            )
        }
    }
}