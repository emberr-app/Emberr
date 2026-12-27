// The home screen's notes and folders, with its note cards, sort menu, new-note menus and templates menus.
package com.emberr.presentation.home

import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.emberr.presentation.shared.components.visuals.SectionToggleChevron
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.domain.move.NoteDestinationChoices
import com.emberr.domain.move.currentPlaceOf
import com.emberr.presentation.shared.components.text.PhrasePart
import com.emberr.presentation.shared.move.NoteMoveOptions
import com.emberr.presentation.shared.move.NoteMovePicker
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.text.phraseParts
import com.emberr.presentation.shared.components.text.shownFolderName
import com.emberr.presentation.shared.components.text.rememberNoteTitleNames
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.components.text.shownSpaceName
import com.emberr.presentation.shared.icons.NoteIconView
import com.emberr.presentation.shared.rememberStableStatusBarsPadding
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import com.emberr.presentation.shared.editor.blockViews.media.AnimatedGifLayer
import com.emberr.presentation.shared.editor.text.mentionsShownAsTitles
import com.emberr.presentation.shared.cover.coverAlignmentFor
import com.emberr.presentation.shared.cover.rememberSavedCoverPosition
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.emberr.data.local.prefs.SyncConstants
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.model.NoteContent
import com.emberr.domain.util.eventbus.WidgetComposeRequest
import com.emberr.domain.util.eventbus.WidgetComposeRequestBus
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.home.overview.OverviewSection
import com.emberr.presentation.home.upload.UploadQuestionDialog
import com.emberr.presentation.home.upload.rememberNoteUpload
import com.emberr.presentation.shared.UserSettings
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.controls.EmberrSelectionPill
import com.emberr.presentation.shared.components.controls.SelectionPillAction
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrSearchSheetBody
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuRowInnerPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuRowOuterPadding
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.visuals.EmberrPillShadowAmbientColor
import com.emberr.presentation.shared.components.visuals.EmberrPillShadowSpotColor
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.sheets.NameBottomSheet
import com.emberr.presentation.shared.components.layout.MobileCardsTopPadding
import com.emberr.presentation.shared.components.layout.MobileStartTitleExtraPadding
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.input.noRippleClickable
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.menus.desktopMenuTextPadding
import com.emberr.presentation.shared.canvas.CanvasPreview
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.TopHeaderTitlePlacement
import com.emberr.presentation.shared.components.buttons.TopBarIconButtonGroup
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.presentation.shared.components.buttons.TopBarIconButtonItem
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.home_empty_space_note_or_folder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import org.koin.compose.koinInject
import emberr.shared.generated.resources.inbox
import emberr.shared.generated.resources.inbox_title
import org.koin.compose.viewmodel.koinViewModel
import com.emberr.presentation.inbox.InboxDot
import com.emberr.presentation.inbox.InboxViewModel
import com.emberr.presentation.inbox.openInboxDescription
import com.emberr.presentation.inbox.syncDotColor
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.space.SpaceOptionsSheets
import com.emberr.presentation.shared.components.visuals.highContrastBorder
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.list_sort_descending
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.pen_square
import emberr.shared.generated.resources.star
import emberr.shared.generated.resources.forward2
import emberr.shared.generated.resources.folder_plus
import emberr.shared.generated.resources.group
import emberr.shared.generated.resources.template
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.upload2
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import com.emberr.presentation.home.overview.label
import emberr.shared.generated.resources.common_create
import emberr.shared.generated.resources.home_breadcrumb_home
import emberr.shared.generated.resources.home_calendar
import emberr.shared.generated.resources.home_canvas
import emberr.shared.generated.resources.home_cover
import emberr.shared.generated.resources.home_delete_template
import emberr.shared.generated.resources.home_edit_template
import emberr.shared.generated.resources.home_empty_note
import emberr.shared.generated.resources.home_empty_space_a_folder
import emberr.shared.generated.resources.home_empty_space_a_new_note
import emberr.shared.generated.resources.home_empty_space_start_with
import emberr.shared.generated.resources.home_duplicate
import emberr.shared.generated.resources.home_favorite
import emberr.shared.generated.resources.home_favorites
import emberr.shared.generated.resources.home_folder_name_placeholder
import emberr.shared.generated.resources.home_in_parent
import emberr.shared.generated.resources.home_more_settings
import emberr.shared.generated.resources.components_move_to_option
import emberr.shared.generated.resources.home_move_to_trash
import emberr.shared.generated.resources.home_nesting_inside_folder
import emberr.shared.generated.resources.home_new_folder
import emberr.shared.generated.resources.home_new_folder_tooltip
import emberr.shared.generated.resources.home_new_note
import emberr.shared.generated.resources.home_new_note_tooltip
import emberr.shared.generated.resources.home_new_subfolder
import emberr.shared.generated.resources.home_new_template
import emberr.shared.generated.resources.home_no_templates_match
import emberr.shared.generated.resources.home_no_templates_yet
import emberr.shared.generated.resources.home_note
import emberr.shared.generated.resources.home_notes
import emberr.shared.generated.resources.home_open_calendar
import emberr.shared.generated.resources.home_organize_your_notes
import emberr.shared.generated.resources.home_overview_attached
import emberr.shared.generated.resources.home_overview_saved
import emberr.shared.generated.resources.home_overview_tasks_left
import emberr.shared.generated.resources.home_recents
import emberr.shared.generated.resources.home_rename
import emberr.shared.generated.resources.home_search_templates
import emberr.shared.generated.resources.home_search_templates_placeholder
import emberr.shared.generated.resources.home_selected
import emberr.shared.generated.resources.home_settings
import emberr.shared.generated.resources.home_sort
import emberr.shared.generated.resources.home_sort_ascending
import emberr.shared.generated.resources.home_sort_date_created
import emberr.shared.generated.resources.home_sort_descending
import emberr.shared.generated.resources.home_sort_last_edited
import emberr.shared.generated.resources.home_sort_manual
import emberr.shared.generated.resources.home_sort_name
import emberr.shared.generated.resources.home_sort_notes
import emberr.shared.generated.resources.home_sort_type
import emberr.shared.generated.resources.home_switch_space
import emberr.shared.generated.resources.home_templates
import emberr.shared.generated.resources.home_templates_subtitle
import emberr.shared.generated.resources.home_toggle_favorites
import emberr.shared.generated.resources.home_toggle_notes
import emberr.shared.generated.resources.home_toggle_recents
import emberr.shared.generated.resources.home_toggle_sidebar
import emberr.shared.generated.resources.home_upload
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val HORIZONTAL_PADDING = 16.dp
private val SECTION_HEADER_START_PADDING = HORIZONTAL_PADDING + 4.dp
private val DefaultCornerShape = RoundedCornerShape(12.dp)
private val TemplatesSheetSidePadding = 20.dp
private val PhoneTemplateRowOuterPadding = PaddingValues(vertical = 2.dp)
private val PhoneTemplateRowInnerPadding = PaddingValues(vertical = 12.dp)
private val DesktopSortMenuWidth = 200.dp

/** Shows a section header's chevron, turning from down when open to right when closed. */
@Composable
private fun SectionToggleIcon(isExpanded: Boolean, contentDescription: String) {
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "sectionToggleRotation"
    )
    SectionToggleChevron(
        rotation = { rotation },
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.cardGestures(
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
): Modifier = if (!enabled) this else this.combinedClickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onClick = onClick,
    onLongClick = onLongClick
)

private fun Modifier.borderWithoutBottom(width: Dp, color: Color, cornerRadius: Dp): Modifier =
    drawWithContent {
        drawContent()
        val strokeWidth = width.toPx()
        val halfStroke = strokeWidth / 2f
        val arcDiameter = (cornerRadius.toPx() - halfStroke) * 2f
        val right = size.width - halfStroke
        val outline = Path().apply {
            moveTo(halfStroke, size.height)
            arcTo(Rect(halfStroke, halfStroke, halfStroke + arcDiameter, halfStroke + arcDiameter), 180f, 90f, false)
            arcTo(Rect(right - arcDiameter, halfStroke, right, halfStroke + arcDiameter), 270f, 90f, false)
            lineTo(right, size.height)
        }
        drawPath(outline, color, style = Stroke(width = strokeWidth))
    }

