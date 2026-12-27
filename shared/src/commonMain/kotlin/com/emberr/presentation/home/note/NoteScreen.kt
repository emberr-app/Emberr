// Note editor screen with its top bar, menus, sheets and linked-note panel.
package com.emberr.presentation.home.note

import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.buttons.NotificationPin
import com.emberr.presentation.shared.components.buttons.NotificationPinMenuOption
import com.emberr.presentation.shared.components.buttons.notificationPinFor
import com.emberr.presentation.shared.components.menus.EmberrMobileSubmenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.emberr.domain.people.hasPersonNote
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.editor.centeredWithMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.presentation.shared.components.visuals.emberrBorder
import emberr.shared.generated.resources.star
import emberr.shared.generated.resources.star_outline
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import com.emberr.presentation.shared.stableStatusBarsPadding
import com.emberr.presentation.shared.editor.markdown.copyEmberrBlocks
import com.emberr.presentation.shared.editor.selection.BlockSelectionMenuContent
import com.emberr.presentation.shared.editor.selection.LocalCrossBlockSelection
import com.emberr.presentation.shared.editor.selection.BlockSelectionPill
import com.emberr.presentation.shared.editor.EditorScreen
import com.emberr.presentation.shared.editor.ImageLinkFetch
import com.emberr.presentation.shared.editor.ViewModelEditorActions
import com.emberr.presentation.shared.editor.move.DesktopDragHandleGutter
import com.emberr.presentation.shared.editor.selection.SelectionModeObserver
import com.emberr.presentation.calendar.ItemEditorSheetHost
import com.emberr.presentation.people.PersonView
import com.emberr.presentation.calendar.RecurrenceScopeChooser
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.notewidth.NoteWidthSaver
import com.emberr.domain.plugins.Plugin
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetAction
import com.emberr.presentation.shared.icons.NoteIconView
import com.emberr.presentation.shared.icons.DesktopIconMenuWidth
import com.emberr.presentation.shared.icons.DesktopIconOptionsContent
import com.emberr.presentation.shared.icons.PhoneIconOptionsSheet
import com.emberr.presentation.shared.components.menus.DesktopSubmenuItem
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.SquareFrameMenuIconSize
import com.emberr.presentation.shared.editor.toolbar.EditorToolbar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.editor.GlobalEditorState
import com.emberr.presentation.shared.editor.toolbar.MobileMenuState
import com.emberr.presentation.shared.editor.EditorEventBus
import com.emberr.presentation.shared.editor.NOTE_TITLE_FIELD_ID
import com.emberr.presentation.shared.editor.text.LocalIsEditingTemplate
import com.emberr.presentation.shared.editor.text.withTextInsertedAtCursor
import com.emberr.presentation.shared.editor.slash.SlashMenuList
import com.emberr.presentation.shared.editor.slash.dateAndTimeSlashMenuSection
import com.emberr.presentation.shared.editor.slash.rememberSlashMenuLabels
import com.emberr.presentation.shared.editor.slash.matchesSlashQuery
import com.emberr.ui.theme.LocalEnabledPlugins
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.platform.LocalDensity
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.util.export.MarkdownExport
import com.emberr.domain.model.TextAlignment
import com.emberr.domain.util.system.showFeedback
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.TopHeaderBarTopPadding
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.presentation.shared.components.layout.titleUnlessShownInTab
import com.emberr.presentation.shared.StickyNoteWindowBus
import com.emberr.presentation.shared.SubNoteOpenMode
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.prefs.SyncConstants
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.painter.Painter
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.controls.EmberrSlider
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.editor.selection.BlockStyleBar
import com.emberr.presentation.shared.move.CopyToOtherSpaceDialog
import com.emberr.presentation.shared.move.NoteMoveDesktopSubmenu
import com.emberr.presentation.shared.move.NoteMoveMobileMenuOption
import com.emberr.presentation.shared.move.NoteMoveOptions
import com.emberr.presentation.shared.move.NoteMovePicker
import com.emberr.ui.theme.NotePaperTextureBox
import com.emberr.ui.theme.PaperTextureArea
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.code
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.file_pdf
import emberr.shared.generated.resources.file_code_corner
import emberr.shared.generated.resources.image
import emberr.shared.generated.resources.share
import emberr.shared.generated.resources.ghost_smile
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.square_arrow_out_up_right
import emberr.shared.generated.resources.textalign_center2
import emberr.shared.generated.resources.textalign_justifycenter2
import emberr.shared.generated.resources.textalign_left2
import emberr.shared.generated.resources.textalign_right2
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.time.Duration.Companion.milliseconds
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.common_untitled
import emberr.shared.generated.resources.note_align_center
import emberr.shared.generated.resources.note_align_justify
import emberr.shared.generated.resources.note_align_left
import emberr.shared.generated.resources.note_align_right
import emberr.shared.generated.resources.note_alignment
import emberr.shared.generated.resources.note_choose_icon
import emberr.shared.generated.resources.note_copied_as_markdown
import emberr.shared.generated.resources.note_copied_to_clipboard
import emberr.shared.generated.resources.note_copy_as_markdown
import emberr.shared.generated.resources.note_copy_text
import emberr.shared.generated.resources.note_cover_options
import emberr.shared.generated.resources.note_could_not_duplicate
import emberr.shared.generated.resources.note_download_markdown
import emberr.shared.generated.resources.note_download_pdf
import emberr.shared.generated.resources.note_duplicate
import emberr.shared.generated.resources.note_duplicated
import emberr.shared.generated.resources.editor_template_placeholder_hint
import emberr.shared.generated.resources.note_editing_template
import emberr.shared.generated.resources.note_empty_note_placeholder
import emberr.shared.generated.resources.note_export_note
import emberr.shared.generated.resources.note_favorite
import emberr.shared.generated.resources.note_hide_word_count
import emberr.shared.generated.resources.note_more_options
import emberr.shared.generated.resources.note_move_to_trash
import emberr.shared.generated.resources.note_note_width
import emberr.shared.generated.resources.note_open_as_sticky_note
import emberr.shared.generated.resources.note_options
import emberr.shared.generated.resources.note_remove_cover
import emberr.shared.generated.resources.note_show_word_count
import emberr.shared.generated.resources.note_unfavorite
import emberr.shared.generated.resources.note_upload_cover
import emberr.shared.generated.resources.note_width_full
import emberr.shared.generated.resources.note_width_narrow
import emberr.shared.generated.resources.note_word_count
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val WordCountPillShape = RoundedCornerShape(20.dp)
private val NoteOptionsMenuWidth = 240.dp

private object NoRippleIndicationNodeFactory : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node() {}
    override fun equals(other: Any?) = other === this
    override fun hashCode(): Int = -1
}

