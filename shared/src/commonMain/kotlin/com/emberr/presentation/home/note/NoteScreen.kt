package com.emberr.presentation.home.note

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.domain.model.CredentialsEdit
import com.emberr.presentation.shared.components.shownNoteTitle
import com.emberr.presentation.shared.editor.centeredWithMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.presentation.shared.components.emberrBorder
import emberr.shared.generated.resources.star
import emberr.shared.generated.resources.star_outline
import org.koin.compose.viewmodel.koinViewModel
import com.emberr.presentation.shared.stableStatusBarsPadding
import com.emberr.presentation.shared.fullKeyboardHeightPx
import com.emberr.presentation.shared.heightWhileKeyboardMoves
import com.emberr.presentation.shared.editor.markdown.copyEmberrBlocks
import com.emberr.presentation.shared.editor.selection.BlockSelectionMenuContent
import com.emberr.presentation.shared.editor.selection.LocalCrossBlockSelection
import com.emberr.presentation.shared.editor.selection.BlockSelectionPill
import com.emberr.presentation.shared.editor.EditorScreen
import com.emberr.presentation.shared.editor.ImageLinkFetch
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.movie.MovieBlockEditor
import com.emberr.presentation.shared.editor.blockViews.movie.WatchlistBlockEditor
import com.emberr.presentation.shared.editor.EditorActions
import com.emberr.presentation.shared.editor.selection.CrossBlockTextRange
import com.emberr.presentation.shared.editor.markdown.MarkdownShortcut
import com.emberr.presentation.shared.editor.selection.SelectionModeObserver
import com.emberr.presentation.calendar.EventEditorSheetHost
import com.emberr.presentation.people.PersonView
import com.emberr.presentation.calendar.RecurrenceScopeChooser
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.EmberrBottomSheet
import com.emberr.presentation.shared.components.EmberrBottomSheetAction
import com.emberr.presentation.shared.icons.NoteIconView
import com.emberr.presentation.shared.components.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.EmberrDesktopMenuOption
import com.emberr.presentation.shared.editor.toolbar.EditorToolbar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import com.emberr.presentation.shared.components.KmpBackHandler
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
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.platform.LocalDensity
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.util.export.MarkdownExport
import com.emberr.domain.model.PropertyDateRange
import com.emberr.domain.model.TextAlignment
import com.emberr.domain.repository.EmojiRepository
import com.emberr.domain.util.search.searchFormOf
import com.emberr.domain.util.system.showFeedback
import com.emberr.presentation.shared.components.EmberrDesktopMenu
import com.emberr.presentation.shared.components.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.LocalShowsSubmenuChevron
import com.emberr.presentation.shared.components.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.TopBarIconButton
import com.emberr.presentation.shared.components.topHeaderBarPadding
import com.emberr.presentation.shared.StickyNoteWindowBus
import com.emberr.presentation.shared.SubNoteOpenMode
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.prefs.SyncConstants
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.painter.Painter
import com.emberr.presentation.shared.components.EmberrBlur
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrSearchTextField
import com.emberr.presentation.shared.components.EmberrSlider
import com.emberr.presentation.shared.components.EmberrTextField
import com.emberr.presentation.shared.components.LocalEmberrSheetHeaderSpace
import com.emberr.presentation.shared.components.ReportSheetContentScrolled
import com.emberr.presentation.shared.components.horizontalScrollFromBackAndForwardButtons
import com.emberr.presentation.shared.components.orHighContrastLine
import com.emberr.presentation.shared.editor.hidesEditorToolbarWhileFocused
import com.emberr.presentation.shared.components.emberrBlur
import com.emberr.presentation.shared.editor.selection.BlockStyleBar
import com.emberr.ui.theme.NotePaperTextureBox
import com.emberr.ui.theme.PaperTextureArea
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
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
import emberr.shared.generated.resources.common_close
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
import emberr.shared.generated.resources.note_download_markdown
import emberr.shared.generated.resources.note_download_pdf
import emberr.shared.generated.resources.editor_template_placeholder_hint
import emberr.shared.generated.resources.note_editing_template
import emberr.shared.generated.resources.note_empty_note_placeholder
import emberr.shared.generated.resources.note_export_note
import emberr.shared.generated.resources.note_export_options
import emberr.shared.generated.resources.note_favorite
import emberr.shared.generated.resources.note_hide_word_count
import emberr.shared.generated.resources.note_icon_options
import emberr.shared.generated.resources.note_more_options
import emberr.shared.generated.resources.note_move_to_trash
import emberr.shared.generated.resources.note_no_emojis_found
import emberr.shared.generated.resources.note_note_options
import emberr.shared.generated.resources.note_note_width
import emberr.shared.generated.resources.note_open_as_sticky_note
import emberr.shared.generated.resources.note_options
import emberr.shared.generated.resources.note_remove_cover
import emberr.shared.generated.resources.note_remove_icon
import emberr.shared.generated.resources.note_emoji_group_activities
import emberr.shared.generated.resources.note_emoji_group_animals_nature
import emberr.shared.generated.resources.note_emoji_group_flags
import emberr.shared.generated.resources.note_emoji_group_food_drink
import emberr.shared.generated.resources.note_emoji_group_objects
import emberr.shared.generated.resources.note_emoji_group_people_body
import emberr.shared.generated.resources.note_emoji_group_smileys_emotion
import emberr.shared.generated.resources.note_emoji_group_symbols
import emberr.shared.generated.resources.note_emoji_group_travel_places
import emberr.shared.generated.resources.note_search_emojis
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