/** The home screen: notes and folders with sorting, selection, and the new note, folder and template menus. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = koinViewModel(),
    gridState: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    onSelectionModeChange: (Boolean) -> Unit = {},
    onNavigateToEditor: (String) -> Unit,
    onNavigateToCalendar: () -> Unit = {},
    onNavigateToInbox: () -> Unit = {},
    onNavigateToReminders: () -> Unit,
    onNavigateToBookmarks: () -> Unit,
    onNavigateToImages: () -> Unit,
    bottomContentPadding: Dp = 0.dp,
    onNavigateToPeople: () -> Unit,
    onNavigateToProperties: () -> Unit,
    onNavigateToTrash: () -> Unit,
    onNavigateToDocuments: () -> Unit,
    onToggleSidebar: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    spaceViewModel: com.emberr.presentation.space.SpaceViewModel = koinViewModel(),
    inboxViewModel: InboxViewModel = koinViewModel(),
) {
    val hazeState = remember { HazeState() }

    var showUserSettingsMenu by remember { mutableStateOf(false) }
    val userSettingsMenuAnchor = rememberMobileMenuAnchor()
    var showSpaceOptions by remember { mutableStateOf(false) }
    val spaceMenuAnchor = rememberMobileMenuAnchor()

    val spaces by spaceViewModel.spaces.collectAsState()
    val activeSpaceId by spaceViewModel.activeSpaceId.collectAsState()
    val activeSpace = spaces.firstOrNull { it.spaceId == activeSpaceId }

    val isLoading by viewModel.isLoading.collectAsState()
    val foldersByParent by viewModel.foldersByParent.collectAsState()
    val notesByFolder by viewModel.notesByFolder.collectAsState()
    val expandedFolderIds by viewModel.expandedFolderIds.collectAsState()
    val recentNotes by viewModel.recentNotes.collectAsState()
    val selectedNoteIds by viewModel.selectedNoteIds.collectAsState()
    val selectedFolderIds by viewModel.selectedFolderIds.collectAsState()
    val favoriteNotes by viewModel.favoriteNotes.collectAsState()
    val noteTitlesInEverySpace by viewModel.noteTitlesInEverySpace.collectAsState()
    val moveDestinations by viewModel.moveDestinations.collectAsState()
    val otherSpaceDestinations by viewModel.otherSpaceDestinations.collectAsState()

    val noteCountsByFolder by viewModel.noteCountsByFolder.collectAsState()

    val remindersCount by viewModel.remindersCount.collectAsState()
    val bookmarksCount by viewModel.bookmarksCount.collectAsState()
    val imagesCount by viewModel.imagesCount.collectAsState()
    val documentsCount by viewModel.documentsCount.collectAsState()
    val visibleOverviewSections by viewModel.visibleOverviewSections.collectAsState()

    val currentSortType by viewModel.sortType.collectAsState()
    val currentSortOrder by viewModel.sortOrder.collectAsState()

    val hasLoadedHomeLists by viewModel.hasLoadedHomeLists.collectAsState()
    var areRowAnimationsEnabled by remember { mutableStateOf(hasLoadedHomeLists) }
    // Turns row animations on one frame after the lists have loaded, so the first rows appear without them
    LaunchedEffect(hasLoadedHomeLists) {
        if (!hasLoadedHomeLists || areRowAnimationsEnabled) return@LaunchedEffect
        withFrameNanos { }
        areRowAnimationsEnabled = true
    }
    val rowFadeInSpec = if (areRowAnimationsEnabled) TreeRowFadeInSpec else null
    val rowFadeOutSpec = if (areRowAnimationsEnabled) TreeRowFadeOutSpec else null
    val rowPlacementSpec = if (areRowAnimationsEnabled) TreeRowPlacementSpec else null

    val treeRows: List<HomeItem> = remember(
        foldersByParent, notesByFolder, expandedFolderIds, currentSortType, currentSortOrder
    ) {
        flattenFolderTree(
            parentId = null,
            level = 0,
            foldersByParent = foldersByParent,
            notesByFolder = notesByFolder,
            expandedFolderIds = expandedFolderIds,
            sortType = currentSortType,
            sortOrder = currentSortOrder
        )
    }

    val treeGuideLines = remember(treeRows) { treeRows.buildTreeGuideLines() }
    val treeRowPositions = remember { TreeRowPositions() }

    val favListState = rememberLazyListState()
    val topEdgeFadeAlpha by remember {
        derivedStateOf {
            if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) 1f else 0f
        }
    }
    val treeDragState = rememberMobileTreeDragState()
    val favoriteDragState = rememberMobileFavoriteDragState()
    var listOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    val blockedDropKeys = remember(treeRows, treeDragState.draggedKey) {
        treeRows.subtreeKeys(treeDragState.draggedKey)
    }
    val currentBlockedDropKeys by rememberUpdatedState(blockedDropKeys)

    val edgeScrollZonePx = with(LocalDensity.current) { 96.dp.toPx() }
    val edgeScrollStepPx = with(LocalDensity.current) { 12.dp.toPx() }
    val bottomBarCoveredPx = with(LocalDensity.current) { bottomContentPadding.toPx() }

    // Scrolls the notes tree while a dragged row is held near its top or bottom edge
    LaunchedEffect(treeDragState.isDragging) {
        if (!treeDragState.isDragging) return@LaunchedEffect
        while (isActive) {
            withFrameNanos { }
            val delta = treeDragState.edgeScrollDelta(gridState, edgeScrollZonePx, edgeScrollStepPx, bottomBarCoveredPx)
            if (delta != 0f) {
                gridState.scrollBy(delta)
                treeDragState.refreshDropTarget(gridState, currentBlockedDropKeys)
            }
        }
    }

    // Scrolls the favorites while a dragged one is held near an edge
    LaunchedEffect(favoriteDragState.isDragging) {
        if (!favoriteDragState.isDragging) return@LaunchedEffect
        while (isActive) {
            withFrameNanos { }
            val delta = favoriteDragState.edgeScrollDelta(favListState, edgeScrollZonePx, edgeScrollStepPx)
            if (delta != 0f) {
                favListState.scrollBy(delta)
                favoriteDragState.refreshDropTarget(favListState)
            }
        }
    }

    val handleTreeDrop: (String, String?, DropInsertPosition) -> Unit = { draggedKey, targetKey, position ->
        if (targetKey != null && targetKey != draggedKey) {
            if (position == DropInsertPosition.INTO && HomeItemKey.isFolder(targetKey)) {
                val destinationFolderId = HomeItemKey.folderIdOf(targetKey)
                when {
                    HomeItemKey.isNote(draggedKey) ->
                        viewModel.moveNote(HomeItemKey.noteIdOf(draggedKey), destinationFolderId)

                    HomeItemKey.isFolder(draggedKey) ->
                        viewModel.moveFolder(HomeItemKey.folderIdOf(draggedKey), destinationFolderId)
                }
            } else {
                viewModel.reorderItems(
                    draggedKey = draggedKey,
                    targetKey = targetKey,
                    insertBefore = position == DropInsertPosition.BEFORE,
                    orderedKeys = treeRows.map { it.key }
                )
            }
        }
    }

    val templates by viewModel.filteredTemplates.collectAsState()
    val templateSearchQuery by viewModel.templateSearchQuery.collectAsState()

    var showSortMenu by remember { mutableStateOf(false) }

    var showAddNoteDialog by remember { mutableStateOf(false) }
    var showAddFolderSheet by remember { mutableStateOf(false) }
    var addFolderParentId by remember { mutableStateOf<String?>(null) }

    var addNoteTargetFolderId by remember { mutableStateOf<String?>(null) }

    // Opens the Templates sheet from the New Note flow.
    var showTemplatesSheet by remember { mutableStateOf(false) }

    val newNoteMenuAnchor = rememberMobileMenuAnchor()
    var rootWidthPx by remember { mutableIntStateOf(0) }
    val widgetMenuEdgePx = with(LocalDensity.current) { 24.dp.toPx() }
    val widgetMenuTopPx = with(LocalDensity.current) { 96.dp.toPx() }

    // Opens the new note menu near the top right when the home screen widget asked for a new note.
    LaunchedEffect(Unit) {
        if (WidgetComposeRequestBus.consume(WidgetComposeRequest.NEW_NOTE)) {
            snapshotFlow { rootWidthPx }.first { it > 0 }
            newNoteMenuAnchor.triggerBounds = Rect(Offset(rootWidthPx - widgetMenuEdgePx, widgetMenuTopPx), Size.Zero)
            showAddNoteDialog = true
        }
    }

    val isFavoritesExpanded by viewModel.isFavoritesSectionExpanded.collectAsState()
    val isNotesExpanded by viewModel.isNotesSectionExpanded.collectAsState()
    val isRecentsExpanded by viewModel.isRecentsSectionExpanded.collectAsState()


    val isSelectionMode = selectedNoteIds.isNotEmpty() || selectedFolderIds.isNotEmpty()
    val isNotesHeaderVisible = treeRows.isNotEmpty() || !isSelectionMode

    val visibleRowsAboveTree = listOf(
        visibleOverviewSections.isNotEmpty(),
        favoriteNotes.isNotEmpty(),
        isNotesHeaderVisible
    )
    // Keeps a list at the top there when the rows above the tree appear or disappear
    DisposableEffect(visibleRowsAboveTree) {
        val isGridAtTop = gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
        if (isGridAtTop) gridState.requestScrollToItem(0)
        onDispose {}
    }

    val favoriteNoteIds = remember(favoriteNotes) { favoriteNotes.map { it.noteId }.toSet() }
    val homeNotesById = remember(notesByFolder, favoriteNotes, recentNotes) {
        (notesByFolder.values.flatten() + favoriteNotes + recentNotes).associateBy { it.noteId }
    }
    val selectionMenu = remember(selectedNoteIds, selectedFolderIds, favoriteNoteIds) {
        treeSelectionMenu(selectedNoteIds, selectedFolderIds) { noteId -> noteId in favoriteNoteIds }
    }

    var showRenameSheet by remember { mutableStateOf(false) }
    var showMovePicker by remember { mutableStateOf(false) }
    val renameTargetNoteId = if (selectedFolderIds.isEmpty()) selectedNoteIds.singleOrNull() else null
    val renameTargetFolderId = if (selectedNoteIds.isEmpty()) selectedFolderIds.singleOrNull() else null
    val renameCurrentName = when {
        renameTargetNoteId != null ->
            homeNotesById[renameTargetNoteId]?.title.orEmpty().let { if (it.isBlank()) it else shownNoteTitle(it) }

        renameTargetFolderId != null ->
            shownFolderName(foldersByParent.values.flatten().find { it.folderId == renameTargetFolderId }?.name.orEmpty())

        else -> ""
    }

    KmpBackHandler(enabled = isSelectionMode) { viewModel.clearSelection() }

    // Tells the parent screen when selecting starts or ends
    LaunchedEffect(isSelectionMode) { onSelectionModeChange(isSelectionMode) }

    val handleCreateFolder = { name: String ->
        val parentFolderId = addFolderParentId
        if (parentFolderId == null) viewModel.createNewFolder(name)
        else viewModel.createFolderInParent(parentFolderId, name = name, autoExpand = true)
        addFolderParentId = null
    }

    val openAddFolderSheet = { parentFolderId: String? ->
        addFolderParentId = parentFolderId
        showAddFolderSheet = true
    }

    val handleCreateNote = { title: String, kind: NoteKind ->
        viewModel.createNoteInParent(addNoteTargetFolderId, title = title, kind = kind) { newNoteId ->
            onNavigateToEditor(newNoteId)
        }
        showAddNoteDialog = false
    }

    val uploadNotesIntoFolder = rememberNoteUpload(
        onUploadStart = viewModel::expandFolder,
        onSingleNoteUploaded = onNavigateToEditor
    )
    val handleUploadNotes = {
        showAddNoteDialog = false
        uploadNotesIntoFolder(addNoteTargetFolderId)
    }

    // Re-seeds any missing predefined template every time either Templates entry point opens.
    val handleOpenTemplates = {
        viewModel.onTemplatesMenuOpened()
        showAddNoteDialog = false
        showTemplatesSheet = true
    }
    val handleTemplateClick = { templateId: String ->
        viewModel.createNoteFromTemplate(templateId) { newNoteId -> onNavigateToEditor(newNoteId) }
    }
    // Opens the template's own note directly - unlike handleTemplateClick, this does NOT clone
    // it into a new note. The editor already renders the "Editing Template" pill for any note
    // with isTemplate = true, so no separate "template edit mode" is needed here.
    val handleEditTemplate = { templateId: String -> onNavigateToEditor(templateId) }
    val handleCreateNewTemplate = {
        viewModel.saveAsTemplate(title = "", content = NoteContent(blocks = emptyList())) { newTemplateId ->
            onNavigateToEditor(newTemplateId)
        }
    }

    val homeGridContent = @Composable {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
                .onGloballyPositioned { listOriginInRoot = it.positionInRoot() }
        ) {
            val cardWidth = (maxWidth - (HORIZONTAL_PADDING * 2) - 10.dp) / 2

            Crossfade(
                targetState = isLoading,
                animationSpec = tween(250, easing = FastOutSlowInEasing),
                label = "homeContentLoading"
            ) { loading ->
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                LazyVerticalStaggeredGrid(
                    state = gridState,
                    columns = StaggeredGridCells.Fixed(2),
                    contentPadding = PaddingValues(
                        top = (if (isDesktopPlatform) 64.dp else MobileCardsTopPadding) + rememberStableStatusBarsPadding().calculateTopPadding(),
                        bottom = bottomContentPadding + 80.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.Start),
                    verticalItemSpacing = 0.dp,
                    modifier = Modifier.fillMaxSize().hazeSource(state = hazeState).background(MaterialTheme.colorScheme.background)
                ) {
                    if (visibleOverviewSections.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine, key = "home_overview") {
                            Column(
                                modifier = Modifier
                                    .animateItem(
                                        fadeInSpec = rowFadeInSpec,
                                        fadeOutSpec = rowFadeOutSpec,
                                        placementSpec = rowPlacementSpec
                                    )
                                    .fillMaxWidth().padding(horizontal = HORIZONTAL_PADDING).padding(bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                visibleOverviewSections.chunked(2).forEach { sectionsInRow ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        sectionsInRow.forEach { section ->
                                            Box(Modifier.weight(1f)) {
                                                when (section) {
                                                    OverviewSection.TASKS ->
                                                        OverviewCard(section.label(), pluralStringResource(Res.plurals.home_overview_tasks_left, remindersCount, remindersCount), onClick = { onNavigateToReminders() })
                                                    OverviewSection.BOOKMARKS ->
                                                        OverviewCard(section.label(), pluralStringResource(Res.plurals.home_overview_saved, bookmarksCount, bookmarksCount), onClick = { onNavigateToBookmarks() })
                                                    OverviewSection.IMAGES ->
                                                        OverviewCard(section.label(), pluralStringResource(Res.plurals.home_overview_saved, imagesCount, imagesCount), onClick = { onNavigateToImages() })
                                                    OverviewSection.DOCUMENTS ->
                                                        OverviewCard(section.label(), pluralStringResource(Res.plurals.home_overview_attached, documentsCount, documentsCount), onClick = { onNavigateToDocuments() })
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (favoriteNotes.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine, key = "home_favorites_header") {
                            Row(
                                modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = rowPlacementSpec).fillMaxWidth().padding(
                                    start = SECTION_HEADER_START_PADDING,
                                    end = HORIZONTAL_PADDING,
                                    top = if (visibleOverviewSections.isNotEmpty()) 14.dp else 0.dp,
                                    bottom = 14.dp
                                ), verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.clip(RoundedCornerShape(4.dp))
                                        .noRippleClickable {
                                            viewModel.toggleHomeSection(SyncConstants.HOME_SECTION_FAVORITES)
                                        }.padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        stringResource(Res.string.home_favorites),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                    SectionToggleIcon(isFavoritesExpanded, stringResource(Res.string.home_toggle_favorites))
                                }
                            }
                        }
                        if (isFavoritesExpanded) {
                            item(span = StaggeredGridItemSpan.FullLine, key = "home_favorites_row") {
                                LazyRow(
                                    state = favListState,
                                    modifier = Modifier
                                        .animateItem(
                                            fadeInSpec = rowFadeInSpec,
                                            fadeOutSpec = rowFadeOutSpec,
                                            placementSpec = rowPlacementSpec
                                        )
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(horizontal = HORIZONTAL_PADDING)
                                ) {
                                    items(
                                        favoriteNotes,
                                        key = { "$FAVORITE_CARD_KEY_PREFIX${it.noteId}" }
                                    ) { note ->
                                        Box(
                                            modifier = Modifier
                                                .width(cardWidth)
                                                .mobileFavoriteDragSource(
                                                    noteId = note.noteId,
                                                    dragState = favoriteDragState,
                                                    rowState = favListState,
                                                    dragEnabled = !isSelectionMode,
                                                    onClick = {
                                                        if (isSelectionMode) viewModel.toggleNoteSelection(note.noteId)
                                                        else onNavigateToEditor(note.noteId)
                                                    },
                                                    onLongPress = { viewModel.toggleNoteSelection(note.noteId) },
                                                    onDrop = { targetNoteId, insertBefore ->
                                                        if (targetNoteId != null) {
                                                            viewModel.reorderFavoriteNotes(
                                                                draggedNoteId = note.noteId,
                                                                targetNoteId = targetNoteId,
                                                                insertBefore = insertBefore,
                                                                orderedNoteIds = favoriteNotes.map { it.noteId }
                                                            )
                                                        }
                                                    }
                                                )
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .mobileFavoriteDraggedCard(favoriteDragState, note.noteId)
                                                    .highContrastBorder(DefaultCornerShape)
                                            ) {
                                                NoteCard(
                                                    note = note,
                                                    isSelected = selectedNoteIds.contains(note.noteId),
                                                    onClick = {},
                                                    onLongClick = {},
                                                    handlesGestures = false,
                                                    currentNoteTitleOf = { noteId -> noteTitlesInEverySpace[noteId] }
                                                )
                                            }
                                            MobileFavoriteInsertLine(
                                                visible = favoriteDragState.isInsertBefore(note.noteId),
                                                atStart = true
                                            )
                                            MobileFavoriteInsertLine(
                                                visible = favoriteDragState.isInsertAfter(note.noteId),
                                                atStart = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isNotesHeaderVisible) {
                        item(span = StaggeredGridItemSpan.FullLine, key = "home_notes_header") {
                            val hasContentAboveNotes = visibleOverviewSections.isNotEmpty() || favoriteNotes.isNotEmpty()
                            Row(modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = rowPlacementSpec).fillMaxWidth().padding(start = SECTION_HEADER_START_PADDING, end = HORIZONTAL_PADDING, top = if (hasContentAboveNotes) 26.dp else 0.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(modifier = Modifier.clip(RoundedCornerShape(4.dp)).noRippleClickable { viewModel.toggleNotesSection() }.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        stringResource(Res.string.home_notes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                    SectionToggleIcon(isNotesExpanded, stringResource(Res.string.home_toggle_notes))
                                }
                                if (!isSelectionMode && !isDesktopPlatform) {
                                    Box(modifier = Modifier.mobileMenuTrigger(newNoteMenuAnchor)) {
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
                                                    modifier = Modifier.opensMobileMenuOnHold(newNoteMenuAnchor) { showSortMenu = true }
                                                ),
                                                TopBarIconButtonItem(
                                                    icon = painterResource(Res.drawable.folder_plus),
                                                    contentDescription = stringResource(Res.string.home_new_folder),
                                                    onClick = { openAddFolderSheet(null) },
                                                    tooltip = stringResource(Res.string.home_new_folder_tooltip)
                                                ),
                                                TopBarIconButtonItem(
                                                    icon = painterResource(Res.drawable.pen_square),
                                                    contentDescription = stringResource(Res.string.home_new_note),
                                                    onClick = {
                                                        addNoteTargetFolderId = null
                                                        showAddNoteDialog = true
                                                    },
                                                    tooltip = stringResource(Res.string.home_new_note_tooltip),
                                                    modifier = Modifier.opensMobileMenuOnHold(newNoteMenuAnchor) {
                                                        addNoteTargetFolderId = null
                                                        showAddNoteDialog = true
                                                    }
                                                )
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isNotesExpanded) {
                        if (treeRows.isEmpty()) {
                            item(span = StaggeredGridItemSpan.FullLine, key = "home_empty_state") {
                                HomeEmptyState(
                                    onCreateNote = {
                                        addNoteTargetFolderId = null
                                        showAddNoteDialog = true
                                    },
                                    onCreateFolder = { openAddFolderSheet(null) },
                                    newNoteActionModifier = Modifier.mobileMenuTrigger(newNoteMenuAnchor),
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = if (areRowAnimationsEnabled) tween(200, easing = FastOutSlowInEasing) else null,
                                        fadeOutSpec = if (areRowAnimationsEnabled) tween(160, easing = FastOutSlowInEasing) else null,
                                        placementSpec = null
                                    )
                                )
                            }
                        }

                        itemsIndexed(
                            treeRows,
                            key = { _, row -> row.key },
                            span = { _, _ -> StaggeredGridItemSpan.FullLine }
                        ) { index, row ->
                            Box(
                                modifier = Modifier
                                    .animateItem(
                                        fadeInSpec = rowFadeInSpec,
                                        fadeOutSpec = rowFadeOutSpec,
                                        placementSpec = rowPlacementSpec
                                    )
                                    .padding(horizontal = HORIZONTAL_PADDING)
                                    .mobileTreeDragSource(
                                        itemKey = row.key,
                                        dragState = treeDragState,
                                        gridState = gridState,
                                        blockedTargetKeys = blockedDropKeys,
                                        dragEnabled = !isSelectionMode,
                                        onClick = {
                                            when (row) {
                                                is HomeItem.Folder ->
                                                    if (isSelectionMode) viewModel.toggleFolderSelection(row.folder.folderId)
                                                    else viewModel.toggleFolderExpansion(row.folder.folderId)

                                                is HomeItem.Note ->
                                                    if (isSelectionMode) viewModel.toggleNoteSelection(row.note.noteId)
                                                    else onNavigateToEditor(row.note.noteId)
                                            }
                                        },
                                        onLongPress = {
                                            when (row) {
                                                is HomeItem.Folder -> viewModel.toggleFolderSelection(row.folder.folderId)
                                                is HomeItem.Note -> viewModel.toggleNoteSelection(row.note.noteId)
                                            }
                                        },
                                        onDrop = { targetKey, position ->
                                            handleTreeDrop(row.key, targetKey, position)
                                        }
                                    )
                            ) {
                                when (row) {
                                    is HomeItem.Folder -> {
                                        MobileTreeFolderRow(
                                            folder = row.folder,
                                            level = row.level,
                                            guideLines = treeGuideLines.getOrElse(index) { ROOT_TREE_GUIDE_LINES },
                                            rowPositions = treeRowPositions,
                                            isExpanded = expandedFolderIds.contains(row.folder.folderId),
                                            isSelected = selectedFolderIds.contains(row.folder.folderId),
                                            noteCount = noteCountsByFolder[row.folder.folderId] ?: 0,
                                            dragState = treeDragState,
                                            showAddNoteAction = !isSelectionMode && !treeDragState.isDragging,
                                            addNoteActionModifier = Modifier.mobileMenuTrigger(newNoteMenuAnchor),
                                            onAddNote = {
                                                addNoteTargetFolderId = row.folder.folderId
                                                showAddNoteDialog = true
                                            },
                                            showAddSubfolderAction = !isSelectionMode && !treeDragState.isDragging,
                                            onAddSubfolder = { openAddFolderSheet(row.folder.folderId) }
                                        )
                                    }

                                    is HomeItem.Note -> MobileTreeNoteRow(
                                        note = row.note,
                                        level = row.level,
                                        guideLines = treeGuideLines.getOrElse(index) { ROOT_TREE_GUIDE_LINES },
                                        rowPositions = treeRowPositions,
                                        isSelected = selectedNoteIds.contains(row.note.noteId),
                                        dragState = treeDragState
                                    )
                                }
                            }
                        }
                    }

                    if (recentNotes.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine, key = "home_recents_header") {
                            Row(modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = rowPlacementSpec).fillMaxWidth().padding(start = SECTION_HEADER_START_PADDING, end = HORIZONTAL_PADDING, top = 26.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Row(
                                    modifier = Modifier.clip(RoundedCornerShape(4.dp))
                                        .noRippleClickable {
                                            viewModel.toggleHomeSection(SyncConstants.HOME_SECTION_RECENTS)
                                        }.padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        stringResource(Res.string.home_recents),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                    SectionToggleIcon(isRecentsExpanded, stringResource(Res.string.home_toggle_recents))
                                }
                            }
                        }
                        if (isRecentsExpanded) {
                            items(
                                recentNotes,
                                key = { note -> "recent_${note.noteId}" },
                                span = { StaggeredGridItemSpan.FullLine }
                            ) { note ->
                                Box(
                                    modifier = Modifier
                                        .animateItem(
                                            fadeInSpec = rowFadeInSpec,
                                            fadeOutSpec = rowFadeOutSpec,
                                            placementSpec = rowPlacementSpec
                                        )
                                        .padding(horizontal = HORIZONTAL_PADDING)
                                        .cardGestures(
                                            enabled = true,
                                            onClick = {
                                                if (isSelectionMode) viewModel.toggleNoteSelection(note.noteId)
                                                else onNavigateToEditor(note.noteId)
                                            },
                                            onLongClick = { viewModel.toggleNoteSelection(note.noteId) }
                                        )
                                ) {
                                    MobileTreeNoteRow(
                                        note = note,
                                        level = 0,
                                        isSelected = selectedNoteIds.contains(note.noteId),
                                        dragState = IdleTreeDragState
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }

            val floatingRow = treeDragState.draggedKey?.let { key ->
                treeRows.firstOrNull { it.key == key }
            }
            if (floatingRow != null && treeDragState.floatingSize.width > 0) {
                val density = LocalDensity.current
                Box(
                    modifier = Modifier
                        .size(
                            width = with(density) { treeDragState.floatingSize.width.toDp() },
                            height = with(density) { treeDragState.floatingSize.height.toDp() }
                        )
                        .mobileTreeFloatingRow(treeDragState, listOriginInRoot)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    when (floatingRow) {
                        is HomeItem.Folder -> MobileTreeFolderRow(
                            folder = floatingRow.folder,
                            level = 0,
                            isExpanded = expandedFolderIds.contains(floatingRow.folder.folderId),
                            isSelected = false,
                            noteCount = noteCountsByFolder[floatingRow.folder.folderId] ?: 0,
                            dragState = IdleTreeDragState,
                            showAddNoteAction = false,
                            onAddNote = {}
                        )

                        is HomeItem.Note -> MobileTreeNoteRow(
                            note = floatingRow.note,
                            level = 0,
                            isSelected = false,
                            dragState = IdleTreeDragState
                        )
                    }
                }
            }

            EmberrTopHeaderBar(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .pointerInput(Unit) { detectTapGestures {} },
                title = if (isSelectionMode) "" else shownSpaceName(activeSpace?.displayName.orEmpty()),
                titlePlacement = TopHeaderTitlePlacement.Start,
                titleStyle = MaterialTheme.typography.titleLarge,
                titleColor = MaterialTheme.colorScheme.onBackground,
                titlePadding = PaddingValues(top = 10.dp, bottom = 8.dp),
                titleTrailingIcon = if (isSelectionMode) null else {
                    {
                        Icon(
                            painter = painterResource(Res.drawable.chevron_down),
                            contentDescription = stringResource(Res.string.home_switch_space),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .offset(y = 3.dp)
                                .size(22.dp)
                        )
                    }
                },
                onTitleClick = if (isSelectionMode) null else {
                    { showSpaceOptions = true }
                },
                titleModifier = Modifier
                    .mobileMenuTrigger(spaceMenuAnchor)
                    .opensMobileMenuOnHold(spaceMenuAnchor) { showSpaceOptions = true }
                    .padding(start = MobileStartTitleExtraPadding),
                showBackButton = false,
                reserveBackButtonSpace = false,
                hazeState = hazeState,
                applyStatusBarPadding = true,
                contentPadding = topHeaderBarPadding(top = 8.dp, bottom = 12.dp),
                topEdgeFadeAlpha = topEdgeFadeAlpha,
                leadingContent = {
                    if (!isSelectionMode && isDesktopPlatform) {
                        IconButton(
                            onClick = onToggleSidebar,
                            modifier = Modifier.offset(x = (-8).dp)
                        ) {
                            Icon(
                                Icons.Default.Menu,
                                contentDescription = stringResource(Res.string.home_toggle_sidebar),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                actions = {
                    val inboxDot by inboxViewModel.inboxDot.collectAsState()
                    Box(modifier = Modifier.mobileMenuArea(userSettingsMenuAnchor).mobileMenuTrigger(userSettingsMenuAnchor)) {
                        TopBarIconButtonGroup(
                            bgColor = Color.Transparent,
                            tint = MaterialTheme.colorScheme.primary,
                            hazeState = hazeState,
                            hazeStyle = EmberrBlur.Regular,
                            items = listOf(
                                TopBarIconButtonItem(
                                    icon = painterResource(Res.drawable.inbox),
                                    contentDescription = stringResource(inboxDot.openInboxDescription()),
                                    onClick = onNavigateToInbox,
                                    tooltip = stringResource(Res.string.inbox_title),
                                    showsDot = inboxDot != InboxDot.NONE,
                                    dotColor = inboxDot.syncDotColor()
                                ),
                                TopBarIconButtonItem(
                                    icon = painterResource(Res.drawable.calendar),
                                    contentDescription = stringResource(Res.string.home_open_calendar),
                                    onClick = onNavigateToCalendar,
                                    tooltip = stringResource(Res.string.home_calendar)
                                ),
                                TopBarIconButtonItem(
                                    icon = painterResource(Res.drawable.ellipsis),
                                    contentDescription = stringResource(Res.string.home_settings),
                                    onClick = { showUserSettingsMenu = true },
                                    tooltip = stringResource(Res.string.home_more_settings),
                                    modifier = Modifier.opensMobileMenuOnHold(userSettingsMenuAnchor) { showUserSettingsMenu = true }
                                )
                            )
                        )

                        UserSettings(
                            mobileMenuAnchor = userSettingsMenuAnchor,
                            expanded = showUserSettingsMenu,
                            onDismiss = { showUserSettingsMenu = false },
                            onNavigateToPeople = {
                                showUserSettingsMenu = false
                                onNavigateToPeople()
                            },
                            onNavigateToSettings = {
                                showUserSettingsMenu = false
                                onNavigateToSettings()
                            },
                            onNavigateToProperties = {
                                showUserSettingsMenu = false
                                onNavigateToProperties()
                            },
                            onNavigateToTrash = {
                                showUserSettingsMenu = false
                                onNavigateToTrash()
                            }
                        )
                    }
                }
            )
        }
    }

    // Scaffold
    Scaffold(containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets(0)) { paddingValues ->
        Box(
            modifier = Modifier.fillMaxSize().padding(paddingValues)
                .consumeWindowInsets(paddingValues)
                .onSizeChanged { rootWidthPx = it.width }
                .mobileMenuArea(newNoteMenuAnchor)
                .mobileMenuArea(spaceMenuAnchor)
        ) {

            homeGridContent()

            SpaceOptionsSheets(
                anchor = spaceMenuAnchor,
                expanded = showSpaceOptions,
                spaces = spaces,
                activeSpaceId = activeSpaceId,
                onDismiss = { showSpaceOptions = false },
                onOpenSpace = { spaceId -> spaceViewModel.openSpace(spaceId) },
                onReorderSpaces = { orderedIds -> spaceViewModel.reorderSpaces(orderedIds) },
                onCreateSpace = { name -> spaceViewModel.createSpaceAndOpenIt(name) },
                onRenameSpace = { name -> spaceViewModel.renameSpace(activeSpaceId, name) },
                onDeleteSpace = { spaceViewModel.deleteSpace(activeSpaceId) }
            )

            EmberrSelectionPill(
                isVisible = isSelectionMode,
                selectedCount = selectedNoteIds.size + selectedFolderIds.size,
                onClearSelection = { viewModel.clearSelection() },
                actions = buildList {
                    if (selectionMenu.showRename) {
                        add(SelectionPillAction(Res.drawable.pen, stringResource(Res.string.home_rename)) { showRenameSheet = true })
                    }
                    if (selectionMenu.showFavorite) {
                        add(SelectionPillAction(Res.drawable.star, selectionMenu.favoriteLabel()) {
                            viewModel.setNotesFavorite(selectedNoteIds, selectionMenu.makeFavorite)
                        })
                    }
                    if (selectionMenu.showNoteOnlyActions) {
                        add(SelectionPillAction(Res.drawable.copy, stringResource(Res.string.home_duplicate)) {
                            viewModel.duplicateNotes(selectedNoteIds)
                        })
                        add(SelectionPillAction(Res.drawable.forward2, stringResource(Res.string.components_move_to_option)) { showMovePicker = true })
                    }
                    add(SelectionPillAction(Res.drawable.trash, stringResource(Res.string.home_move_to_trash)) { viewModel.deleteSelectedItems() })
                },
                modifier = Modifier.align(Alignment.BottomCenter),
                hazeState = hazeState
            )

            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                val moveChoices = NoteDestinationChoices(
                    moveDestinations = moveDestinations,
                    currentDestination = moveDestinations.currentPlaceOf(selectedNoteIds.mapNotNull { homeNotesById[it] }),
                    otherSpaceDestinations = otherSpaceDestinations
                )
                NoteMovePicker(
                    options = selectedNotesMoveOptions(viewModel, selectedNoteIds, moveChoices),
                    expanded = showMovePicker,
                    onDismiss = { showMovePicker = false }
                )
            }

            if (!isDesktopPlatform) {
                val addFolderParentName = addFolderParentId?.let { folderId ->
                    foldersByParent.values.flatten().find { it.folderId == folderId }?.name?.let { shownFolderName(it) }
                }
                NameBottomSheet(
                    expanded = showAddFolderSheet,
                    currentName = "",
                    onDismiss = { showAddFolderSheet = false; addFolderParentId = null },
                    onConfirm = handleCreateFolder,
                    title = if (addFolderParentName != null) stringResource(Res.string.home_new_subfolder) else stringResource(Res.string.home_new_folder),
                    subtitle = if (addFolderParentName != null) stringResource(Res.string.home_nesting_inside_folder, addFolderParentName)
                    else stringResource(Res.string.home_organize_your_notes),
                    confirmLabel = stringResource(Res.string.common_create),
                    placeholder = stringResource(Res.string.home_folder_name_placeholder)
                )
                NewNoteMobileMenu(
                    anchor = newNoteMenuAnchor,
                    expanded = showAddNoteDialog,
                    onDismissRequest = { showAddNoteDialog = false },
                    onCreateNote = { kind -> handleCreateNote("", kind) },
                    onUploadNotes = handleUploadNotes,
                    onOpenTemplates = handleOpenTemplates
                )
                UploadQuestionDialog()
                NameBottomSheet(
                    expanded = showRenameSheet,
                    currentName = renameCurrentName,
                    onDismiss = { showRenameSheet = false },
                    onConfirm = { newName ->
                        when {
                            renameTargetNoteId != null -> viewModel.renameNote(renameTargetNoteId, newName)
                            renameTargetFolderId != null -> viewModel.renameFolder(renameTargetFolderId, newName)
                        }
                        viewModel.clearSelection()
                    }
                )
                SortMobileMenu(
                    anchor = newNoteMenuAnchor,
                    expanded = showSortMenu,
                    currentSortType = currentSortType,
                    currentSortOrder = currentSortOrder,
                    onDismiss = { showSortMenu = false },
                    onSortChanged = { type, order ->
                        viewModel.updateSort(
                            type,
                            order
                        ); showSortMenu = false
                    })
                TemplatesBottomSheet(
                    expanded = showTemplatesSheet,
                    templates = templates,
                    searchQuery = templateSearchQuery,
                    onSearchQueryChange = { viewModel.updateTemplateSearchQuery(it) },
                    onDismiss = { showTemplatesSheet = false },
                    onTemplateClick = handleTemplateClick,
                    onEditTemplate = handleEditTemplate,
                    onDeleteTemplate = { id -> viewModel.deleteTemplate(id) },
                    onCreateNewTemplate = handleCreateNewTemplate
                )
            }

        }
    }
}

/** Shows the desktop sort menu: what to sort notes by and in which order. */
@Composable
fun DesktopSortMenu(currentSortType: SortType, currentSortOrder: SortOrder, onDismiss: () -> Unit, onSortChanged: (SortType, SortOrder) -> Unit) {
    Column(modifier = Modifier.width(DesktopSortMenuWidth)) {
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.home_sort_last_edited),
            isSelected = currentSortType == SortType.LAST_EDITED,
            onClick = { onDismiss(); onSortChanged(SortType.LAST_EDITED, currentSortOrder) }
        )
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.home_sort_date_created),
            isSelected = currentSortType == SortType.DATE_CREATED,
            onClick = { onDismiss(); onSortChanged(SortType.DATE_CREATED, currentSortOrder) }
        )
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.home_sort_name),
            isSelected = currentSortType == SortType.NAME,
            onClick = { onDismiss(); onSortChanged(SortType.NAME, currentSortOrder) }
        )
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.home_sort_type),
            isSelected = currentSortType == SortType.TYPE,
            onClick = { onDismiss(); onSortChanged(SortType.TYPE, currentSortOrder) }
        )
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.home_sort_manual),
            isSelected = currentSortType == SortType.MANUAL,
            onClick = { onDismiss(); onSortChanged(SortType.MANUAL, currentSortOrder) }
        )
        EmberrDesktopMenuDivider()
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.home_sort_ascending),
            isSelected = currentSortOrder == SortOrder.ASCENDING,
            onClick = { onDismiss(); onSortChanged(currentSortType, SortOrder.ASCENDING) }
        )
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.home_sort_descending),
            isSelected = currentSortOrder == SortOrder.DESCENDING,
            onClick = { onDismiss(); onSortChanged(currentSortType, SortOrder.DESCENDING) }
        )
    }
}

