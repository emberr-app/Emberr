// The daily page's block editor with its selection menu and selection pill.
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.emberr.domain.people.hasPersonNote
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
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.util.export.MarkdownExport
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.home.note.LocalNoteTabOpener
import com.emberr.presentation.shared.editor.markdown.copyEmberrBlocks
import com.emberr.presentation.shared.editor.selection.BlockSelectionMenuContent
import com.emberr.presentation.shared.editor.selection.BlockSelectionPill
import com.emberr.presentation.shared.editor.ViewModelEditorActions
import com.emberr.presentation.shared.editor.move.DesktopDragHandleGutter
import com.emberr.presentation.shared.editor.EditorScreen
import com.emberr.presentation.shared.editor.toolbar.EditorToolbar
import com.emberr.presentation.shared.editor.GlobalEditorState
import com.emberr.presentation.shared.editor.toolbar.MobileMenuState
import com.emberr.presentation.shared.editor.EditorEventBus
import com.emberr.presentation.people.PersonView
import com.emberr.presentation.calendar.RecurrenceScopeChooser
import com.emberr.presentation.calendar.itemeditor.ItemEditorSheetHost
import com.emberr.presentation.shared.SubNoteOpenMode
import com.emberr.presentation.shared.editor.selection.BlockStyleBar
import com.emberr.ui.theme.NotePaperTextureBox
import com.emberr.ui.theme.PaperTextureArea
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val DesktopEditorTopPadding = 24.dp

/** Leaves room for the date and the day strip above the day on phones. */
private val MobileEditorTopPadding = 150.dp