enum class MenuLevel { MAIN, EXPORT, ICON, COVER, ALIGNMENT }

private val WordCountPillShape = RoundedCornerShape(20.dp)

private object NoRippleIndicationNodeFactory : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node() {}
    override fun equals(other: Any?) = other === this
    override fun hashCode(): Int = -1
}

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
    isStickyNote: Boolean = false,
    onExportMarkdown: (MarkdownExport) -> Unit = {},
    onExportPdf: (fileName: String, title: String, blocks: List<NoteBlock>) -> Unit = { _, _, _ -> },
    externalHazeState: HazeState? = null,
    topBarContentColor: Color? = null,
    topBarButtonHazeStyle: HazeStyle? = null,
    desktopTopMargin: Dp = 0.dp,
    isSearchActive: Boolean = false,
    hideWordCount: Boolean = false,
    customHeader: (@Composable LazyItemScope.() -> Unit)? = null,
    emptyNotePlaceholder: String = stringResource(Res.string.note_empty_note_placeholder),
    extraBlockSidePadding: Dp = 0.dp,
    viewModel: NoteEditorViewModel = koinViewModel(key = noteId)
) {

    val hazeState = externalHazeState ?: remember { HazeState() }
    val clipboardManager = LocalClipboardManager.current
    val blocks by viewModel.visibleBlocks.collectAsState()
    val noteTitle by viewModel.noteTitle.collectAsState()
    val selectedBlockIds by viewModel.selectedBlockIds.collectAsState()
    val focusRequest by viewModel.focusRequest.collectAsState()
    val selectionRequest by viewModel.selectionRequest.collectAsState()
    val noteIcon by viewModel.noteIcon.collectAsState()
    val isFavorite by viewModel.isFavorite.collectAsState()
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

    LaunchedEffect(noteId) { viewModel.loadNote(noteId) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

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
    LaunchedEffect(isSelectionMode) {
        if (!isSelectionMode) showBlockStyleBar = false
    }

    var showOptionsMenu by remember { mutableStateOf(false) }
    var subNotePanelId by remember { mutableStateOf<String?>(null) }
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
    var noteWidthBeingDragged by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(desktopNoteWidth) { noteWidthBeingDragged = null }
    val shownNoteWidth = noteWidthBeingDragged ?: desktopNoteWidth
    val noteContentMaxWidth =
        if (customHeader == null && isDesktopPlatform && shownNoteWidth < SyncConstants.FULL_DESKTOP_NOTE_WIDTH) shownNoteWidth.dp else Dp.Unspecified
    var showNoteLinkMenu by remember { mutableStateOf(false) }
    var showCanvasLinkMenu by remember { mutableStateOf(false) }
    var showDatabaseLinkMenu by remember { mutableStateOf(false) }
    var eventOptionsTargetBlockId by remember { mutableStateOf<String?>(null) }
    var eventOptionsOccurrenceDate by remember { mutableStateOf<String?>(null) }

    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)

    var isKeyboardOpen by remember { mutableStateOf(false) }
    var isEditorFocused by remember { mutableStateOf(false) }
    var previousImeBottom by remember { mutableIntStateOf(0) }

    LaunchedEffect(isKeyboardOpen) {
        if (isKeyboardOpen) return@LaunchedEffect
        delay(250.milliseconds)
        if (!isKeyboardOpen && mobileMenuState != MobileMenuState.MAIN) {
            onMobileMenuStateChange(MobileMenuState.MAIN)
        }
    }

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

    SelectionModeObserver(isSelectionMode, onSelectionModeChange)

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
        scope.launch { if (!isDesktopPlatform) delay(250.milliseconds); viewModel.updateIcon(null) }
    }
    val handleAddCover: () -> Unit = {
        showOptionsMenu = false
        scope.launch {
            delay((if (!isDesktopPlatform) 250L else 100L).milliseconds)
            withContext(Dispatchers.IO) {
                onPickImage { path -> viewModel.handleCoverImagePicked(path) }
            }
        }
    }
    val handleUploadIcon: () -> Unit = {
        showOptionsMenu = false
        scope.launch {
            delay((if (!isDesktopPlatform) 250L else 100L).milliseconds)
            withContext(Dispatchers.IO) {
                onPickImage { path -> viewModel.handleIconImagePicked(path) }
            }
        }
    }
    val handleRemoveCover: () -> Unit = {
        showOptionsMenu = false
        scope.launch { if (!isDesktopPlatform) delay(250.milliseconds); viewModel.removeCoverImage() }
    }
    val handleMoveToTrash: () -> Unit = {
        showOptionsMenu = false
        scope.launch { if (!isDesktopPlatform) delay(250.milliseconds); viewModel.moveToTrash { onNavigateBack() } }
    }

    val handleCopyPlain: () -> Unit = {
        showOptionsMenu = false
        scope.launch {
            val text = viewModel.generatePlainTextExport()
            clipboardManager.setText(AnnotatedString(text))
            showFeedback(getString(Res.string.note_copied_to_clipboard))
        }
    }

    val handleCopyMarkdown: () -> Unit = {
        showOptionsMenu = false
        scope.launch {
            val md = viewModel.generateMarkdownExport()
            clipboardManager.setText(AnnotatedString(md))
            showFeedback(getString(Res.string.note_copied_as_markdown))
        }
    }

    val handleDownloadMarkdown: () -> Unit = {
        showOptionsMenu = false
        scope.launch {
            val safeTitle = noteTitle.ifBlank { "Untitled_Note" }.replace(Regex("[^a-zA-Z0-9.-]"), "_")
            onExportMarkdown(viewModel.generateMarkdownFileExport(safeTitle))
        }
    }

    val handleDownloadPdf: () -> Unit = {
        showOptionsMenu = false
        scope.launch {
            delay(300.milliseconds)
            val safeTitle = noteTitle.ifBlank { "Untitled_Note" }.replace(Regex("[^a-zA-Z0-9.-]"), "_")
            onExportPdf("$safeTitle.pdf", noteTitle, viewModel.blocksForExport())
        }
    }

    val editorListState = androidx.compose.foundation.lazy.rememberLazyListState()
    var titleTopPx by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var topBarBottomPx by remember { mutableFloatStateOf(0f) }
    val collapseRangePx = with(density) { 32.dp.toPx() }
    var baselineDistancePx by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val isAtScrollTop by remember {
        derivedStateOf {
            editorListState.firstVisibleItemIndex == 0 && editorListState.firstVisibleItemScrollOffset == 0
        }
    }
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
        scope.launch { editorListState.animateScrollToItem(0) }
    }

    val editorActions = remember(viewModel, onOpenFile) {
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
            override fun backspaceLeavesTopOfNote(id: String) = viewModel.backspaceLeavesTopOfNote(id)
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
            override fun onImageFromKeyboard(blockId: String, uriString: String, onImageSaved: () -> Unit) =
                viewModel.pasteImageFromKeyboard(blockId, uriString, onImageSaved)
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
                cellStyles: Map<String, com.emberr.domain.model.TableCellStyle>,
                rowStyles: Map<String, com.emberr.domain.model.TableCellStyle>,
                columnStyles: Map<String, com.emberr.domain.model.TableCellStyle>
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
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                EditorScreen(
                    blocks = blocks,
                    allLinkableNotes = allLinkableNotes,
                    actions = editorActions,
                    focusRequest = focusRequest,
                    selectionRequest = selectionRequest,
                    topBarClearancePx = topBarBottomPx,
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
                            contentMaxWidth = noteContentMaxWidth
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
                    extraBlockSidePadding = extraBlockSidePadding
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
                        .align(Alignment.BottomEnd)
                        .imePadding()
                        .then(if (isDesktopPlatform) Modifier else Modifier.navigationBarsPadding())
                        .padding(
                            bottom = if (isDesktopPlatform) {14.dp} else {if (showToolbar) 60.dp else 15.dp},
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
                    title = shownNoteTitle(noteTitle),
                    titleVisibility = if (isEditingTemplate) 0f else titleCollapseProgress,
                    titleColor = topBarContentColor ?: MaterialTheme.colorScheme.onSurface,
                    onTitleClick = onCollapsedTitleClick,
                    topEdgeFadeAlpha = topEdgeFadeAlpha,
                    hazeState = hazeState,
                    hazeStyle = topBarButtonHazeStyle ?: EmberrBlur.Regular,
                    contentPadding = topHeaderBarPadding(
                        top = desktopTopMargin + if (isDesktopPlatform) 20.dp else 10.dp,
                        horizontal = NoteTopBarSidePadding
                    ),
                    showBackButton = showBackButton,
                    reserveBackButtonSpace = false,
                    backTooltip = stringResource(Res.string.common_back),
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
                        Box {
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
                                        hasIcon = noteIcon != null,
                                        noteIcon = noteIcon,
                                        hasCover = coverImagePath != null,
                                        showWordCount = showWordCount,
                                        blockAlignment = blockAlignment,
                                        onDismiss = { showOptionsMenu = false },
                                        onToggleFavorite = handleToggleFavorite,
                                        onRemoveIcon = handleRemoveIcon,
                                        onPackIconPicked = viewModel::updateIcon,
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
                                            noteWidthBeingDragged?.let(settingsManager::saveDesktopNoteWidth)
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
                    BlockStyleBar(
                        isVisible = isSelectionMode && showBlockStyleBar,
                        onChangeBlockType = { viewModel.changeBlockTypeForSelectedBlocks(it) },
                        onToggleFormat = { viewModel.toggleFormatForSelectedBlocks(it) },
                        onAdjustIndentation = { viewModel.adjustIndentationForSelectedBlocks(it) },
                        onSetAlignment = { viewModel.setSelectedBlocksAlignment(it) },
                        hazeState = hazeState
                    )
                    BlockSelectionPill(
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
                        onTogglePin = { viewModel.togglePinSelectedBlocks() },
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

                if (!isDesktopPlatform) {
                    NoteOptionsBottomSheet(
                        expanded = showOptionsMenu,
                        isFavorite = isFavorite,
                        noteIcon = noteIcon,
                        hasCover = coverImagePath != null,
                        showWordCount = showWordCount,
                        blockAlignment = blockAlignment,
                        onDismiss = { showOptionsMenu = false },
                        onToggleFavorite = handleToggleFavorite,
                        onRemoveIcon = handleRemoveIcon,
                        onPackIconPicked = viewModel::updateIcon,
                        onUploadIcon = handleUploadIcon,
                        isEditingTemplate = isEditingTemplate,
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
                        onDownloadMarkdown = handleDownloadMarkdown,
                        onDownloadPdf = handleDownloadPdf
                    )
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
                        onPackIconPicked = viewModel::updateIcon,
                        onEmojiPicked = viewModel::updateIcon,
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
private val MenuIconSlotSize = 20.dp
internal val SquareFrameMenuIconSize = 18.dp
private val PhoneEmojiSearchBarSpace = 78.dp
private val EmojiPickerSheetHeight = 450.dp
private val PhoneEmojiPickerSidePadding = 20.dp

// Note header — cover image, icon, title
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
    contentMaxWidth: Dp = Dp.Unspecified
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
                            Column(modifier = Modifier.width(400.dp).padding(vertical = 4.dp)) {
                                DesktopIconPanel(
                                    currentIcon = noteIcon,
                                    onPackIconPicked = { savedIcon -> onDismissIconOptions(); onIconChange(savedIcon) },
                                    onEmojiPicked = { emoji -> onDismissIconOptions(); onIconChange(emoji) },
                                    onUploadClick = { onDismissIconOptions(); onUploadIcon() },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                                if (noteIcon != null) {
                                    DesktopMenuItem(painterResource(Res.drawable.trash), stringResource(Res.string.note_remove_icon), isDestructive = true) {
                                        onDismissIconOptions()
                                        onIconChange(null)
                                    }
                                }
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

// CategorizedEmojiPicker
@Composable
fun EmojiPickerSheetContent(onEmojiSelected: (String) -> Unit) {
    val density = LocalDensity.current
    val keyboardHeightNow = WindowInsets.ime.getBottom(density)
    val fullKeyboardHeight = fullKeyboardHeightPx()
    val sheetHeaderHeight = LocalEmberrSheetHeaderSpace.current?.height ?: 0.dp
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val pickerHeight = with(density) {
            heightWhileKeyboardMoves(EmojiPickerSheetHeight + sheetHeaderHeight, maxHeight, keyboardHeightNow.toDp(), fullKeyboardHeight.toDp())
        }
        Box(modifier = Modifier.fillMaxWidth().height(pickerHeight).navigationBarsPadding()) {
            CategorizedEmojiPicker(onEmojiSelected = onEmojiSelected, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun CategorizedEmojiPicker(
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val emojiNamesFile = remember { EmojiRepository.emojiNamesFileFor(Locale.current.language, Locale.current.region) }
    LaunchedEffect(emojiNamesFile) {
        EmojiRepository.loadIfNeeded(emojiNamesFile)
    }

    if (!EmojiRepository.isLoaded) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        return
    }

    val categoryNames = EmojiRepository.categories
    val flatEmojiList = EmojiRepository.flatList
    val categoryEmojiLists = EmojiRepository.categoryEmojiLists
    val translatedEmojiNames = EmojiRepository.translatedNames

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(searchQuery, translatedEmojiNames) {
        if (searchQuery.isBlank()) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        delay(200.milliseconds)
        val q = searchFormOf(searchQuery)
        searchResults = withContext(Dispatchers.Default) {
            flatEmojiList.mapNotNullTo(ArrayList(32)) { (emoji, keywords) ->
                emoji.takeIf { keywords.contains(q) || translatedEmojiNames[emoji]?.contains(q) == true }
            }
        }
    }

    val pagerState = rememberPagerState(pageCount = { categoryNames.size })
    val coroutineScope = rememberCoroutineScope()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val onTabClick: (Int) -> Unit = remember(pagerState, coroutineScope) {
        { index -> coroutineScope.launch { pagerState.animateScrollToPage(index) } }
    }

    val focusManager = LocalFocusManager.current
    val emojiGridHazeState = remember { HazeState() }
    val tabRowState = rememberLazyListState()
    val density = LocalDensity.current
    var pillRowHeightPx by remember { mutableIntStateOf(0) }
    val gridBottomPadding = navBarPadding + if (isDesktopPlatform) 16.dp else PhoneEmojiSearchBarSpace
    val pillRowHeight = with(density) { pillRowHeightPx.toDp() }
    val sidePadding = if (isDesktopPlatform) 0.dp else PhoneEmojiPickerSidePadding
    val sheetHeaderHeight = LocalEmberrSheetHeaderSpace.current?.height ?: 0.dp
    val categoryGridPadding = if (isDesktopPlatform) {
        PaddingValues(top = pillRowHeight + 12.dp, bottom = gridBottomPadding)
    } else {
        PaddingValues(start = sidePadding, top = sheetHeaderHeight + 12.dp, end = sidePadding, bottom = gridBottomPadding + pillRowHeight + 8.dp)
    }
    val searchGridState = rememberLazyGridState()
    val categoryGridStates = categoryNames.map { rememberLazyGridState() }
    ReportSheetContentScrolled(if (searchQuery.isNotEmpty()) searchGridState else categoryGridStates[pagerState.currentPage])

    LaunchedEffect(pagerState.currentPage) {
        tabRowState.animateScrollToItem((pagerState.currentPage - 1).coerceAtLeast(0))
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isDesktopPlatform) {
                EmberrTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = stringResource(Res.string.note_search_emojis),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
            }

            if (searchQuery.isNotEmpty()) {
                if (searchResults.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(top = sheetHeaderHeight), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(Res.string.note_no_emojis_found),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 44.dp),
                        state = searchGridState,
                        modifier = Modifier.fillMaxSize().hazeSource(emojiGridHazeState),
                        contentPadding = PaddingValues(
                            start = sidePadding,
                            top = sheetHeaderHeight + 8.dp,
                            end = sidePadding,
                            bottom = gridBottomPadding
                        ),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(
                            items = searchResults,
                            key = { it },
                            contentType = { "emoji_item" }
                        ) { emoji ->
                            EmojiGridItem(emoji = emoji, onClick = { onEmojiSelected(emoji) })
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 0,
                        modifier = Modifier.fillMaxSize().hazeSource(emojiGridHazeState)
                    ) { page ->
                        val activeEmojis = categoryEmojiLists[page]

                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 44.dp),
                            state = categoryGridStates[page],
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = categoryGridPadding,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(
                                items = activeEmojis,
                                key = { it },
                                contentType = { "emoji_item" }
                            ) { emoji ->
                                EmojiGridItem(emoji = emoji, onClick = { onEmojiSelected(emoji) })
                            }
                        }
                    }

                    LazyRow(
                        state = tabRowState,
                        contentPadding = PaddingValues(horizontal = sidePadding),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .align(if (isDesktopPlatform) Alignment.TopCenter else Alignment.BottomCenter)
                            .padding(bottom = if (isDesktopPlatform) 0.dp else PhoneEmojiSearchBarSpace)
                            .fillMaxWidth()
                            .horizontalScrollFromBackAndForwardButtons(tabRowState)
                            .onSizeChanged { size -> pillRowHeightPx = size.height }
                    ) {
                        itemsIndexed(categoryNames) { index, title ->
                            EmojiCategoryPill(
                                label = emojiGroupLabel(title),
                                isSelected = pagerState.currentPage == index,
                                hazeState = emojiGridHazeState,
                                onClick = { onTabClick(index) }
                            )
                        }
                    }
                }
            }
        }

        if (!isDesktopPlatform) {
            EmberrSearchTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = stringResource(Res.string.note_search_emojis),
                hazeState = emojiGridHazeState,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onSubmit = { focusManager.clearFocus() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = sidePadding, vertical = 14.dp)
                    .hidesEditorToolbarWhileFocused()
            )
        }
    }
}

@Composable
private fun emojiGroupLabel(groupName: String): String = when (groupName) {
    "Smileys & Emotion" -> stringResource(Res.string.note_emoji_group_smileys_emotion)
    "People & Body" -> stringResource(Res.string.note_emoji_group_people_body)
    "Animals & Nature" -> stringResource(Res.string.note_emoji_group_animals_nature)
    "Food & Drink" -> stringResource(Res.string.note_emoji_group_food_drink)
    "Travel & Places" -> stringResource(Res.string.note_emoji_group_travel_places)
    "Activities" -> stringResource(Res.string.note_emoji_group_activities)
    "Objects" -> stringResource(Res.string.note_emoji_group_objects)
    "Symbols" -> stringResource(Res.string.note_emoji_group_symbols)
    "Flags" -> stringResource(Res.string.note_emoji_group_flags)
    else -> groupName
}

@Composable
private fun EmojiCategoryPill(label: String, isSelected: Boolean, hazeState: HazeState, onClick: () -> Unit) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "EmojiCategoryPillBackground"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        label = "EmojiCategoryPillContent"
    )
    val borderColor = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
            .background(backgroundColor)
            .border(width = 0.5.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun EmojiGridItem(emoji: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = emoji,
            fontSize = 28.sp,
            textAlign = TextAlign.Center
        )
    }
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
@Composable
fun NoteOptionsDesktopMenu(
    isFavorite: Boolean,
    hasIcon: Boolean,
    noteIcon: String?,
    hasCover: Boolean,
    showWordCount: Boolean,
    blockAlignment: TextAlignment?,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRemoveIcon: () -> Unit,
    onPackIconPicked: (savedIcon: String) -> Unit,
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
    Column(modifier = Modifier.width(240.dp).padding(vertical = 4.dp)) {
        DesktopSubmenuItem(painterResource(Res.drawable.ghost_smile), stringResource(Res.string.note_icon_options), menuWidth = 400.dp) {
            DesktopIconPanel(
                currentIcon = noteIcon,
                onPackIconPicked = { savedIcon -> onDismiss(); onPackIconPicked(savedIcon) },
                onEmojiPicked = { emoji -> onDismiss(); onPackIconPicked(emoji) },
                onUploadClick = { onDismiss(); onUploadIcon() },
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            if (hasIcon) {
                DesktopMenuItem(painterResource(Res.drawable.trash), stringResource(Res.string.note_remove_icon), isDestructive = true) {
                    onDismiss()
                    onRemoveIcon()
                }
            }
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
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
            DesktopMenuItem(painterResource(Res.drawable.image), stringResource(Res.string.note_upload_cover)) { onDismiss(); onAddCover() }
            if (hasCover) {
                DesktopMenuItem(painterResource(Res.drawable.trash), stringResource(Res.string.note_remove_cover), isDestructive = true) { onDismiss(); onRemoveCover() }
            }
        }

        OptionsGroupDivider(modifier = Modifier.padding(horizontal = 16.dp))

        val wordCountText =
            if (showWordCount) stringResource(Res.string.note_hide_word_count) else stringResource(Res.string.note_show_word_count)
        DesktopMenuItem(
            Icons.Default.FormatSize,
            wordCountText
        ) { onToggleWordCount() }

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
            OptionsGroupDivider(modifier = Modifier.padding(horizontal = 16.dp))
        }

        val favIcon =
            painterResource(if (isFavorite) Res.drawable.star else Res.drawable.star_outline)
        val favText =
            if (isFavorite) stringResource(Res.string.note_unfavorite) else stringResource(Res.string.note_favorite)

        if (!isEditingTemplate) {
        DesktopMenuItem(favIcon, favText) { onToggleFavorite() }}

        if (showStickyNoteOption) {
            DesktopMenuItem(
                painterResource(Res.drawable.square_arrow_out_up_right),
                stringResource(Res.string.note_open_as_sticky_note),
                iconSize = SquareFrameMenuIconSize
            ) { onOpenAsStickyNote() }
        }

        if (!isEditingTemplate) {
            DesktopSubmenuItem(painterResource(Res.drawable.share), stringResource(Res.string.note_export_note), iconSize = SquareFrameMenuIconSize) {
                DesktopMenuItem(painterResource(Res.drawable.copy), stringResource(Res.string.note_copy_text)) { onDismiss(); onCopyPlain() }
                DesktopMenuItem(painterResource(Res.drawable.code), stringResource(Res.string.note_copy_as_markdown)) { onDismiss(); onCopyMarkdown() }
                DesktopMenuItem(painterResource(Res.drawable.file_code_corner), stringResource(Res.string.note_download_markdown)) { onDismiss(); onDownloadMarkdown() }
                DesktopMenuItem(painterResource(Res.drawable.file_pdf), stringResource(Res.string.note_download_pdf)) { onDismiss(); onDownloadPdf() }
            }

            OptionsGroupDivider(modifier = Modifier.padding(horizontal = 16.dp))

            DesktopMenuItem(
                painterResource(Res.drawable.trash),
                stringResource(Res.string.note_move_to_trash),
                isDestructive = true
            ) {
                onDismiss(); onMoveToTrash()
            }
        }
    }
}

@Composable
private fun DesktopSubmenuItem(
    icon: Painter,
    text: String,
    menuWidth: Dp = 240.dp,
    iconSize: Dp = MenuIconSlotSize,
    content: @Composable ColumnScope.() -> Unit
) {
    EmberrDesktopSubmenu(
        menuWidthEstimate = menuWidth,
        anchor = { openSubmenu, _ -> DesktopMenuItem(icon, text, iconSize = iconSize, onClick = openSubmenu) }
    ) { isOpen, closeSubmenu ->
        EmberrDesktopMenu(
            expanded = isOpen,
            onDismissRequest = closeSubmenu,
            modifier = Modifier.width(menuWidth)
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp), content = content)
        }
    }
}

@Composable
internal fun DesktopMenuItem(
    icon: Painter,
    text: String,
    isDestructive: Boolean = false,
    iconSize: Dp = MenuIconSlotSize,
    onClick: () -> Unit
) {
    val textColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val iconColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(MenuIconSlotSize).padding((MenuIconSlotSize - iconSize) / 2)
        )
        Spacer(modifier = Modifier.width(12.dp))
        val showsSubmenuChevron = LocalShowsSubmenuChevron.current
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor,
            modifier = if (showsSubmenuChevron) Modifier.weight(1f) else Modifier
        )
        if (showsSubmenuChevron) {
            Icon(
                painter = painterResource(Res.drawable.chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun DesktopMenuItem(
    icon: ImageVector,
    text: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val textColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val iconColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor
        )
    }
}

@Composable
private fun OptionsGroupDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(vertical = 4.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
    )
}