/** Shows one note to read and edit, with its top bar, menus and the linked note opened over it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteScreen(
    noteId: String,
    onNavigateBack: () -> Unit,
    onSelectionModeChange: (Boolean) -> Unit = {},
    onPickImage: (onPathSelected: (String) -> Unit) -> Unit = {},
    onTakePhoto: (onPathSelected: (String) -> Unit) -> Unit = {},
    onPickDocument: (onPathSelected: (String) -> Unit) -> Unit = {},
    onOpenFile: (filePath: String, mimeType: String) -> Unit = { _, _ -> },
    onNavigateToEditor: (String) -> Unit = {},
    showBackButton: Boolean = true,
    backIcon: Painter? = null,
    backLabel: String? = null,
    isStickyNote: Boolean = false,
    onExportMarkdown: (MarkdownExport) -> Unit = {},
    onExportPdf: (fileName: String, title: String, blocks: List<NoteBlock>) -> Unit = { _, _, _ -> },
    externalHazeState: HazeState? = null,
    topBarContentColor: Color? = null,
    topBarButtonHazeStyle: HazeStyle? = null,
    headerTopPadding: Dp = TopHeaderBarTopPadding,
    isSearchActive: Boolean = false,
    hideWordCount: Boolean = false,
    customHeader: (@Composable LazyItemScope.() -> Unit)? = null,
    emptyNotePlaceholder: String = stringResource(Res.string.note_empty_note_placeholder),
    extraBlockSidePadding: Dp = 0.dp,
    preloadedNote: PreloadedNote? = null,
    onToolbarVisibleChange: (Boolean) -> Unit = {},
    editorListState: LazyListState = rememberLazyListState(),
    viewModel: NoteEditorViewModel = koinViewModel(key = noteId) { parametersOf(preloadedNote) }
) {

    val hazeState = externalHazeState ?: remember { HazeState() }
    val clipboardManager = LocalClipboardManager.current
    val blocks by viewModel.visibleBlocks.collectAsState()
    val noteColumnLayout by viewModel.noteColumnLayout.collectAsState()
    val subtaskProgressById by viewModel.subtaskProgressById.collectAsState()
    val noteTitle by viewModel.noteTitle.collectAsState()
    val selectedBlockIds by viewModel.selectedBlockIds.collectAsState()
    val highlightedBlockIds by viewModel.selectedBlockIdsWithEverythingInside.collectAsState()
    val focusRequest by viewModel.focusRequest.collectAsState()
    val selectionRequest by viewModel.selectionRequest.collectAsState()
    val noteIcon by viewModel.noteIcon.collectAsState()
    val isFavorite by viewModel.isFavorite.collectAsState()
    val canBeFavorited by viewModel.canBeFavorited.collectAsState()
    val canBeDuplicated by viewModel.canBeDuplicated.collectAsState()
    val canBeMoved by viewModel.canBeMoved.collectAsState()
    val destinationChoices by viewModel.destinationChoices.collectAsState()
    val coverImagePath by viewModel.coverImagePath.collectAsState()
    val coverLinkFetch by viewModel.coverLinkFetch.collectAsState()
    val isEditingTemplate by viewModel.isTemplate.collectAsState()

    // Word Count States
    val showWordCount by viewModel.showWordCount.collectAsState()
    val wordCount by viewModel.wordCount.collectAsState()

    val blockAlignment by viewModel.blockAlignment.collectAsState()

    val canUndo by viewModel.canUndo.collectAsState()
    val canRedo by viewModel.canRedo.collectAsState()
    val pendingRecurringDeletion by viewModel.pendingRecurringDeletion.collectAsState()

    var mobileMenuState by remember { mutableStateOf(MobileMenuState.MAIN) }
    var slashQuery by remember { mutableStateOf("") }
    var mentionQuery by remember { mutableStateOf<String?>(null) }

    val onMobileMenuStateChange: (MobileMenuState) -> Unit = { newState ->
        if (mobileMenuState == MobileMenuState.MENTION && newState != MobileMenuState.MENTION) {
            EditorEventBus.cancelMentionEvent.tryEmit(Unit)
        }
        mobileMenuState = newState
    }

    val allLinkableNotes by viewModel.allLinkableNotes.collectAsState()
    val notesInEverySpace by viewModel.notesInEverySpace.collectAsState()

    // Loads the note
    LaunchedEffect(noteId) { viewModel.loadNote(noteId) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    // Loads the note again when the app returns to the screen
    DisposableEffect(lifecycleOwner, noteId) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.loadNote(noteId)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showIconOptions by remember { mutableStateOf(false) }

    val isSelectionMode = selectedBlockIds.isNotEmpty()
    val selectedBlocksList = blocks.filter { it.id in selectedBlockIds }
    val isSelectionPinned = selectedBlocksList.isNotEmpty() && selectedBlocksList.all { it.isPinned }

    var showBlockStyleBar by remember { mutableStateOf(false) }
    // Closes the block style bar when the selection ends
    LaunchedEffect(isSelectionMode) {
        if (!isSelectionMode) showBlockStyleBar = false
    }

    var showOptionsMenu by remember { mutableStateOf(false) }
    var showsMovePicker by remember { mutableStateOf(false) }
    var placeToCopyTo by remember { mutableStateOf<NoteDestination?>(null) }
    val optionsMenuAnchor = rememberMobileMenuAnchor()
    var subNotePanelId by rememberSaveable { mutableStateOf<String?>(null) }
    var linkedPersonNoteId by remember { mutableStateOf<String?>(null) }
    val settingsManager: SettingsManager = org.koin.compose.koinInject()
    val subNoteOpenModeName by settingsManager.subNoteOpenModeFlow.collectAsState(
        initial = SyncConstants.DEFAULT_SUBNOTE_OPEN_MODE
    )
    val subNoteOpenMode = runCatching { SubNoteOpenMode.valueOf(subNoteOpenModeName) }
        .getOrDefault(SubNoteOpenMode.SIDE_PANEL)
    val desktopNoteWidth by settingsManager.desktopNoteWidthFlow.collectAsState(
        initial = settingsManager.getDesktopNoteWidth()
    )
    val ownNoteWidths by settingsManager.ownNoteWidthsFlow.collectAsState(
        initial = settingsManager.getOwnNoteWidths()
    )
    val noteWidthSaver: NoteWidthSaver = org.koin.compose.koinInject()
    val eachNoteHasOwnWidth = Plugin.WIDTH_PER_NOTE in LocalEnabledPlugins.current
    val savedNoteWidth = ownNoteWidths[noteId] ?: desktopNoteWidth
    var noteWidthBeingDragged by remember(noteId) { mutableStateOf<Float?>(null) }
    // Drops the dragged width once the saved width has caught up, so the slider never jumps back
    LaunchedEffect(savedNoteWidth) { noteWidthBeingDragged = null }
    val shownNoteWidth = noteWidthBeingDragged ?: savedNoteWidth
    val usesNoteWidthSetting = customHeader == null && isDesktopPlatform
    val noteSidePadding =
        if (usesNoteWidthSetting) maxOf(extraBlockSidePadding, DesktopDragHandleGutter) else extraBlockSidePadding
    var showNoteLinkMenu by remember { mutableStateOf(false) }
    var showCanvasLinkMenu by remember { mutableStateOf(false) }
    var showDatabaseLinkMenu by remember { mutableStateOf(false) }
    var taskOptionsTargetBlockId by remember { mutableStateOf<String?>(null) }
    var taskOptionsOccurrenceDate by remember { mutableStateOf<String?>(null) }

    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)

    var isKeyboardOpen by remember { mutableStateOf(false) }
    var isEditorFocused by remember { mutableStateOf(false) }
    var previousImeBottom by remember { mutableIntStateOf(0) }

    // Returns the toolbar to its main menu shortly after the keyboard closes
    LaunchedEffect(isKeyboardOpen) {
        if (isKeyboardOpen) return@LaunchedEffect
        delay(250.milliseconds)
        if (!isKeyboardOpen && mobileMenuState != MobileMenuState.MAIN) {
            onMobileMenuStateChange(MobileMenuState.MAIN)
        }
    }

    // Tells from the keyboard height whether the keyboard is opening or closing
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

    val showToolbar = !isSelectionMode && !isSearchActive && GlobalEditorState.focusedFieldsHidingToolbar == 0 &&
        (isKeyboardOpen || isDesktopPlatform || mobileMenuState != MobileMenuState.MAIN)

    SelectionModeObserver(isSelectionMode || GlobalEditorState.isDraggingBlocksOnPhone, onSelectionModeChange)

    // Reports whether the editing toolbar is on screen, and that it is gone when the note closes
    DisposableEffect(showToolbar) {
        onToolbarVisibleChange(showToolbar)
        onDispose { onToolbarVisibleChange(false) }
    }

    KmpBackHandler(enabled = isSelectionMode) {
        viewModel.clearSelection()
    }

    KmpBackHandler(enabled = mobileMenuState != MobileMenuState.MAIN) {
        onMobileMenuStateChange(MobileMenuState.MAIN)
    }

    val isLoading by viewModel.isLoading.collectAsState()

    val scope = rememberCoroutineScope()

    val handleToggleFavorite: () -> Unit = { viewModel.toggleFavorite() }
    val handleToggleWordCount: () -> Unit = { viewModel.toggleWordCount() }
    val handleSetAlignment: (TextAlignment) -> Unit = { viewModel.setAllBlocksAlignment(it) }
    val handleRemoveIcon: () -> Unit = {
        showOptionsMenu = false
        // Removes the icon once the phone menu has closed
        scope.launch { if (!isDesktopPlatform) delay(250.milliseconds); viewModel.updateIcon(null) }
    }
    /** Returns an action that closes the menu and then opens the image picker. */
    fun pickImageAfterMenuCloses(onImagePicked: (path: String) -> Unit): () -> Unit = {
        showOptionsMenu = false
        // Opens the image picker once the menu has closed
        scope.launch {
            delay((if (!isDesktopPlatform) 250L else 100L).milliseconds)
            withContext(Dispatchers.IO) {
                onPickImage(onImagePicked)
            }
        }
    }
    val handleAddCover = pickImageAfterMenuCloses { path -> viewModel.handleCoverImagePicked(path) }
    val handleUploadIcon = pickImageAfterMenuCloses { path -> viewModel.handleIconImagePicked(path) }
    val handleRemoveCover: () -> Unit = {
        showOptionsMenu = false
        // Removes the cover once the phone menu has closed
        scope.launch { if (!isDesktopPlatform) delay(250.milliseconds); viewModel.removeCoverImage() }
    }
    val handleDuplicate: () -> Unit = {
        showOptionsMenu = false
        viewModel.duplicateNote { isDuplicated ->
            // Tells the person whether the copy was made
            scope.launch {
                val message = if (isDuplicated) Res.string.note_duplicated else Res.string.note_could_not_duplicate
                showFeedback(getString(message))
            }
        }
    }
    val moveOptions = if (canBeMoved) {
        NoteMoveOptions(
            choices = destinationChoices,
            onMoveTo = viewModel::moveNote,
            onCopyToSpace = viewModel::copyNoteToSpace,
            loadMovePlaces = viewModel::movePlaces,
            loadTables = viewModel::tablesToMoveNoteTo,
            onMoveToTable = viewModel::moveNoteToTable
        )
    } else {
        null
    }
    val handleOpenMovePicker: () -> Unit = {
        showOptionsMenu = false
        showsMovePicker = true
    }
    val handleMoveToTrash: () -> Unit = {
        showOptionsMenu = false
        // Moves the note to the trash once the phone menu has closed
        scope.launch { if (!isDesktopPlatform) delay(250.milliseconds); viewModel.moveToTrash { onNavigateBack() } }
    }

    val handleCopyPlain: () -> Unit = {
        showOptionsMenu = false
        // Copies the note as plain text
        scope.launch {
            val text = viewModel.generatePlainTextExport()
            clipboardManager.setText(AnnotatedString(text))
            showFeedback(getString(Res.string.note_copied_to_clipboard))
        }
    }

    val handleCopyMarkdown: () -> Unit = {
        showOptionsMenu = false
        // Copies the note as Markdown
        scope.launch {
            val md = viewModel.generateMarkdownExport()
            clipboardManager.setText(AnnotatedString(md))
            showFeedback(getString(Res.string.note_copied_as_markdown))
        }
    }

    val handleDownloadMarkdown: () -> Unit = {
        showOptionsMenu = false
        // Saves the note as a Markdown file
        scope.launch {
            val safeTitle = noteTitle.ifBlank { "Untitled_Note" }.replace(Regex("[^a-zA-Z0-9.-]"), "_")
            onExportMarkdown(viewModel.generateMarkdownFileExport(safeTitle))
        }
    }

    val handleDownloadPdf: () -> Unit = {
        showOptionsMenu = false
        // Saves the note as a PDF once the menu has closed
        scope.launch {
            delay(300.milliseconds)
            val safeTitle = noteTitle.ifBlank { "Untitled_Note" }.replace(Regex("[^a-zA-Z0-9.-]"), "_")
            onExportPdf("$safeTitle.pdf", noteTitle, viewModel.blocksForExport())
        }
    }

    var titleTopPx by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var topBarBottomPx by remember { mutableFloatStateOf(0f) }
    val collapseRangePx = with(density) { 32.dp.toPx() }
    var baselineDistancePx by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val isAtScrollTop by remember {
        derivedStateOf {
            editorListState.firstVisibleItemIndex == 0 && editorListState.firstVisibleItemScrollOffset == 0
        }
    }
    // Measures how far the title is from the top bar while the note is at the top
    LaunchedEffect(isAtScrollTop, titleTopPx, topBarBottomPx) {
        if (isAtScrollTop) {
            baselineDistancePx = titleTopPx - topBarBottomPx
        }
    }
    val titleCollapseProgress by remember {
        derivedStateOf {
            val distance = titleTopPx - topBarBottomPx
            val scrolledPx = (baselineDistancePx - distance).coerceAtLeast(0f)
            (scrolledPx / collapseRangePx).coerceIn(0f, 1f)
        }
    }
    val topEdgeFadeInPx = with(density) { 48.dp.toPx() }
    val topEdgeFadeAlpha by remember {
        derivedStateOf {
            if (editorListState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (editorListState.firstVisibleItemScrollOffset / topEdgeFadeInPx).coerceIn(0f, 1f)
            }
        }
    }
    val onCollapsedTitleClick: () -> Unit = {
        // Scrolls back to the top of the note.
        scope.launch { editorListState.animateScrollToItem(0) }
    }

    val openNoteInTab = LocalNoteTabOpener.current
    val editorActions = remember(viewModel, onOpenFile, openNoteInTab) {
        object : ViewModelEditorActions(viewModel, onPickImage, onTakePhoto, onPickDocument, onOpenFile) {
            override fun backspaceLeavesTopOfNote(id: String) = viewModel.backspaceLeavesTopOfNote(id)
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

    CompositionLocalProvider(LocalIsEditingTemplate provides isEditingTemplate) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { paddingValues ->
        NotePaperTextureBox(
            area = PaperTextureArea.NOTES,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = paddingValues.calculateBottomPadding())
                .consumeWindowInsets(PaddingValues(bottom = paddingValues.calculateBottomPadding()))
        ) {
            if (isLoading) {
                var isLoadingSlowly by remember { mutableStateOf(false) }
                // Shows the loading circle only when loading takes a while
                LaunchedEffect(Unit) {
                    delay(300.milliseconds)
                    isLoadingSlowly = true
                }
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
                    if (isLoadingSlowly) CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val noteContentMaxWidth =
                        if (usesNoteWidthSetting) noteContentMaxWidthFor(shownNoteWidth, maxWidth) else Dp.Unspecified
                    EditorScreen(
                        blocks = blocks,
                        noteColumnLayout = noteColumnLayout,
                        subtaskProgressById = subtaskProgressById,
                        allLinkableNotes = allLinkableNotes,
                        notesInEverySpace = notesInEverySpace,
                        actions = editorActions,
                        focusRequest = focusRequest,
                        selectionRequest = selectionRequest,
                        topBarClearancePx = topBarBottomPx,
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
                                onTogglePin = { viewModel.togglePinSelectedBlocks() },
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
                        headerContent = customHeader ?: {
                            NoteHeader(
                                noteId = noteId,
                                isEditorFocused = isEditorFocused,
                                noteIcon = noteIcon,
                                noteTitle = noteTitle,
                                coverImagePath = coverImagePath,
                                showIconOptions = showIconOptions,
                                onDismissIconOptions = { showIconOptions = false },
                                onUploadIcon = handleUploadIcon,
                                onIconChange = { viewModel.updateIcon(it) },
                                onTitleChange = { viewModel.updateTitle(it) },
                                onIconClick = { showIconOptions = true },
                                onTitlePositioned = { titleTopPx = it.positionInRoot().y },
                                contentMaxWidth = noteContentMaxWidth,
                                sidePadding = noteSidePadding
                            )
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .onFocusChanged { isEditorFocused = it.hasFocus }
                            .hazeSource(state = hazeState),
                        listState = editorListState,
                        onUndo = { viewModel.undo() },
                        onRedo = { viewModel.redo() },
                        emptyNotePlaceholder = emptyNotePlaceholder,
                        singleTapStartsTyping = true,
                        contentMaxWidth = noteContentMaxWidth,
                        extraBlockSidePadding = noteSidePadding
                    )
                }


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
                        .zIndex(1f)
                        .imePadding()
                        .then(if (isDesktopPlatform) Modifier else Modifier.navigationBarsPadding())
                        .padding(bottom = 8.dp, start = if (isDesktopPlatform) 16.dp else 6.dp, end = if (isDesktopPlatform) 16.dp else 6.dp)
                ) {
                    EditorToolbar(
                        onClearSlashQuery = { editorActions.onClearSlashQuery() },
                        onReplaceSlashQuery = { editorActions.onReplaceSlashQuery(it) },
                        mobileMenuState = mobileMenuState,
                        onMenuStateChange = onMobileMenuStateChange,
                        query = slashQuery,
                        hazeState = hazeState,
                        onChangeBlockType = { editorActions.onChangeBlockType(it) },
                        onToggleFormat = { editorActions.onToggleFormat(it) },
                        onAdjustIndentation = { editorActions.onAdjustIndentation(it) },
                        onSetAlignment = { editorActions.onSetBlockAlignment(it) },
                        onInsertMediaBlock = { editorActions.onInsertMediaBlock(it) },
                        allLinkableNotes = allLinkableNotes,
                        mentionQuery = mentionQuery ?: "",
                        onMentionNoteSelected = { noteId ->
                            val note = allLinkableNotes.find { it.noteId == noteId }
                            val safeTitle = (note?.title ?: "").replace("[", "").replace("]", "").ifEmpty { "Untitled" }
                            EditorEventBus.confirmMentionEvent.tryEmit(safeTitle to noteId)
                        },
                        onMentionCreateNote = { title ->
                            val safeTitle = title.replace("[", "").replace("]", "").trim().ifEmpty { "Untitled" }
                            val newNoteId = editorActions.onCreateLinkedNote(safeTitle)
                            EditorEventBus.confirmMentionEvent.tryEmit(safeTitle to newNoteId)
                        },
                        onMentionCreateBlank = {
                            val newNoteId = editorActions.onCreateLinkedNote("Untitled")
                            EditorEventBus.confirmMentionAndOpenEvent.tryEmit("Untitled" to newNoteId)
                        },
                        onNoteLinkSelected = { noteId -> editorActions.onInsertLinkedNoteBlock(noteId) },
                        onNoteLinkCreateNote = { title ->
                            val newNoteId = editorActions.onCreateLinkedNote(title)
                            editorActions.onInsertLinkedNoteBlock(newNoteId)
                        },
                        onNoteLinkCreateBlank = {
                            val newNoteId = editorActions.onCreateLinkedNote("Untitled")
                            editorActions.onInsertLinkedNoteBlock(newNoteId)
                            editorActions.onNoteLinkClick(newNoteId)
                        },
                        onCanvasLinkSelected = { canvasNoteId -> editorActions.onInsertCanvasBlock(canvasNoteId) },
                        loadLinkableCanvases = { editorActions.getLinkableCanvases() },
                        onDatabaseLinkSelected = { databaseId -> editorActions.onInsertLinkedDatabaseBlock(databaseId) },
                        loadLinkableDatabases = { editorActions.getLinkableDatabases() },
                        onSelectCurrentBlock = {
                            GlobalEditorState.currentlyFocusedBlockId?.let { id ->
                                editorActions.onToggleSelection(id)
                            }
                        },
                        canUndo = canUndo,
                        canRedo = canRedo,
                        onUndo = { viewModel.undo() },
                        onRedo = { viewModel.redo() },
                        showHistory = true
                    )
                }

                // Word Count Overlay
                AnimatedVisibility(
                    visible = showWordCount && !isSelectionMode && !hideWordCount && customHeader == null,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(200)),
                    modifier = Modifier
                        .align(if (isDesktopPlatform) Alignment.BottomEnd else Alignment.BottomStart)
                        .imePadding()
                        .then(if (isDesktopPlatform) Modifier else Modifier.navigationBarsPadding())
                        .padding(
                            bottom = if (isDesktopPlatform) {14.dp} else {if (showToolbar) 60.dp else 15.dp},
                            start = 16.dp,
                            end = 16.dp
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .emberrBorder(WordCountPillShape)
                            .clip(WordCountPillShape)
                            .emberrBlur(hazeState, EmberrBlur.Regular)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = pluralStringResource(Res.plurals.note_word_count, wordCount, wordCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                if (customHeader == null) EmberrTopHeaderBar(
                    title = titleUnlessShownInTab(shownNoteTitle(noteTitle)),
                    titleVisibility = if (isEditingTemplate) 0f else titleCollapseProgress,
                    titleColor = topBarContentColor ?: MaterialTheme.colorScheme.onSurface,
                    onTitleClick = onCollapsedTitleClick,
                    topEdgeFadeAlpha = topEdgeFadeAlpha,
                    hazeState = hazeState,
                    hazeStyle = topBarButtonHazeStyle ?: EmberrBlur.Regular,
                    contentPadding = topHeaderBarPadding(
                        top = headerTopPadding,
                        horizontal = NoteTopBarSidePadding
                    ),
                    showBackButton = showBackButton,
                    reserveBackButtonSpace = false,
                    backIcon = backIcon ?: painterResource(Res.drawable.chevron_left),
                    backContentDescription = backLabel ?: stringResource(Res.string.common_back),
                    backTooltip = backLabel ?: stringResource(Res.string.common_back),
                    onPositioned = { topBarBottomPx = it.positionInRoot().y + it.size.height },
                    onBackClick = {
                        if (isSelectionMode) {
                            viewModel.clearSelection()
                        } else {
                            onNavigateBack()
                        }
                    },
                    overlayContent = {
                        if (isEditingTemplate) {
                            EditingTemplatePill(
                                hazeState = hazeState,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    },
                    actions = {
                        Box(
                            modifier = if (isDesktopPlatform) {
                                Modifier
                            } else {
                                Modifier
                                    .mobileMenuArea(optionsMenuAnchor)
                                    .mobileMenuTrigger(optionsMenuAnchor)
                                    .opensMobileMenuOnHold(optionsMenuAnchor) { showOptionsMenu = true }
                            }
                        ) {
                            TopBarIconButton(
                                icon = painterResource(Res.drawable.ellipsis),
                                contentDescription = stringResource(Res.string.note_options),
                                bgColor = Color.Transparent,
                                tint = MaterialTheme.colorScheme.primary,
                                hazeState = hazeState,
                                hazeStyle = topBarButtonHazeStyle ?: EmberrBlur.Regular,
                                tooltip = stringResource(Res.string.note_more_options),
                                onClick = { showOptionsMenu = true }
                            )

                            if (isDesktopPlatform) {
                                EmberrDesktopMenu(
                                    expanded = showOptionsMenu,
                                    onDismissRequest = { showOptionsMenu = false }
                                ) {
                                    NoteOptionsDesktopMenu(
                                        isFavorite = isFavorite,
                                        canBeFavorited = canBeFavorited,
                                        noteIcon = noteIcon,
                                        hasCover = coverImagePath != null,
                                        showWordCount = showWordCount,
                                        blockAlignment = blockAlignment,
                                        onDismiss = { showOptionsMenu = false },
                                        onToggleFavorite = handleToggleFavorite,
                                        onDuplicate = if (canBeDuplicated) handleDuplicate else null,
                                        moveOptions = moveOptions,
                                        onPickMovePlaceInOtherSpace = { destination -> placeToCopyTo = destination },
                                        onRemoveIcon = handleRemoveIcon,
                                        onIconPicked = viewModel::updateIcon,
                                        onUploadIcon = handleUploadIcon,
                                        isEditingTemplate = isEditingTemplate,
                                        onAddCover = handleAddCover,
                                        onRemoveCover = handleRemoveCover,
                                        onPrebuiltCoverPicked = viewModel::applyPrebuiltCover,
                                        coverLinkFetch = coverLinkFetch,
                                        onCoverLinkSubmitted = viewModel::handleCoverLinkSubmitted,
                                        onToggleWordCount = handleToggleWordCount,
                                        noteWidth = shownNoteWidth,
                                        onNoteWidthChange = { noteWidthBeingDragged = it },
                                        onNoteWidthChangeFinished = {
                                            val newNoteWidth = noteWidthBeingDragged
                                            if (newNoteWidth != null) {
                                                noteWidthSaver.save(noteId, newNoteWidth, eachNoteHasOwnWidth)
                                            }
                                        },
                                        onSetAlignment = handleSetAlignment,
                                        onMoveToTrash = handleMoveToTrash,
                                        onCopyPlain = handleCopyPlain,
                                        onCopyMarkdown = handleCopyMarkdown,
                                        onDownloadMarkdown = handleDownloadMarkdown,
                                        onDownloadPdf = handleDownloadPdf,
                                        showStickyNoteOption = !isStickyNote,
                                        onOpenAsStickyNote = {
                                            showOptionsMenu = false
                                            StickyNoteWindowBus.open(noteId)
                                        }
                                    )
                                }
                            } else {
                                NoteOptionsMobileMenu(
                                    anchor = optionsMenuAnchor,
                                    expanded = showOptionsMenu,
                                    isFavorite = isFavorite,
                                    canBeFavorited = canBeFavorited,
                                    notificationPin = notificationPinFor(noteId, noteTitle),
                                    noteIcon = noteIcon,
                                    hasCover = coverImagePath != null,
                                    showWordCount = showWordCount,
                                    blockAlignment = blockAlignment,
                                    onDismiss = { showOptionsMenu = false },
                                    onToggleFavorite = handleToggleFavorite,
                                    onDuplicate = if (canBeDuplicated) handleDuplicate else null,
                                    moveOptions = moveOptions,
                                    onOpenMovePicker = handleOpenMovePicker,
                                    onRemoveIcon = handleRemoveIcon,
                                    onIconPicked = viewModel::updateIcon,
                                    onUploadIcon = handleUploadIcon,
                                    onAddCover = handleAddCover,
                                    onRemoveCover = handleRemoveCover,
                                    onPrebuiltCoverPicked = viewModel::applyPrebuiltCover,
                                    coverLinkFetch = coverLinkFetch,
                                    onCoverLinkSubmitted = viewModel::handleCoverLinkSubmitted,
                                    onToggleWordCount = handleToggleWordCount,
                                    onSetAlignment = handleSetAlignment,
                                    onMoveToTrash = handleMoveToTrash,
                                    onCopyPlain = handleCopyPlain,
                                    onCopyMarkdown = handleCopyMarkdown,
                                    isEditingTemplate = isEditingTemplate,
                                    onDownloadMarkdown = handleDownloadMarkdown,
                                    onDownloadPdf = handleDownloadPdf
                                )
                            }
                            if (moveOptions != null) {
                                NoteMovePicker(moveOptions, showsMovePicker, onDismiss = { showsMovePicker = false })
                                CopyToOtherSpaceDialog(place = placeToCopyTo, onDismiss = { placeToCopyTo = null }, onCopy = moveOptions.onCopyToSpace)
                            }
                        }
                    }
                )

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
                        onTogglePin = { viewModel.togglePinSelectedBlocks() },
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

                if (subNotePanelId != null) {
                    SubNotePanel(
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

                if (!isDesktopPlatform) {
                    PhoneIconOptionsSheet(
                        expanded = showIconOptions,
                        onDismiss = { showIconOptions = false },
                        noteIcon = noteIcon,
                        onIconPicked = viewModel::updateIcon,
                        onUploadClick = handleUploadIcon,
                        onRemoveIcon = handleRemoveIcon
                    )
                }
            }
        }
    }
    }
}

private val NoteTopBarSidePadding = if (isDesktopPlatform) 22.dp else 16.dp

/** The top of a note: its cover image, icon with its options menu, and title. */
@Composable
private fun NoteHeader(
    noteId: String,
    isEditorFocused: Boolean,
    noteIcon: String?,
    noteTitle: String,
    coverImagePath: String?,
    showIconOptions: Boolean,
    onDismissIconOptions: () -> Unit,
    onUploadIcon: () -> Unit,
    onIconChange: (String?) -> Unit,
    onTitleChange: (String) -> Unit,
    onIconClick: () -> Unit,
    onTitlePositioned: (androidx.compose.ui.layout.LayoutCoordinates) -> Unit = {},
    contentMaxWidth: Dp = Dp.Unspecified,
    sidePadding: Dp
) {
    val topPadding by animateDpAsState(
        targetValue = if (noteIcon != null) 48.dp else 16.dp,
        label = "TopPadding"
    )

    Column(modifier = Modifier.fillMaxWidth()) {

        Box(modifier = Modifier.fillMaxWidth()) {

            if (coverImagePath != null || noteIcon != null) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (coverImagePath != null) {
                        NoteCoverImage(
                            noteId = noteId,
                            coverImagePath = coverImagePath,
                            isEditorFocused = isEditorFocused,
                            actionsEndPadding = NoteTopBarSidePadding,
                            modifier = Modifier.fillMaxWidth().height(if (isDesktopPlatform) 260.dp else 210.dp)
                        )
                    } else {
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .stableStatusBarsPadding()
                                .height(120.dp)
                        )
                    }

                    if (noteIcon != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .centeredWithMaxWidth(contentMaxWidth)
                                .fillMaxWidth()
                                .padding(horizontal = sidePadding)
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = if (isDesktopPlatform) 30.dp else 17.dp)
                                    .graphicsLayer {
                                        translationY = 36.dp.toPx()
                                    }
                                    .height(80.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = onIconClick
                                    ),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                NoteIconView(savedIcon = noteIcon, iconSize = 58.dp, modifier = Modifier.padding(bottom = 4.dp)) { emoji ->
                                    Text(
                                        text = emoji,
                                        style = TextStyle(
                                            fontSize = 58.sp,
                                            textAlign = TextAlign.Center,
                                            lineHeight = 58.sp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .stableStatusBarsPadding()
                        .height(56.dp)
                )
            }

            if (isDesktopPlatform) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .centeredWithMaxWidth(contentMaxWidth)
                        .fillMaxWidth()
                        .padding(horizontal = sidePadding)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 30.dp)
                            .offset(y = 36.dp)
                    ) {
                        EmberrDesktopMenu(
                            expanded = showIconOptions,
                            onDismissRequest = onDismissIconOptions
                        ) {
                            Column(modifier = Modifier.width(DesktopIconMenuWidth)) {
                                DesktopIconOptionsContent(
                                    noteIcon = noteIcon,
                                    onIconPicked = onIconChange,
                                    onUploadIcon = onUploadIcon,
                                    onRemoveIcon = { onIconChange(null) },
                                    onDismiss = onDismissIconOptions
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .centeredWithMaxWidth(contentMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = sidePadding)
                .padding(horizontal = if (isDesktopPlatform) 35.dp else 19.dp)
        ) {
            Spacer(modifier = Modifier.height(topPadding))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .onGloballyPositioned(onTitlePositioned)
            ) {
                val titleStyle = MaterialTheme.typography.titleLarge.let {
                    it.copy(fontSize = it.fontSize * 1.5f, lineHeight = it.lineHeight * 1.2f)
                }
                NoteTitleField(
                    noteTitle = if (noteTitle.isBlank()) noteTitle else shownNoteTitle(noteTitle),
                    onTitleChange = onTitleChange,
                    style = titleStyle,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (LocalIsEditingTemplate.current) {
                Text(
                    text = stringResource(Res.string.editor_template_placeholder_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun NoteTitleField(
    noteTitle: String,
    onTitleChange: (String) -> Unit,
    style: TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false
) {
    val crossBlockSelection = LocalCrossBlockSelection.current
    val focusRequester = remember { FocusRequester() }
    var titleValue by remember { mutableStateOf(TextFieldValue(noteTitle, TextRange(noteTitle.length))) }
    val shownValue = if (titleValue.text == noteTitle) titleValue else TextFieldValue(noteTitle, TextRange(noteTitle.length))
    var titleLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var titleCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val latestTitle by rememberUpdatedState(noteTitle)
    var isTitleFocused by remember { mutableStateOf(false) }
    val latestShownValue by rememberUpdatedState(shownValue)
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val isEditingTemplate = LocalIsEditingTemplate.current
    var slashIndex by remember { mutableStateOf<Int?>(null) }
    val slashQuery = slashIndex?.let { titleSlashQueryOf(shownValue, it) }
    var slashMenuSelectedIndex by remember(slashQuery) { mutableIntStateOf(0) }

    fun replaceSlashQueryWith(text: String) {
        val start = slashIndex ?: return
        val value = latestShownValue
        val end = value.selection.end
        val insertedText = "$text "
        val newText = value.text.substring(0, start) + insertedText + value.text.substring(end)
        slashIndex = null
        titleValue = TextFieldValue(newText, TextRange(start + insertedText.length))
        onTitleChange(newText)
    }

    val slashMenuLabels = rememberSlashMenuLabels()
    val slashMenuSection = remember(slashQuery, usesTwentyFourHourClock, isEditingTemplate, slashMenuLabels) {
        slashQuery?.let { query ->
            dateAndTimeSlashMenuSection(slashMenuLabels, ::replaceSlashQueryWith, usesTwentyFourHourClock, isEditingTemplate)
                .let { section -> section.copy(items = section.items.filter { it.matchesSlashQuery(query) }) }
                .takeIf { it.items.isNotEmpty() }
        }
    }

    DisposableEffect(Unit) {
        onDispose { if (isTitleFocused) GlobalEditorState.isNoteTitleFocused = false }
    }

    LaunchedEffect(EditorEventBus.insertTextSignal) {
        val request = EditorEventBus.insertTextSignal ?: return@LaunchedEffect
        if (request.blockId != NOTE_TITLE_FIELD_ID || !isTitleFocused) return@LaunchedEffect
        titleValue = shownValue.withTextInsertedAtCursor(request.text)
        onTitleChange(titleValue.text)
    }

    DisposableEffect(crossBlockSelection) {
        val focusTitleAtEnd: () -> Unit = {
            titleValue = TextFieldValue(latestTitle, TextRange(latestTitle.length))
            runCatching { focusRequester.requestFocus() }
        }
        crossBlockSelection?.focusFieldAboveBlocks = focusTitleAtEnd
        onDispose {
            if (crossBlockSelection?.focusFieldAboveBlocks === focusTitleAtEnd) crossBlockSelection?.focusFieldAboveBlocks = null
        }
    }

    fun cursorWindowX(): Float? {
        val layout = titleLayout ?: return null
        val coordinates = titleCoordinates?.takeIf { it.isAttached } ?: return null
        val cursorRect = layout.getCursorRect(shownValue.selection.end.coerceIn(0, layout.layoutInput.text.length))
        return coordinates.localToWindow(cursorRect.topLeft).x
    }

    fun moveCaretIntoNote(windowX: Float?): Boolean =
        crossBlockSelection?.moveCaretIntoFirstBlock(windowX, selectsBlocksWithoutText = isDesktopPlatform) == true

    fun isCursorOnLastLine(): Boolean {
        val layout = titleLayout ?: return false
        return layout.getLineForOffset(shownValue.selection.end.coerceIn(0, layout.layoutInput.text.length)) == layout.lineCount - 1
    }

    Box(modifier = modifier) {
        if (noteTitle.isEmpty()) {
            Text(
                text = stringResource(Res.string.common_untitled),
                style = style,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
            )
        }
        BasicTextField(
            value = shownValue,
            onValueChange = { newValue ->
                val cursor = newValue.selection.end
                val typedSlash = newValue.text.length == shownValue.text.length + 1 &&
                    newValue.selection.collapsed &&
                    cursor > 0 &&
                    newValue.text[cursor - 1] == '/'
                slashIndex = when {
                    isDesktopPlatform && typedSlash -> cursor - 1
                    else -> slashIndex?.takeIf { titleSlashQueryOf(newValue, it) != null }
                }
                titleValue = newValue
                if (newValue.text != noteTitle) onTitleChange(newValue.text)
            },
            textStyle = style.copy(
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { moveCaretIntoNote(windowX = null) }),
            onTextLayout = { titleLayout = it },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                    isTitleFocused = focusState.isFocused
                    GlobalEditorState.isNoteTitleFocused = focusState.isFocused
                    if (!focusState.isFocused) slashIndex = null
                }
                .onGloballyPositioned { titleCoordinates = it }
                .onPreviewKeyEvent { event ->
                    val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
                    val slashMenuItems = slashMenuSection?.items
                    if (slashMenuItems != null) {
                        val isKeyDown = event.type == KeyEventType.KeyDown
                        when {
                            event.key == Key.DirectionDown || event.key == Key.DirectionUp -> {
                                if (isKeyDown) {
                                    val step = if (event.key == Key.DirectionDown) 1 else -1
                                    slashMenuSelectedIndex = (slashMenuSelectedIndex + step).mod(slashMenuItems.size)
                                }
                                return@onPreviewKeyEvent true
                            }
                            isEnter -> {
                                if (isKeyDown) slashMenuItems.getOrNull(slashMenuSelectedIndex)?.action?.invoke()
                                return@onPreviewKeyEvent true
                            }
                            event.key == Key.Escape -> {
                                if (isKeyDown) slashIndex = null
                                return@onPreviewKeyEvent true
                            }
                        }
                    }
                    val movesDownIntoNote = event.type == KeyEventType.KeyDown &&
                        event.key == Key.DirectionDown &&
                        !event.isShiftPressed &&
                        !event.isCtrlPressed &&
                        !event.isMetaPressed &&
                        isCursorOnLastLine()
                    when {
                        isEnter -> {
                            if (event.type == KeyEventType.KeyDown) moveCaretIntoNote(windowX = null)
                            true
                        }
                        movesDownIntoNote -> moveCaretIntoNote(cursorWindowX())
                        else -> false
                    }
                },
            singleLine = singleLine
        )

        val shownSlashIndex = slashIndex
        val layout = titleLayout
        if (slashMenuSection != null && shownSlashIndex != null && layout != null && shownSlashIndex < layout.layoutInput.text.length) {
            val slashRect = layout.getBoundingBox(shownSlashIndex)
            val density = LocalDensity.current
            Box(
                modifier = Modifier
                    .offset { IntOffset(slashRect.left.roundToInt(), slashRect.top.roundToInt()) }
                    .size(width = 1.dp, height = with(density) { slashRect.height.toDp() })
            ) {
                EmberrDesktopMenu(
                    expanded = true,
                    onDismissRequest = { slashIndex = null },
                    properties = PopupProperties(focusable = false),
                    modifier = Modifier
                        .width(290.dp)
                        .heightIn(max = 400.dp)
                ) {
                    SlashMenuList(sections = listOf(slashMenuSection), selectedIndex = slashMenuSelectedIndex)
                }
            }
        }
    }
}

private fun titleSlashQueryOf(value: TextFieldValue, slashIndex: Int): String? {
    val cursor = value.selection.end
    if (!value.selection.collapsed || slashIndex >= value.text.length || value.text[slashIndex] != '/' || cursor <= slashIndex) return null
    val query = value.text.substring(slashIndex + 1, cursor)
    return query.takeUnless { it.any(Char::isWhitespace) }
}

@Composable
private fun EditingTemplatePill(hazeState: HazeState?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
        contentColor = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .emberrBorder(shape)
            .clip(shape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
    ) {
        Text(
            text = stringResource(Res.string.note_editing_template),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

// Options menus (BottomSheet & Desktop Popup)
/** Shows the note's ⋯ menu rows on desktop: icon, cover, export, sticky note and the other note actions. */
@Composable
fun NoteOptionsDesktopMenu(
    isFavorite: Boolean,
    canBeFavorited: Boolean,
    noteIcon: String?,
    hasCover: Boolean,
    showWordCount: Boolean,
    blockAlignment: TextAlignment?,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDuplicate: (() -> Unit)?,
    moveOptions: NoteMoveOptions?,
    onPickMovePlaceInOtherSpace: (NoteDestination) -> Unit,
    onRemoveIcon: () -> Unit,
    onIconPicked: (savedIcon: String) -> Unit,
    onUploadIcon: () -> Unit,
    onAddCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onPrebuiltCoverPicked: (resourcePath: String) -> Unit,
    coverLinkFetch: ImageLinkFetch?,
    onCoverLinkSubmitted: (address: String) -> Unit,
    onToggleWordCount: () -> Unit,
    noteWidth: Float,
    onNoteWidthChange: (Float) -> Unit,
    onNoteWidthChangeFinished: () -> Unit,
    onSetAlignment: (TextAlignment) -> Unit,
    onMoveToTrash: () -> Unit,
    onCopyPlain: () -> Unit = {},
    onCopyMarkdown: () -> Unit = {},
    onDownloadMarkdown: () -> Unit = {},
    isEditingTemplate: Boolean = false,
    onDownloadPdf: () -> Unit = {},
    showStickyNoteOption: Boolean = true,
    onOpenAsStickyNote: () -> Unit = {}
) {
    Column(modifier = Modifier.width(NoteOptionsMenuWidth)) {
        DesktopSubmenuItem(painterResource(Res.drawable.ghost_smile), stringResource(Res.string.note_choose_icon), menuWidth = DesktopIconMenuWidth) {
            DesktopIconOptionsContent(
                noteIcon = noteIcon,
                onIconPicked = onIconPicked,
                onUploadIcon = onUploadIcon,
                onRemoveIcon = onRemoveIcon,
                onDismiss = onDismiss
            )
        }
        DesktopSubmenuItem(painterResource(Res.drawable.image), stringResource(Res.string.note_cover_options), menuWidth = 400.dp) {
            PrebuiltCoverGrid(
                coversPerRow = 4,
                onCoverPicked = { resourcePath -> onDismiss(); onPrebuiltCoverPicked(resourcePath) },
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            CoverLinkField(
                coverLinkFetch = coverLinkFetch,
                onCoverLinkSubmitted = onCoverLinkSubmitted,
                onCoverLinkApplied = onDismiss,
                modifier = Modifier.padding(EmberrDesktopMenuFieldPadding)
            )
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.note_upload_cover),
                icon = { EmberrMenuIcon(Res.drawable.image) },
                onClick = { onDismiss(); onAddCover() }
            )
            if (hasCover) {
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.note_remove_cover),
                    icon = { EmberrMenuIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
                    labelColor = MaterialTheme.colorScheme.error,
                    onClick = { onDismiss(); onRemoveCover() }
                )
            }
        }

        EmberrMobileMenuDivider()

        val wordCountText =
            if (showWordCount) stringResource(Res.string.note_hide_word_count) else stringResource(Res.string.note_show_word_count)
        EmberrDesktopMenuOption(
            label = wordCountText,
            icon = { EmberrMenuIcon(rememberVectorPainter(Icons.Default.FormatSize)) },
            onClick = onToggleWordCount
        )

        DesktopSubmenuItem(painterResource(Res.drawable.textalign_left2), stringResource(Res.string.note_alignment)) {
            ALIGNMENT_OPTIONS.forEach { option ->
                val isSelected = option.alignment == blockAlignment
                EmberrDesktopMenuOption(
                    label = stringResource(option.label),
                    isSelected = isSelected,
                    icon = { AlignmentOptionIcon(option, isSelected) },
                    onClick = { onSetAlignment(option.alignment) }
                )
            }
        }

        DesktopSubmenuItem(rememberVectorPainter(Icons.Default.Straighten), stringResource(Res.string.note_note_width)) {
            NoteWidthSlider(
                noteWidth = noteWidth,
                onNoteWidthChange = onNoteWidthChange,
                onNoteWidthChangeFinished = onNoteWidthChangeFinished,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }

        if (showStickyNoteOption || !isEditingTemplate) {
            EmberrMobileMenuDivider()
        }

        val favIcon =
            painterResource(if (isFavorite) Res.drawable.star else Res.drawable.star_outline)
        val favText =
            if (isFavorite) stringResource(Res.string.note_unfavorite) else stringResource(Res.string.note_favorite)

        if (!isEditingTemplate && canBeFavorited) {
            EmberrDesktopMenuOption(
                label = favText,
                icon = { EmberrMenuIcon(favIcon) },
                onClick = onToggleFavorite
            )
        }

        if (onDuplicate != null) {
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.note_duplicate),
                icon = { EmberrMenuIcon(Res.drawable.copy) },
                onClick = onDuplicate
            )
        }

        if (moveOptions != null) NoteMoveDesktopSubmenu(moveOptions, onCloseMenu = onDismiss, onPickInOtherSpace = onPickMovePlaceInOtherSpace)

        if (showStickyNoteOption) {
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.note_open_as_sticky_note),
                icon = { EmberrMenuIcon(Res.drawable.square_arrow_out_up_right, iconSize = SquareFrameMenuIconSize) },
                onClick = onOpenAsStickyNote
            )
        }

        if (!isEditingTemplate) {
            DesktopSubmenuItem(painterResource(Res.drawable.share), stringResource(Res.string.note_export_note), iconSize = SquareFrameMenuIconSize) {
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.note_copy_text),
                    icon = { EmberrMenuIcon(Res.drawable.copy) },
                    onClick = { onDismiss(); onCopyPlain() }
                )
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.note_copy_as_markdown),
                    icon = { EmberrMenuIcon(Res.drawable.code) },
                    onClick = { onDismiss(); onCopyMarkdown() }
                )
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.note_download_markdown),
                    icon = { EmberrMenuIcon(Res.drawable.file_code_corner) },
                    onClick = { onDismiss(); onDownloadMarkdown() }
                )
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.note_download_pdf),
                    icon = { EmberrMenuIcon(Res.drawable.file_pdf) },
                    onClick = { onDismiss(); onDownloadPdf() }
                )
            }

            EmberrMobileMenuDivider()

            EmberrDesktopMenuOption(
                label = stringResource(Res.string.note_move_to_trash),
                icon = { EmberrMenuIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
                labelColor = MaterialTheme.colorScheme.error,
                onClick = { onDismiss(); onMoveToTrash() }
            )
        }
    }
}

private const val NARROWEST_NOTE_WIDTH = 600f

/** Turns the note width setting into the widest a page may be, or no limit when it is set to full width. */
internal fun noteContentMaxWidthFor(noteWidthSetting: Float, noteAreaWidth: Dp): Dp {
    if (noteWidthSetting >= SyncConstants.FULL_DESKTOP_NOTE_WIDTH) return Dp.Unspecified
    val narrowestWidth = NARROWEST_NOTE_WIDTH.dp
    val shareOfExtraRoom = ((noteWidthSetting - NARROWEST_NOTE_WIDTH) /
        (SyncConstants.FULL_DESKTOP_NOTE_WIDTH - NARROWEST_NOTE_WIDTH)).coerceIn(0f, 1f)
    return narrowestWidth + maxOf(noteAreaWidth - narrowestWidth, 0.dp) * shareOfExtraRoom
}

/** Shows the slider for the page width, from narrow to full, which notes and text files share. */
@Composable
internal fun NoteWidthSlider(
    noteWidth: Float,
    onNoteWidthChange: (Float) -> Unit,
    onNoteWidthChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        EmberrSlider(
            value = noteWidth.coerceIn(NARROWEST_NOTE_WIDTH, SyncConstants.FULL_DESKTOP_NOTE_WIDTH),
            onValueChange = onNoteWidthChange,
            onValueChangeFinished = onNoteWidthChangeFinished,
            valueRange = NARROWEST_NOTE_WIDTH..SyncConstants.FULL_DESKTOP_NOTE_WIDTH
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(Res.string.note_width_narrow), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(Res.string.note_width_full), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private class AlignmentOption(val alignment: TextAlignment, val icon: DrawableResource, val label: StringResource)

private val ALIGNMENT_OPTIONS = listOf(
    AlignmentOption(TextAlignment.LEFT, Res.drawable.textalign_left2, Res.string.note_align_left),
    AlignmentOption(TextAlignment.CENTER, Res.drawable.textalign_center2, Res.string.note_align_center),
    AlignmentOption(TextAlignment.RIGHT, Res.drawable.textalign_right2, Res.string.note_align_right),
    AlignmentOption(TextAlignment.JUSTIFY, Res.drawable.textalign_justifycenter2, Res.string.note_align_justify)
)

@Composable
private fun AlignmentOptionIcon(option: AlignmentOption, isSelected: Boolean) {
    Icon(
        painter = painterResource(option.icon),
        contentDescription = null,
        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(20.dp)
    )
}

private enum class NoteOptionsSubmenu { EXPORT, ALIGNMENT }

private enum class NoteOptionsSheet { ICON, COVER }

/** Shows the note's ⋯ menu rows on phones: icon, cover, favorite, export and the other note actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteOptionsMobileMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    isFavorite: Boolean,
    canBeFavorited: Boolean,
    notificationPin: NotificationPin,
    noteIcon: String?,
    hasCover: Boolean,
    showWordCount: Boolean,
    blockAlignment: TextAlignment?,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDuplicate: (() -> Unit)?,
    moveOptions: NoteMoveOptions?,
    onOpenMovePicker: () -> Unit,
    onRemoveIcon: () -> Unit,
    onIconPicked: (savedIcon: String) -> Unit,
    onUploadIcon: () -> Unit,
    onAddCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onPrebuiltCoverPicked: (resourcePath: String) -> Unit,
    coverLinkFetch: ImageLinkFetch?,
    onCoverLinkSubmitted: (address: String) -> Unit,
    onToggleWordCount: () -> Unit,
    onSetAlignment: (TextAlignment) -> Unit,
    onMoveToTrash: () -> Unit,
    onCopyPlain: () -> Unit,
    onCopyMarkdown: () -> Unit,
    isEditingTemplate: Boolean,
    onDownloadMarkdown: () -> Unit,
    onDownloadPdf: () -> Unit
) {
    var openSubmenu by remember { mutableStateOf<NoteOptionsSubmenu?>(null) }
    var openSheet by remember { mutableStateOf<NoteOptionsSheet?>(null) }

    LaunchedEffect(expanded) {
        if (!expanded) openSubmenu = null
    }

    fun closeMenuAnd(action: () -> Unit) {
        onDismiss()
        action()
    }

    EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.note_choose_icon),
            icon = { EmberrMenuIcon(Res.drawable.ghost_smile) },
            onClick = { closeMenuAnd { openSheet = NoteOptionsSheet.ICON } }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.note_cover_options),
            icon = { EmberrMenuIcon(Res.drawable.image) },
            onClick = { closeMenuAnd { openSheet = NoteOptionsSheet.COVER } }
        )
        EmberrMobileMenuDivider()
        EmberrMobileMenuOption(
            label = if (showWordCount) stringResource(Res.string.note_hide_word_count) else stringResource(Res.string.note_show_word_count),
            icon = { EmberrMenuIcon(rememberVectorPainter(Icons.Default.FormatSize)) },
            onClick = { closeMenuAnd(onToggleWordCount) }
        )
        EmberrMobileSubmenuOption(
            label = stringResource(Res.string.note_alignment),
            icon = { EmberrMenuIcon(Res.drawable.textalign_left2) },
            isOpen = openSubmenu == NoteOptionsSubmenu.ALIGNMENT,
            onOpen = { openSubmenu = NoteOptionsSubmenu.ALIGNMENT },
            onClose = { openSubmenu = null }
        ) {
            ALIGNMENT_OPTIONS.forEach { option ->
                val isSelected = option.alignment == blockAlignment
                EmberrMobileMenuOption(
                    label = stringResource(option.label),
                    isSelected = isSelected,
                    icon = { AlignmentOptionIcon(option, isSelected) },
                    onClick = { closeMenuAnd { onSetAlignment(option.alignment) } }
                )
            }
        }
        if (!isEditingTemplate) {
            EmberrMobileMenuDivider()
            if (canBeFavorited) {
                EmberrMobileMenuOption(
                    label = if (isFavorite) stringResource(Res.string.note_unfavorite) else stringResource(Res.string.note_favorite),
                    icon = { EmberrMenuIcon(if (isFavorite) Res.drawable.star else Res.drawable.star_outline) },
                    onClick = { closeMenuAnd(onToggleFavorite) }
                )
            }
            if (onDuplicate != null) {
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.note_duplicate),
                    icon = { EmberrMenuIcon(Res.drawable.copy) },
                    onClick = { closeMenuAnd(onDuplicate) }
                )
            }
            if (moveOptions != null) NoteMoveMobileMenuOption(onOpenMovePicker)
            NotificationPinMenuOption(notificationPin, onClick = { closeMenuAnd(notificationPin.toggle) })
            EmberrMobileSubmenuOption(
                label = stringResource(Res.string.note_export_note),
                icon = { EmberrMenuIcon(Res.drawable.share, iconSize = SquareFrameMenuIconSize) },
                isOpen = openSubmenu == NoteOptionsSubmenu.EXPORT,
                onOpen = { openSubmenu = NoteOptionsSubmenu.EXPORT },
                onClose = { openSubmenu = null }
            ) {
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.note_copy_text),
                    icon = { EmberrMenuIcon(Res.drawable.copy) },
                    onClick = { closeMenuAnd(onCopyPlain) }
                )
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.note_copy_as_markdown),
                    icon = { EmberrMenuIcon(Res.drawable.code) },
                    onClick = { closeMenuAnd(onCopyMarkdown) }
                )
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.note_download_markdown),
                    icon = { EmberrMenuIcon(Res.drawable.file_code_corner) },
                    onClick = { closeMenuAnd(onDownloadMarkdown) }
                )
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.note_download_pdf),
                    icon = { EmberrMenuIcon(Res.drawable.file_pdf) },
                    onClick = { closeMenuAnd(onDownloadPdf) }
                )
            }
        }
        EmberrMobileMenuDivider()
        EmberrMobileMenuOption(
            label = stringResource(Res.string.note_move_to_trash),
            icon = { EmberrMenuIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
            labelColor = MaterialTheme.colorScheme.error,
            onClick = { closeMenuAnd(onMoveToTrash) }
        )
    }

    PhoneIconOptionsSheet(
        expanded = openSheet == NoteOptionsSheet.ICON,
        onDismiss = { openSheet = null },
        noteIcon = noteIcon,
        onIconPicked = { savedIcon -> onIconPicked(savedIcon); openSheet = null },
        onUploadClick = { onUploadIcon(); openSheet = null },
        onRemoveIcon = { onRemoveIcon(); openSheet = null }
    )

    EmberrBottomSheet(
        expanded = openSheet == NoteOptionsSheet.COVER,
        onDismiss = { openSheet = null },
        title = stringResource(Res.string.note_cover_options),
        headerAction = if (hasCover) {
            EmberrBottomSheetAction(
                icon = painterResource(Res.drawable.trash),
                contentDescription = stringResource(Res.string.note_remove_cover),
                tint = MaterialTheme.colorScheme.error,
                tooltip = stringResource(Res.string.note_remove_cover),
                closesSheet = true,
                onClick = onRemoveCover
            )
        } else {
            null
        },
        contentHorizontalPadding = 0.dp,
        scrollsContent = false
    ) { closeAnd ->
      CompositionLocalProvider(
        LocalIndication provides NoRippleIndicationNodeFactory,
        LocalRippleConfiguration provides null
      ) {
        PhoneCoverSheetBody(
            coverLinkFetch = coverLinkFetch,
            onCoverLinkSubmitted = onCoverLinkSubmitted,
            onCoverLinkApplied = { closeAnd { } },
            onPrebuiltCoverPicked = { resourcePath -> closeAnd { onPrebuiltCoverPicked(resourcePath) } },
            onUploadCover = { closeAnd { onAddCover() } }
        )
      }
    }
}