@Composable
private fun HomeEmptyState(
    onCreateNote: () -> Unit,
    onCreateFolder: () -> Unit,
    newNoteActionModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val mutedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    val actionColor = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = HORIZONTAL_PADDING, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painterResource(Res.drawable.file_text),
            null,
            modifier = Modifier.size(26.dp),
            tint = mutedColor
        )
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(Res.string.home_empty_space_start_with),
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            phraseParts(stringResource(Res.string.home_empty_space_note_or_folder)).forEach { part ->
                when (part) {
                    is PhrasePart.Words -> Text(
                        part.text,
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor
                    )
                    is PhrasePart.Slot -> if (part.number == 1) {
                        Text(
                            stringResource(Res.string.home_empty_space_a_new_note),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = actionColor,
                            modifier = newNoteActionModifier.noRippleClickable(onCreateNote).padding(vertical = 6.dp, horizontal = 4.dp)
                        )
                    } else {
                        Text(
                            stringResource(Res.string.home_empty_space_a_folder),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = actionColor,
                            modifier = Modifier.noRippleClickable(onCreateFolder).padding(vertical = 6.dp, horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OverviewCard(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(shape = DefaultCornerShape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().clip(DefaultCornerShape).highContrastBorder(DefaultCornerShape).noRippleClickable { onClick() }) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
fun BreadcrumbTrail(selectedFolderId: String?, breadcrumbs: List<FolderEntity>, onNavigate: (String?) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp)) {
        item {
            val isRoot = selectedFolderId == null
            Text(
                stringResource(Res.string.home_breadcrumb_home),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isRoot) FontWeight.Bold else FontWeight.Medium,
                color = if (isRoot) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.noRippleClickable { onNavigate(null) })
        }
        items(breadcrumbs) { folder ->
            Icon(
                painterResource(Res.drawable.chevron_right),
                null,
                modifier = Modifier.padding(horizontal = 6.dp).size(16.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
            val isLast = folder.folderId == selectedFolderId
            Text(
                shownFolderName(folder.name),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                color = if (isLast) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.noRippleClickable { onNavigate(folder.folderId) })
        }
    }
}

/** Gives a note card's preview text: its snippet with mentions as bold "@Title", or a placeholder when it is empty. */
@Composable
internal fun noteCardSnippet(
    note: NoteMetadataEntity,
    isCanvas: Boolean,
    currentNoteTitleOf: (noteId: String) -> String?
): AnnotatedString {
    val noteTitleNames = rememberNoteTitleNames()
    return when {
        note.snippet.isNotBlank() -> mentionsShownAsTitles(note.snippet, SpanStyle(fontWeight = FontWeight.SemiBold)) { noteId ->
            currentNoteTitleOf(noteId)?.let { title -> noteTitleNames.shown(title) }
        }
        isCanvas -> AnnotatedString(stringResource(Res.string.home_canvas))
        else -> AnnotatedString(stringResource(Res.string.home_empty_note))
    }
}

/** Shows a note as a card with its cover, icon, title and snippet; mentions in the snippet read "@Title". */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: NoteMetadataEntity,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    handlesGestures: Boolean = true,
    parentTitle: String? = null,
    currentNoteTitleOf: (noteId: String) -> String? = { null },
    modifier: Modifier = Modifier
) {
    val mediaStorageHelper: com.emberr.domain.util.media.MediaStorageHelper = koinInject()
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.onSurface; isDesktopPlatform -> MaterialTheme.colorScheme.background; else -> MaterialTheme.colorScheme.surface
    }
    val titleColor =
        if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val mutedColor =
        if (isSelected) MaterialTheme.colorScheme.background.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    val coverHeight = 72.dp
    val iconOverhang = 12.dp
    val isCanvas = note.kind == NoteKind.CANVAS
    val hasCover = note.coverImagePath != null || isCanvas
    val hasIcon = !note.icon.isNullOrEmpty()
    val hasCanvasIcon = isCanvas && !hasIcon
    val hasHeader = hasCover || hasIcon

    Box(
        modifier = modifier.fillMaxWidth().aspectRatio(1f).clip(DefaultCornerShape)
            .background(bgColor)
            .cardGestures(handlesGestures, onClick, onLongClick)
    ) {
        Column(Modifier.fillMaxSize()) {
            if (hasHeader) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(coverHeight).then(
                        if (hasCover && !isDesktopPlatform) Modifier.borderWithoutBottom(
                            width = 0.5.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                            cornerRadius = 12.dp
                        ) else Modifier
                    )
                ) {
                    if (note.coverImagePath != null) {
                        val absolutePath =
                            mediaStorageHelper.getAbsoluteMediaPath(note.coverImagePath)
                        val context = coil3.compose.LocalPlatformContext.current
                        val request = remember(absolutePath) {
                            coil3.request.ImageRequest.Builder(context).data(absolutePath)
                                .memoryCacheKey(absolutePath).diskCacheKey(absolutePath).build()
                        }
                        val coverPosition by rememberSavedCoverPosition(note.noteId, note.coverImagePath)
                        val coverAlignment = coverAlignmentFor(coverPosition)
                        AsyncImage(
                            model = request,
                            contentDescription = stringResource(Res.string.home_cover),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            alignment = coverAlignment
                        )
                        AnimatedGifLayer(absolutePath, ContentScale.Crop, Modifier.fillMaxSize(), coverAlignment)
                    } else if (isCanvas) {
                        CanvasPreview(
                            canvasNoteId = note.noteId,
                            lastUpdatedAt = note.updatedAt,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            Modifier.fillMaxSize()
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (isSelected) 0.12f else 0.05f))
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(
                    start = 12.dp,
                    end = if (note.isFavorite && !hasHeader) 26.dp else 12.dp,
                    top = if (hasIcon || hasCanvasIcon) iconOverhang + 10.dp else 10.dp,
                    bottom = 10.dp
                )
            ) {
                Text(
                    shownNoteTitle(note.title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                parentTitle?.let {
                    Text(
                        text = stringResource(Res.string.home_in_parent, it),
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(text = noteCardSnippet(note, isCanvas, currentNoteTitleOf),
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        if (hasIcon) NoteIconView(
            savedIcon = note.icon,
            iconSize = 22.dp,
            tint = titleColor,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 10.dp)
                .offset(y = coverHeight - iconOverhang)
        ) { emoji ->
            Text(text = emoji, fontSize = 22.sp)
        }
        if (hasCanvasIcon) Icon(
            painterResource(Res.drawable.group),
            contentDescription = stringResource(Res.string.home_canvas),
            tint = titleColor,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 12.dp)
                .offset(y = coverHeight - iconOverhang).size(22.dp)
        )
        if (note.isFavorite) Icon(
            painterResource(Res.drawable.star),
            stringResource(Res.string.home_favorite),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(14.dp)
        )
        if (isSelected) EmberrCheckbox(
            checked = true,
            onCheckedChange = null,
            contentDescription = stringResource(Res.string.home_selected),
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
        )
    }
}

/** The phone's new-note menu: one row per note kind, a row that uploads files, and a row that opens the templates. */
@Composable
private fun NewNoteMobileMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onCreateNote: (NoteKind) -> Unit,
    onUploadNotes: () -> Unit,
    onOpenTemplates: () -> Unit
) {
    EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismissRequest) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.home_note),
            icon = { EmberrMenuIcon(Res.drawable.file_text) },
            onClick = { onCreateNote(NoteKind.NOTE) }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.home_canvas),
            icon = { EmberrMenuIcon(Res.drawable.group) },
            onClick = { onCreateNote(NoteKind.CANVAS) }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.home_upload),
            icon = { EmberrMenuIcon(Res.drawable.upload2) },
            onClick = onUploadNotes
        )
        EmberrMobileMenuDivider()
        EmberrMobileMenuOption(
            label = stringResource(Res.string.home_templates),
            icon = { EmberrMenuIcon(Res.drawable.template) },
            onClick = onOpenTemplates
        )
    }
}