private const val NARROWEST_NOTE_WIDTH = 600f

@Composable
private fun NoteWidthSlider(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteOptionsBottomSheet(
    expanded: Boolean,
    isFavorite: Boolean,
    noteIcon: String?,
    hasCover: Boolean,
    showWordCount: Boolean,
    blockAlignment: TextAlignment?,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRemoveIcon: () -> Unit,
    onPackIconPicked: (savedIcon: String) -> Unit,
    onUploadIcon: () -> Unit,
    onAddCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onPrebuiltCoverPicked: (resourcePath: String) -> Unit,
    coverLinkFetch: ImageLinkFetch?,
    onCoverLinkSubmitted: (address: String) -> Unit,
    onToggleWordCount: () -> Unit,
    onSetAlignment: (TextAlignment) -> Unit,
    onMoveToTrash: () -> Unit,
    onCopyPlain: () -> Unit = {},
    onCopyMarkdown: () -> Unit = {},
    isEditingTemplate: Boolean = false,
    onDownloadMarkdown: () -> Unit = {},
    onDownloadPdf: () -> Unit = {}
) {
    var currentMenu by remember { mutableStateOf(MenuLevel.MAIN) }

    // Reset back to MAIN once everything is fully closed
    LaunchedEffect(expanded) {
        if (!expanded) {
            delay(300.milliseconds)
            currentMenu = MenuLevel.MAIN
        }
    }

    // --- Main options sheet (always the base layer while `expanded`) ---
    EmberrBottomSheet(
        expanded = expanded,
        onDismiss = onDismiss,
        title = stringResource(Res.string.note_note_options),
    ) { closeAnd ->
      CompositionLocalProvider(
        LocalIndication provides NoRippleIndicationNodeFactory,
        LocalRippleConfiguration provides null
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            BottomSheetOptionItem(
                painterResource(Res.drawable.ghost_smile),
                stringResource(Res.string.note_icon_options)
            ) { currentMenu = MenuLevel.ICON }

            BottomSheetOptionItem(
                painterResource(Res.drawable.image),
                stringResource(Res.string.note_cover_options)
            ) { currentMenu = MenuLevel.COVER }

            OptionsGroupDivider()

            val wordCountText = if (showWordCount) stringResource(Res.string.note_hide_word_count) else stringResource(Res.string.note_show_word_count)
            BottomSheetOptionItem(Icons.Default.FormatSize, wordCountText) {
                onToggleWordCount()
            }

            BottomSheetOptionItem(
                painterResource(Res.drawable.textalign_left2),
                stringResource(Res.string.note_alignment)
            ) { currentMenu = MenuLevel.ALIGNMENT }

            if (!isEditingTemplate) {
                OptionsGroupDivider()
                val favIcon = painterResource(if (isFavorite) Res.drawable.star else Res.drawable.star_outline)
                val favText = if (isFavorite) stringResource(Res.string.note_unfavorite) else stringResource(Res.string.note_favorite)
                BottomSheetOptionItem(favIcon, favText) { onToggleFavorite() }
                BottomSheetOptionItem(
                    painterResource(Res.drawable.share),
                    stringResource(Res.string.note_export_note),
                    iconSize = SquareFrameMenuIconSize
                ) { currentMenu = MenuLevel.EXPORT }
            }

            OptionsGroupDivider()

            BottomSheetOptionItem(
                painterResource(Res.drawable.trash),
                stringResource(Res.string.note_move_to_trash),
                isDestructive = true
            ) { closeAnd { onMoveToTrash() } }

            EmberrButtonPrimary(
                text = stringResource(Res.string.common_close),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        }
      }
    }

    // --- Export sub-sheet, stacked on top ---
    EmberrBottomSheet(
        expanded = currentMenu == MenuLevel.EXPORT,
        onDismiss = { currentMenu = MenuLevel.MAIN },
        title = stringResource(Res.string.note_export_options),
    ) { closeAnd ->
      CompositionLocalProvider(
        LocalIndication provides NoRippleIndicationNodeFactory,
        LocalRippleConfiguration provides null
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            BottomSheetOptionItem(painterResource(Res.drawable.copy), stringResource(Res.string.note_copy_text)) {
                closeAnd { onCopyPlain(); onDismiss() }
            }
            BottomSheetOptionItem(painterResource(Res.drawable.code), stringResource(Res.string.note_copy_as_markdown)) {
                closeAnd { onCopyMarkdown(); onDismiss() }
            }
            BottomSheetOptionItem(painterResource(Res.drawable.file_code_corner), stringResource(Res.string.note_download_markdown)) {
                closeAnd { onDownloadMarkdown(); onDismiss() }
            }
            BottomSheetOptionItem(painterResource(Res.drawable.file_pdf), stringResource(Res.string.note_download_pdf)) {
                closeAnd { onDownloadPdf(); onDismiss() }
            }

            EmberrButtonPrimary(
                text = stringResource(Res.string.common_close),
                onClick = { currentMenu = MenuLevel.MAIN },
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 12.dp, horizontal = 20.dp)
            )
        }
      }
    }

    EmberrBottomSheet(
        expanded = currentMenu == MenuLevel.ALIGNMENT,
        onDismiss = { currentMenu = MenuLevel.MAIN },
        title = stringResource(Res.string.note_alignment),
    ) { _ ->
      CompositionLocalProvider(
        LocalIndication provides NoRippleIndicationNodeFactory,
        LocalRippleConfiguration provides null
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            ALIGNMENT_OPTIONS.forEach { option ->
                val isSelected = option.alignment == blockAlignment
                EmberrBottomSheetOption(
                    label = stringResource(option.label),
                    isSelected = isSelected,
                    icon = { AlignmentOptionIcon(option, isSelected) },
                    outerHorizontalPadding = 0.dp,
                    onClick = { onSetAlignment(option.alignment) }
                )
            }

            EmberrButtonPrimary(
                text = stringResource(Res.string.common_close),
                onClick = { currentMenu = MenuLevel.MAIN },
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        }
      }
    }

    // --- Icon sub-sheet, stacked on top ---
    PhoneIconOptionsSheet(
        expanded = currentMenu == MenuLevel.ICON,
        onDismiss = { currentMenu = MenuLevel.MAIN },
        noteIcon = noteIcon,
        onPackIconPicked = { savedIcon -> onPackIconPicked(savedIcon); onDismiss() },
        onEmojiPicked = { emoji -> onPackIconPicked(emoji); onDismiss() },
        onUploadClick = { onUploadIcon(); onDismiss() },
        onRemoveIcon = { onRemoveIcon(); onDismiss() }
    )

    // --- Cover sub-sheet, stacked on top ---
    EmberrBottomSheet(
        expanded = currentMenu == MenuLevel.COVER,
        onDismiss = { currentMenu = MenuLevel.MAIN },
        title = stringResource(Res.string.note_cover_options),
        headerAction = if (hasCover) {
            EmberrBottomSheetAction(
                icon = painterResource(Res.drawable.trash),
                contentDescription = stringResource(Res.string.note_remove_cover),
                tint = MaterialTheme.colorScheme.error,
                tooltip = stringResource(Res.string.note_remove_cover),
                closesSheet = true,
                onClick = { onRemoveCover(); onDismiss() }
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
            onCoverLinkApplied = { closeAnd { onDismiss() } },
            onPrebuiltCoverPicked = { resourcePath -> closeAnd { onPrebuiltCoverPicked(resourcePath); onDismiss() } },
            onUploadCover = { closeAnd { onAddCover(); onDismiss() } }
        )
      }
    }
}