/** Shows the day picked in the view model as one editable page, with its menus, linked note panel and task options. */
@Composable
fun DailyEditorPane(
    modifier: Modifier = Modifier,
    viewModel: DailyEditorViewModel,
    hazeState: HazeState,
    bottomContentPadding: Dp = 0.dp,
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
    val notesInEverySpace by viewModel.notesInEverySpace.collectAsState()
    val clipboardManager = LocalClipboardManager.current

    val loadedBlocks by viewModel.visibleBlocks.collectAsState()
    val noteColumnLayout by viewModel.noteColumnLayout.collectAsState()
    val subtaskProgressById by viewModel.subtaskProgressById.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val loadedDateString by viewModel.loadedDateString.collectAsState()
    val dayPreviews by viewModel.dayPreviews.collectAsState()

    val selectedDateString = selectedDate.toString()
    val isSelectedDayLive = loadedDateString == selectedDateString
    val shownDay = dayPreviews.shownDayFor(
        dateString = selectedDateString,
        isLive = isSelectedDayLive,
        liveDay = DayPreview(loadedBlocks, noteColumnLayout)
    )
    val blocks = shownDay.blocks
    val selectedBlockIds by viewModel.selectedBlockIds.collectAsState()
    val highlightedBlockIds by viewModel.selectedBlockIdsWithEverythingInside.collectAsState()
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

    var subNotePanelId by rememberSaveable { mutableStateOf<String?>(null) }
    var linkedPersonNoteId by remember { mutableStateOf<String?>(null) }

    var taskOptionsTargetBlockId by remember { mutableStateOf<String?>(null) }
    var taskOptionsOccurrenceDate by remember { mutableStateOf<String?>(null) }

    val settingsManager: SettingsManager = koinInject()
    val subNoteOpenModeName by settingsManager.subNoteOpenModeFlow.collectAsState(
        initial = SyncConstants.DEFAULT_SUBNOTE_OPEN_MODE
    )
    val subNoteOpenMode = runCatching { SubNoteOpenMode.valueOf(subNoteOpenModeName) }
        .getOrDefault(SubNoteOpenMode.SIDE_PANEL)
    val isDailyQuoteVisible by settingsManager.dailyQuoteVisibleFlow.collectAsState(
        initial = settingsManager.isDailyQuoteVisible()
    )

    val openNoteInTab = LocalNoteTabOpener.current
    val actions = remember(viewModel, onOpenFile, openNoteInTab) {
        object : ViewModelEditorActions(viewModel, onPickImage, onTakePhoto, onPickDocument, onOpenFile) {
            override fun onOpenTaskOptions(blockId: String, occurrenceDate: String?) {
                taskOptionsTargetBlockId = blockId
                taskOptionsOccurrenceDate = occurrenceDate
            }
            override fun onInsertMediaBlock(type: String) {
                when (type) {
                    "linked_note" -> showNoteLinkMenu = true
                    "linked_canvas" -> showCanvasLinkMenu = true
                    "linked_database" -> showDatabaseLinkMenu = true
                    else -> viewModel.insertNewMediaBlock(type)
                }
            }
            override fun onNoteLinkClick(noteId: String) {
                if (isDesktopPlatform) {
                    if (allLinkableNotes.hasPersonNote(noteId)) linkedPersonNoteId = noteId else subNotePanelId = noteId
                } else {
                    onNavigateToEditor(noteId)
                }
            }

            override fun onOpenLinkedNoteInNewTab(noteId: String) {
                if (openNoteInTab == null || allLinkableNotes.hasPersonNote(noteId)) onNoteLinkClick(noteId) else openNoteInTab(noteId)
            }
        }
    }

    NotePaperTextureBox(
        area = PaperTextureArea.DAILY_NOTES,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val editorTopPadding = if (isDesktopPlatform) {
            DesktopEditorTopPadding
        } else {
            rememberStableStatusBarsPadding().calculateTopPadding() + MobileEditorTopPadding
        }

        EditorScreen(
            blocks = blocks,
            noteColumnLayout = shownDay.columnLayout,
            subtaskProgressById = if (isSelectedDayLive) subtaskProgressById else emptyMap(),
            allLinkableNotes = allLinkableNotes,
            notesInEverySpace = notesInEverySpace,
            actions = actions,
            focusRequest = if (isSelectedDayLive) focusRequest else null,
            selectionRequest = if (isSelectedDayLive) selectionRequest else null,
            selectedBlockIds = selectedBlockIds,
            highlightedBlockIds = highlightedBlockIds,
            onClearSelection = { viewModel.clearSelection() },
            onDeleteSelectedBlocks = { viewModel.deleteSelectedBlocksWithEverythingInside() },
            onToggleFormatOfSelectedBlocks = { viewModel.toggleFormatForSelectedBlocks(it) },
            onSelectBlocks = { viewModel.selectBlocks(it) },
            selectionMenuContent = { closeMenu ->
                BlockSelectionMenuContent(
                    selectedCount = selectedBlockIds.size,
                    onCloseMenu = closeMenu,
                    onCopy = {
                        clipboardManager.copyEmberrBlocks(viewModel.selectedBlocksToCopy(), allLinkableNotes)
                        viewModel.clearSelection()
                    },
                    onCut = {
                        clipboardManager.copyEmberrBlocks(viewModel.selectedBlocksToCopy(), allLinkableNotes)
                        viewModel.deleteSelectedBlocksWithEverythingInside()
                    },
                    onDelete = { viewModel.deleteSelectedBlocksWithEverythingInside() },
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
                    },
                    onSetCalloutBoxIcon = { boxId, icon -> viewModel.setCalloutBoxIcon(boxId, icon) }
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
            extraBlockSidePadding = DesktopDragHandleGutter,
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
                    clipboardManager.copyEmberrBlocks(viewModel.selectedBlocksToCopy(), allLinkableNotes)
                    viewModel.clearSelection()
                },
                onCut = {
                    clipboardManager.copyEmberrBlocks(viewModel.selectedBlocksToCopy(), allLinkableNotes)
                    viewModel.deleteSelectedBlocksWithEverythingInside()
                },
                onAddBlockAbove = { viewModel.addBlockAboveSelection() },
                onAddBlockBelow = { viewModel.addBlockBelowSelection() },
                onDelete = { viewModel.deleteSelectedBlocksWithEverythingInside() },
                onTogglePin = { actions.onTogglePin() },
                isSelectionPinned = isSelectionPinned,
                selectedBlocks = selectedBlocksList,
                onUpdateLinkedNoteOptions = { id, showIcon, showCoverImage -> viewModel.updateLinkedNoteOptions(id, showIcon, showCoverImage) },
                showStyleButton = true,
                isStyleBarOpen = showBlockStyleBar,
                onToggleStyleBar = { showBlockStyleBar = !showBlockStyleBar },
                onSetBackgroundColor = { viewModel.setSelectedBlocksBackgroundColor(it) },
                onSetTextColor = { viewModel.setSelectedBlocksTextColor(it) },
                onSetCalloutBoxIcon = { boxId, icon -> viewModel.setCalloutBoxIcon(boxId, icon) },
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

        ItemEditorSheetHost(
            targetItemId = taskOptionsTargetBlockId,
            targetOccurrenceDate = taskOptionsOccurrenceDate,
            onDismissTarget = {
                taskOptionsTargetBlockId = null
                taskOptionsOccurrenceDate = null
            }
        )

        if (pendingRecurringDeletion != null) {
            RecurrenceScopeChooser(
                isTask = true,
                onDismiss = { viewModel.dismissRecurringDeletion() },
                onScopeSelected = { scope -> viewModel.confirmRecurringDeletion(scope) }
            )
        }
    }
}