/** Shows the template list with a search field on desktop and a New template row at the end. */
@Composable
fun TemplatesMenuContent(
    modifier: Modifier = Modifier,
    templates: List<NoteMetadataEntity>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onTemplateClick: (String) -> Unit,
    onEditTemplate: (String) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onCreateNewTemplate: () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (isDesktopPlatform) {
            EmberrTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = stringResource(Res.string.home_search_templates_placeholder),
                modifier = Modifier.fillMaxWidth().padding(EmberrDesktopMenuFieldPadding)
            )
        }

        if (templates.isEmpty()) {
            Text(
                text = if (searchQuery.isBlank()) stringResource(Res.string.home_no_templates_yet) else stringResource(Res.string.home_no_templates_match, searchQuery),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
            )
        } else {
            templates.forEach { template ->
                TemplateRow(
                    template = template,
                    onClick = { onTemplateClick(template.noteId) },
                    onEdit = { onEditTemplate(template.noteId) },
                    onDelete = { onDeleteTemplate(template.noteId) },
                )
            }
        }
        NewTemplateRow(onClick = onCreateNewTemplate)
        Spacer(Modifier.height(4.dp))
    }
}

/** Shows the row that starts a new template. */
@Composable
private fun NewTemplateRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(if (isDesktopPlatform) EmberrDesktopMenuRowOuterPadding else PhoneTemplateRowOuterPadding)
            .then(if (!isDesktopPlatform) Modifier.heightIn(min = 48.dp) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(if (isDesktopPlatform) EmberrDesktopMenuRowInnerPadding else PhoneTemplateRowInnerPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.plus),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(stringResource(Res.string.home_new_template), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Shows one template with its icon and title, plus edit and delete buttons. */
@Composable
private fun TemplateRow(
    template: NoteMetadataEntity,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(if (isDesktopPlatform) EmberrDesktopMenuRowOuterPadding else PhoneTemplateRowOuterPadding)
            .then(if (!isDesktopPlatform) Modifier.heightIn(min = 48.dp) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(if (isDesktopPlatform) EmberrDesktopMenuRowInnerPadding else PhoneTemplateRowInnerPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            if (!template.icon.isNullOrEmpty()) {
                NoteIconView(savedIcon = template.icon, iconSize = 16.dp) { emoji ->
                    Text(emoji, fontSize = 15.sp)
                }
            } else {
                Icon(
                    painter = painterResource(Res.drawable.file_text),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                shownNoteTitle(template.title),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
            )
        }
        Spacer(Modifier.width(12.dp))
        IconTooltip(text = stringResource(Res.string.home_edit_template)) {
            Icon(
                painter = painterResource(Res.drawable.pen),
                contentDescription = stringResource(Res.string.home_edit_template),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                modifier = Modifier.size(15.dp).noRippleClickable(onEdit)
            )
        }
        Spacer(Modifier.width(14.dp))
        IconTooltip(text = stringResource(Res.string.home_delete_template)) {
            Icon(
                painter = painterResource(Res.drawable.trash),
                contentDescription = stringResource(Res.string.home_delete_template),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                modifier = Modifier.size(16.dp).noRippleClickable(onDelete)
            )
        }
    }
}

// Mobile shell: same EmberrBottomSheet used by every other mobile menu in this file.
@Composable
fun TemplatesBottomSheet(
    expanded: Boolean,
    templates: List<NoteMetadataEntity>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onTemplateClick: (String) -> Unit,
    onEditTemplate: (String) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onCreateNewTemplate: () -> Unit
) {
    EmberrBottomSheet(
        expanded = expanded,
        onDismiss = onDismiss,
        title = stringResource(Res.string.home_templates),
        subtitle = stringResource(Res.string.home_templates_subtitle),
        contentHorizontalPadding = 0.dp,
        scrollsContent = false
    ) { closeAnd ->
        EmberrSearchSheetBody(
            searchText = searchQuery,
            onSearchTextChange = onSearchQueryChange,
            placeholder = stringResource(Res.string.home_search_templates),
            contentHorizontalPadding = TemplatesSheetSidePadding
        ) {
            TemplatesMenuContent(
                templates = templates,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                onTemplateClick = { id -> closeAnd { onTemplateClick(id) } },
                onEditTemplate = { id -> closeAnd { onEditTemplate(id) } },
                onDeleteTemplate = onDeleteTemplate,
                onCreateNewTemplate = { closeAnd(onCreateNewTemplate) }
            )
        }
    }
}

/** The desktop menu that lists the templates, with a search field, to start a note from one. */
@Composable
fun TemplatesDesktopMenu(
    expanded: Boolean,
    templates: List<NoteMetadataEntity>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onDismissRequest: () -> Unit,
    onTemplateClick: (String) -> Unit,
    onEditTemplate: (String) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onCreateNewTemplate: () -> Unit
) {
    EmberrDesktopMenu(expanded = expanded, onDismissRequest = onDismissRequest, modifier = Modifier.width(300.dp)) {
        Text(
            stringResource(Res.string.home_templates), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.desktopMenuTextPadding()
        )
        TemplatesMenuContent(
            templates = templates,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            onTemplateClick = { id -> onDismissRequest(); onTemplateClick(id) },
            onEditTemplate = { id -> onDismissRequest(); onEditTemplate(id) },
            onDeleteTemplate = onDeleteTemplate,
            onCreateNewTemplate = { onDismissRequest(); onCreateNewTemplate() },
        )
    }
}

@Composable
private fun SortMobileMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    currentSortType: SortType,
    currentSortOrder: SortOrder,
    onDismiss: () -> Unit,
    onSortChanged: (SortType, SortOrder) -> Unit
) {
    EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.home_sort_last_edited),
            isSelected = currentSortType == SortType.LAST_EDITED,
            onClick = { onSortChanged(SortType.LAST_EDITED, currentSortOrder) }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.home_sort_date_created),
            isSelected = currentSortType == SortType.DATE_CREATED,
            onClick = { onSortChanged(SortType.DATE_CREATED, currentSortOrder) }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.home_sort_name),
            isSelected = currentSortType == SortType.NAME,
            onClick = { onSortChanged(SortType.NAME, currentSortOrder) }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.home_sort_type),
            isSelected = currentSortType == SortType.TYPE,
            onClick = { onSortChanged(SortType.TYPE, currentSortOrder) }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.home_sort_manual),
            isSelected = currentSortType == SortType.MANUAL,
            onClick = { onSortChanged(SortType.MANUAL, currentSortOrder) }
        )
        EmberrMobileMenuDivider()
        EmberrMobileMenuOption(
            label = stringResource(Res.string.home_sort_ascending),
            isSelected = currentSortOrder == SortOrder.ASCENDING,
            onClick = { onSortChanged(currentSortType, SortOrder.ASCENDING) }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.home_sort_descending),
            isSelected = currentSortOrder == SortOrder.DESCENDING,
            onClick = { onSortChanged(currentSortType, SortOrder.DESCENDING) }
        )
    }
}

/** Builds Move to's options for the notes selected on Home, from where they can go. */
private fun selectedNotesMoveOptions(viewModel: HomeViewModel, noteIds: Collection<String>, choices: NoteDestinationChoices): NoteMoveOptions =
    NoteMoveOptions(
        choices = choices,
        onMoveTo = { destination -> viewModel.moveNotes(noteIds, destination) },
        onCopyToSpace = { destination -> viewModel.copyNotesToSpace(noteIds, destination) },
        loadMovePlaces = { viewModel.movePlaces(noteIds) },
        loadTables = { viewModel.tablesToMoveNotesTo(noteIds) },
        onMoveToTable = { table -> viewModel.moveNotesToTable(noteIds, table) }
    )