@Composable
private fun PhoneIconOptionsSheet(
    expanded: Boolean,
    onDismiss: () -> Unit,
    noteIcon: String?,
    onPackIconPicked: (savedIcon: String) -> Unit,
    onEmojiPicked: (emoji: String) -> Unit,
    onUploadClick: () -> Unit,
    onRemoveIcon: () -> Unit
) {
    var showsEmojiSheet by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (!expanded) showsEmojiSheet = false
    }

    EmberrBottomSheet(
        expanded = expanded,
        onDismiss = onDismiss,
        title = stringResource(Res.string.note_icon_options),
        headerAction = if (noteIcon != null) {
            EmberrBottomSheetAction(
                icon = painterResource(Res.drawable.trash),
                contentDescription = stringResource(Res.string.note_remove_icon),
                tint = MaterialTheme.colorScheme.error,
                tooltip = stringResource(Res.string.note_remove_icon),
                closesSheet = true,
                onClick = onRemoveIcon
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
        PhoneIconSheetBody(
            currentIcon = noteIcon,
            onPackIconPicked = { savedIcon -> closeAnd { onPackIconPicked(savedIcon) } },
            onEmojiClick = { showsEmojiSheet = true },
            onUploadClick = { closeAnd(onUploadClick) }
        )
      }
    }

    EmberrBottomSheet(
        expanded = expanded && showsEmojiSheet,
        onDismiss = { showsEmojiSheet = false },
        title = stringResource(Res.string.note_choose_icon),
        contentHorizontalPadding = 0.dp,
        scrollsContent = false
    ) { _ ->
      CompositionLocalProvider(
        LocalIndication provides NoRippleIndicationNodeFactory,
        LocalRippleConfiguration provides null
      ) {
        EmojiPickerSheetContent(
            onEmojiSelected = { emoji ->
                showsEmojiSheet = false
                onDismiss()
                onEmojiPicked(emoji)
            }
        )
      }
    }
}

@Composable
private fun BottomSheetOptionItem(
    icon: ImageVector,
    text: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val textColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val iconColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor
        )
    }
}

@Composable
internal fun BottomSheetOptionItem(
    icon: Painter,
    text: String,
    isDestructive: Boolean = false,
    iconSize: Dp = MenuIconSlotSize,
    onClick: () -> Unit
) {
    val textColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val iconColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(MenuIconSlotSize).padding((MenuIconSlotSize - iconSize) / 2)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor
        )
    }
}