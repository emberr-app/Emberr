// The desktop sidebar's rows, headers, hover actions and menus for folders and notes.
package com.emberr.presentation.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.duplicate.canBeDuplicated
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.move.NoteDestinationChoices
import com.emberr.domain.move.NotePlaces
import com.emberr.domain.move.TableDestination
import com.emberr.domain.move.currentPlaceOf
import com.emberr.domain.sample.lastEditedAtForDisplay
import com.emberr.presentation.home.DropInsertPosition
import com.emberr.presentation.home.HomeItemKey
import com.emberr.presentation.home.ROOT_TREE_GUIDE_LINES
import com.emberr.presentation.home.SINGLE_ITEM_TREE_MENU
import com.emberr.presentation.home.TreeGuideLines
import com.emberr.presentation.home.TreeSelectionMenu
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.components.visuals.AnimatedFolderIcon
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopNameMenuContent
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSectionHeading
import com.emberr.presentation.shared.components.text.dateAndTimePhrase
import com.emberr.presentation.shared.move.CopyToOtherSpaceDialog
import com.emberr.presentation.shared.move.NoteMoveDesktopSubmenu
import com.emberr.presentation.shared.move.NoteMoveOptions
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuRowInnerPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuRowOuterPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopNameMenuWidth
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.text.PhrasePart
import com.emberr.presentation.shared.components.text.phraseParts
import com.emberr.presentation.shared.components.text.shownFolderName
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.icons.NoteIconView
import com.emberr.ui.theme.SELECTED_ROW_TINT_ALPHA
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.folder_plus
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.star_outline
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.sidebar
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import emberr.shared.generated.resources.desktop_empty_space_start_with_note_or_folder
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.group
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.star
import emberr.shared.generated.resources.template
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import com.emberr.presentation.home.deleteLabel
import com.emberr.presentation.home.shortFavoriteLabel
import emberr.shared.generated.resources.desktop_add_subfolder
import emberr.shared.generated.resources.desktop_empty_space
import emberr.shared.generated.resources.desktop_empty_space_a_note
import emberr.shared.generated.resources.desktop_new_note_here
import emberr.shared.generated.resources.desktop_new_note_in_folder
import emberr.shared.generated.resources.desktop_split_view
import emberr.shared.generated.resources.desktop_rename_folder
import emberr.shared.generated.resources.desktop_rename_note
import emberr.shared.generated.resources.desktop_toggle_section
import emberr.shared.generated.resources.home_canvas
import emberr.shared.generated.resources.home_empty_space_a_folder
import emberr.shared.generated.resources.home_created_at
import emberr.shared.generated.resources.home_duplicate
import emberr.shared.generated.resources.home_last_edited_at
import emberr.shared.generated.resources.home_favorite
import emberr.shared.generated.resources.home_name_placeholder
import emberr.shared.generated.resources.home_new_subfolder
import emberr.shared.generated.resources.home_note
import emberr.shared.generated.resources.home_rename
import emberr.shared.generated.resources.home_selected
import emberr.shared.generated.resources.home_templates
import org.jetbrains.compose.resources.stringResource
import java.util.UUID

private val INDENT_STEP          = 32.dp
private val SIDEBAR_BASE_START   = 8.dp
private val ROW_ICON_SLOT        = 26.dp
private val ROW_ICON_SIZE        = 24.dp
private val ROW_MIN_HEIGHT       = 40.dp
private val ROW_VERTICAL_PADDING = 2.dp
private val ROW_INNER_PADDING    = 4.dp
private val ROW_ICON_LEADING_GAP = 8.dp
internal val ROW_ICON_START      = SIDEBAR_BASE_START + ROW_INNER_PADDING + ROW_ICON_LEADING_GAP
private val ROW_LABEL_GAP        = 10.dp
private val ROW_SHAPE            = RoundedCornerShape(12.dp)
private val GUIDE_COLUMN_START   = ROW_ICON_START + 4.dp
private val GUIDE_WIDTH          = 1.5.dp
private val GUIDE_END_GAP        = 3.dp
private val GUIDE_CORNER         = 6.dp

val SIDEBAR_ROW_HEIGHT = ROW_MIN_HEIGHT + ROW_VERTICAL_PADDING * 2

const val SIDEBAR_HOVER_ALPHA    = 0.055f

private val RowColorSpec = tween<Color>(durationMillis = 180, easing = FastOutSlowInEasing)
private val RowFloatSpec = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
private val ChevronSpec  = spring<Float>(stiffness = Spring.StiffnessMediumLow)

val sidebarRowTextStyle: TextStyle
    @Composable get() = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp)

@Composable
fun sidebarRowBackground(isActive: Boolean, isSelected: Boolean, isHovered: Boolean): Color = when {
    isActive || isSelected -> MaterialTheme.colorScheme.onSurface.copy(alpha = SELECTED_ROW_TINT_ALPHA)
    isHovered              -> MaterialTheme.colorScheme.onSurface.copy(alpha = SIDEBAR_HOVER_ALPHA)
    else                   -> Color.Transparent
}

data class SidebarClickModifiers(
    val addToSelection: Boolean,
    val extendSelection: Boolean
)

private suspend fun AwaitPointerEventScope.awaitAnyPointerPress(): PointerInputChange {
    while (true) {
        val event = awaitPointerEvent()
        val press = event.changes.firstOrNull()
        if (event.type == PointerEventType.Press && press != null) return press
    }
}

private suspend fun AwaitPointerEventScope.waitForReleaseWithoutDragging(
    pressPosition: Offset
): PointerInputChange? {
    val allowedTravel = viewConfiguration.touchSlop
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull() ?: return null
        if (change.isConsumed) return null
        if (event.type == PointerEventType.Scroll) return null
        if (ListScrollActivity.isWheelScrollingRightNow()) return null
        if ((change.position - pressPosition).getDistance() > allowedTravel) return null
        if (change.changedToUp()) return change
        val afterEveryoneElseHandledIt = awaitPointerEvent(PointerEventPass.Final)
        if (afterEveryoneElseHandledIt.changes.any { it.isConsumed }) return null
    }
}

@Composable
fun Modifier.sidebarNoRippleClickable(onClick: () -> Unit): Modifier =
    this.pointerInput(onClick) {
        detectTapGestures(onTap = { onClick() })
    }

/** A desktop menu form that names something as you type, and tells onOpenChange while it is open so the sidebar can hold its rows in place. */
@Composable
internal fun DesktopNamePopup(
    title: String,
    initialValue: String,
    onNameSave: (String) -> Unit,
    onDone: () -> Unit,
    placeholder: String = stringResource(Res.string.home_name_placeholder),
    onOpenChange: (isOpen: Boolean) -> Unit = {},
    onClose: ((finalName: String) -> Unit)? = null
) {
    val latestOnOpenChange by rememberUpdatedState(onOpenChange)

    // Reports the form open while it shows, and closed when its menu goes away.
    DisposableEffect(Unit) {
        latestOnOpenChange(true)
        onDispose { latestOnOpenChange(false) }
    }

    EmberrDesktopNameMenuContent(
        title = title,
        initialName = initialValue,
        placeholder = placeholder,
        onNameSave = onNameSave,
        onDone = onDone,
        onClose = onClose
    )
}

private val NewNoteMenuWidth = 220.dp
private val TemplatesMenuWidthEstimate = 300.dp
private val NewNoteMenuIconSize = 20.dp

/** The sidebar's new-note menu: one row per note kind and a row that opens the templates menu. */
@Composable
internal fun DesktopNewNoteMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onCreateNote: (NoteKind) -> Unit,
    onTemplatesOpened: () -> Unit,
    templatesMenu: @Composable (isExpanded: Boolean, onDismiss: () -> Unit) -> Unit
) {
    EmberrDesktopMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.width(NewNoteMenuWidth)
    ) {
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.home_note),
            icon = { NewNoteMenuIcon(Res.drawable.file_text) },
            onClick = { onDismissRequest(); onCreateNote(NoteKind.NOTE) }
        )
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.home_canvas),
            icon = { NewNoteMenuIcon(Res.drawable.group) },
            onClick = { onDismissRequest(); onCreateNote(NoteKind.CANVAS) }
        )
        EmberrDesktopMenuDivider()
        EmberrDesktopSubmenu(
            menuWidthEstimate = TemplatesMenuWidthEstimate,
            anchor = { openTemplates, _ ->
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.home_templates),
                    icon = { NewNoteMenuIcon(Res.drawable.template) },
                    onClick = openTemplates
                )
            }
        ) { isTemplatesOpen, closeTemplates ->
            LaunchedEffect(isTemplatesOpen) {
                if (isTemplatesOpen) onTemplatesOpened()
            }
            templatesMenu(isTemplatesOpen) {
                closeTemplates()
                onDismissRequest()
            }
        }
    }
}

@Composable
private fun NewNoteMenuIcon(icon: DrawableResource) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(NewNoteMenuIconSize)
    )
}

// Row composables

/** Shows one folder row in the sidebar tree, with its hover new-note button, right-click menu and its name menus. */
@Composable
fun SidebarFolderRow(
    folder: FolderEntity,
    level: Int,
    guideLines: TreeGuideLines = ROOT_TREE_GUIDE_LINES,
    isExpanded: Boolean,
    isSelected: Boolean,
    dragState: DesktopListDragState,
    menu: TreeSelectionMenu = SINGLE_ITEM_TREE_MENU,
    onClick: (SidebarClickModifiers) -> Unit,
    onToggleFavorite: () -> Unit = {},
    onAddNote: (NoteKind) -> Unit,
    onOpenTemplates: () -> Unit,
    templatesMenu: @Composable (isExpanded: Boolean, onDismiss: () -> Unit) -> Unit,
    onSubfolderNameSave: (subfolderId: String, name: String) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onNameMenuOpenChange: (isOpen: Boolean) -> Unit = {}
) {
    val rowId = HomeItemKey.forFolder(folder.folderId)
    val currentOnClick by rememberUpdatedState(onClick)

    var showContextMenu by remember { mutableStateOf(false) }
    var contextMenuOffset by remember { mutableStateOf(DpOffset.Zero) }
    var showAddNotePopup by remember { mutableStateOf(false) }
    var showAddSubfolderPopup by remember { mutableStateOf(false) }
    var showRenamePopup by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val rowStartPadding = SIDEBAR_BASE_START + INDENT_STEP * level

    val isInsertBefore = dragState.dragging &&
            dragState.dropTargetId == rowId &&
            dragState.dropPosition == DropInsertPosition.BEFORE

    val isInsertAfter = dragState.dragging &&
            dragState.dropTargetId == rowId &&
            dragState.dropPosition == DropInsertPosition.AFTER

    val isIntoTarget = dragState.dragging &&
            dragState.dropTargetId == rowId &&
            dragState.dropPosition == DropInsertPosition.INTO &&
            dragState.payload != "$DRAG_PREFIX_FOLDER${folder.folderId}"

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val hasOpenMenu = showContextMenu || showAddNotePopup || showRenamePopup || showAddSubfolderPopup
    val bgTarget: Color =
        if (isIntoTarget) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        else sidebarRowBackground(isActive = false, isSelected = isSelected, isHovered = isHovered || hasOpenMenu)
    val bgColor by animateColorAsState(bgTarget, RowColorSpec, label = "fbg_${folder.folderId}")

    val borderAlpha by animateFloatAsState(if (isIntoTarget) 1f else 0f, RowFloatSpec, label = "fborder_${folder.folderId}")
    val beforeAlpha by animateFloatAsState(if (isInsertBefore) 1f else 0f, tween(150, easing = FastOutSlowInEasing), label = "fbefore_${folder.folderId}")
    val afterAlpha  by animateFloatAsState(if (isInsertAfter)  1f else 0f, tween(150, easing = FastOutSlowInEasing), label = "fafter_${folder.folderId}")

    val shape = ROW_SHAPE

    val guideColor = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind { drawSidebarGuideLines(level, guideLines, guideColor) }
    ) {
        // Insert line above row
        if (beforeAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(2.dp)
                    .align(Alignment.TopCenter)
                    .clip(RoundedCornerShape(1.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = beforeAlpha))
                    .scale(scaleX = beforeAlpha, scaleY = 1f)
                    .zIndex(10f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = SIDEBAR_BASE_START + INDENT_STEP * level,
                    end = 8.dp,
                    top = ROW_VERTICAL_PADDING,
                    bottom = ROW_VERTICAL_PADDING
                )
                .clip(shape)
                .background(bgColor)
                .then(
                    if (borderAlpha > 0f) Modifier.border(
                        2.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = borderAlpha),
                        shape
                    ) else Modifier
                )
                .hoverable(interactionSource)
                .pointerInput(rowStartPadding) {
                    awaitEachGesture {
                        val press = awaitAnyPointerPress()

                        if (currentEvent.buttons.isSecondaryPressed) {
                            press.consume()
                            contextMenuOffset = with(density) {
                                DpOffset(rowStartPadding + press.position.x.toDp(), ROW_VERTICAL_PADDING + press.position.y.toDp())
                            }
                            showContextMenu = true
                            waitForUpOrCancellation()?.consume()
                            return@awaitEachGesture
                        }

                        if (currentEvent.buttons.isTertiaryPressed) return@awaitEachGesture

                        val pressedModifiers = currentEvent.keyboardModifiers
                        val up = waitForReleaseWithoutDragging(press.position) ?: return@awaitEachGesture
                        up.consume()
                        currentOnClick(
                            SidebarClickModifiers(
                                addToSelection = pressedModifiers.isCtrlPressed || pressedModifiers.isMetaPressed,
                                extendSelection = pressedModifiers.isShiftPressed
                            )
                        )
                    }
                }
                .heightIn(min = ROW_MIN_HEIGHT)
                .padding(horizontal = ROW_INNER_PADDING),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.width(ROW_ICON_LEADING_GAP))
            Box(Modifier.width(ROW_ICON_SLOT), contentAlignment = Alignment.Center) {
                AnimatedFolderIcon(
                    isExpanded = isExpanded,
                    tint = if (isIntoTarget) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = if (isHovered || isSelected) 0.9f else 0.6f),
                    modifier = Modifier.size(ROW_ICON_SIZE - 1.dp)
                )
            }
            Spacer(Modifier.width(ROW_LABEL_GAP))
            Text(
                text = shownFolderName(folder.name),
                style = sidebarRowTextStyle,
                fontWeight = FontWeight.Normal,
                color = if (isIntoTarget) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            when {
                isSelected -> SidebarTrailingCheck()
                isHovered && !dragState.dragging -> {
                    IconTooltip(text = stringResource(Res.string.desktop_new_note_in_folder)) {
                        SidebarHoverAction(painterResource(Res.drawable.plus), stringResource(Res.string.desktop_new_note_here)) { showAddNotePopup = true }
                    }
                    Spacer(Modifier.width(2.dp))
                }
            }

            Box {
                DesktopNewNoteMenu(
                    expanded = showAddNotePopup,
                    onDismissRequest = { showAddNotePopup = false },
                    onCreateNote = onAddNote,
                    onTemplatesOpened = onOpenTemplates,
                    templatesMenu = templatesMenu
                )
                EmberrDesktopMenu(expanded = showAddSubfolderPopup, onDismissRequest = { showAddSubfolderPopup = false }, modifier = Modifier.width(EmberrDesktopNameMenuWidth)) {
                    val newSubfolderId = remember { UUID.randomUUID().toString() }
                    DesktopNamePopup(
                        title = stringResource(Res.string.home_new_subfolder),
                        initialValue = "",
                        onNameSave = { name -> onSubfolderNameSave(newSubfolderId, name) },
                        onDone = { showAddSubfolderPopup = false },
                        onOpenChange = onNameMenuOpenChange
                    )
                }
                EmberrDesktopMenu(expanded = showRenamePopup, onDismissRequest = { showRenamePopup = false }, modifier = Modifier.width(EmberrDesktopNameMenuWidth)) {
                    DesktopNamePopup(
                        title = stringResource(Res.string.desktop_rename_folder),
                        initialValue = shownFolderName(folder.name),
                        onNameSave = onRename,
                        onDone = { showRenamePopup = false },
                        onOpenChange = onNameMenuOpenChange
                    )
                }
            }
        }

        // Right-click context menu, anchored at the exact press position
        Box(modifier = Modifier.offset(x = contextMenuOffset.x, y = contextMenuOffset.y)) {
            EmberrDesktopMenu(
                expanded = showContextMenu,
                onDismissRequest = { showContextMenu = false },
                offset = DpOffset.Zero
            ) {
                SidebarMenuItems {
                    if (menu.showRename) {
                        SidebarMenuItem(stringResource(Res.string.desktop_add_subfolder), Res.drawable.folder_plus) { showContextMenu = false; showAddSubfolderPopup = true }
                        SidebarMenuItem(stringResource(Res.string.home_rename), Res.drawable.pen) { showContextMenu = false; showRenamePopup = true }
                    }
                    SidebarMenuItem(menu.deleteLabel(), Res.drawable.trash, isDestructive = true) { showContextMenu = false; onDelete() }
                }
            }
        }

        // Insert line below row (last item)
        if (afterAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(2.dp)
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(1.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = afterAlpha))
                    .scale(scaleX = afterAlpha, scaleY = 1f)
                    .zIndex(10f)
            )
        }
    }
}

/** Shows one note row in the sidebar, with its favorite star, right-click menu with its Move to submenu, rename menu and copy prompt. */
@Composable
fun SidebarNoteRow(
    modifier: Modifier = Modifier,
    note: NoteMetadataEntity,
    level: Int,
    guideLines: TreeGuideLines = ROOT_TREE_GUIDE_LINES,
    isActive: Boolean,
    isSelected: Boolean,
    dragState: DesktopListDragState,
    menu: TreeSelectionMenu = SINGLE_ITEM_TREE_MENU,
    onClick: (SidebarClickModifiers) -> Unit,
    onOpenInSplitView: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit = {},
    onDuplicate: () -> Unit = {},
    moveDestinations: List<NoteDestination>,
    otherSpaceDestinations: List<NoteDestination>,
    onMoveTo: (NoteDestination) -> Unit,
    loadMovePlaces: suspend () -> NotePlaces,
    loadMoveTables: (suspend () -> List<TableDestination>)? = null,
    onMoveToTable: (TableDestination) -> Unit = {},
    onCopyToSpace: (NoteDestination) -> Unit,
    onRename: (String) -> Unit = {},
    onDelete: () -> Unit = {},
    rowKey: String = HomeItemKey.forNote(note.noteId),
    onNameMenuOpenChange: (isOpen: Boolean) -> Unit = {}
) {
    val currentOnClick by rememberUpdatedState(onClick)

    var showContextMenu by remember { mutableStateOf(false) }
    var contextMenuOffset by remember { mutableStateOf(DpOffset.Zero) }
    var showRenamePopup by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val rowStartPadding = SIDEBAR_BASE_START + INDENT_STEP * level

    val isInsertBefore = dragState.dragging &&
            dragState.dropTargetId == rowKey &&
            dragState.dropPosition == DropInsertPosition.BEFORE

    val isInsertAfter = dragState.dragging &&
            dragState.dropTargetId == rowKey &&
            dragState.dropPosition == DropInsertPosition.AFTER

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    var placeToCopyTo by remember { mutableStateOf<NoteDestination?>(null) }
    val moveOptions = NoteMoveOptions(
        choices = NoteDestinationChoices(
            moveDestinations = moveDestinations,
            currentDestination = if (menu.selectedCount == 1) moveDestinations.currentPlaceOf(listOf(note)) else null,
            otherSpaceDestinations = otherSpaceDestinations
        ),
        onMoveTo = onMoveTo,
        onCopyToSpace = onCopyToSpace,
        loadMovePlaces = loadMovePlaces,
        loadTables = loadMoveTables,
        onMoveToTable = onMoveToTable
    )
    val hasOpenMenu = showContextMenu || showRenamePopup || placeToCopyTo != null
    val bgTarget = sidebarRowBackground(isActive = isActive, isSelected = isSelected, isHovered = isHovered || hasOpenMenu)
    val bgColor by animateColorAsState(bgTarget, RowColorSpec, label = "nbg_${note.noteId}")

    val beforeAlpha by animateFloatAsState(if (isInsertBefore) 1f else 0f, tween(150, easing = FastOutSlowInEasing), label = "nbefore_${note.noteId}")
    val afterAlpha  by animateFloatAsState(if (isInsertAfter)  1f else 0f, tween(150, easing = FastOutSlowInEasing), label = "nafter_${note.noteId}")

    val guideColor = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind { drawSidebarGuideLines(level, guideLines, guideColor) }
    ) {
        if (beforeAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(2.dp)
                    .align(Alignment.TopCenter)
                    .clip(RoundedCornerShape(1.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = beforeAlpha))
                    .scale(scaleX = beforeAlpha, scaleY = 1f)
                    .zIndex(10f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = SIDEBAR_BASE_START + INDENT_STEP * level,
                    end = 8.dp,
                    top = ROW_VERTICAL_PADDING,
                    bottom = ROW_VERTICAL_PADDING
                )
                .clip(ROW_SHAPE)
                .background(bgColor)
                .hoverable(interactionSource)
                .pointerInput(rowStartPadding) {
                    awaitEachGesture {
                        val press = awaitAnyPointerPress()

                        if (currentEvent.buttons.isSecondaryPressed) {
                            press.consume()
                            contextMenuOffset = with(density) {
                                DpOffset(rowStartPadding + press.position.x.toDp(), ROW_VERTICAL_PADDING + press.position.y.toDp())
                            }
                            showContextMenu = true
                            waitForUpOrCancellation()?.consume()
                            return@awaitEachGesture
                        }

                        if (currentEvent.buttons.isTertiaryPressed) return@awaitEachGesture

                        val pressedModifiers = currentEvent.keyboardModifiers
                        val up = waitForReleaseWithoutDragging(press.position) ?: return@awaitEachGesture
                        up.consume()
                        currentOnClick(
                            SidebarClickModifiers(
                                addToSelection = pressedModifiers.isCtrlPressed || pressedModifiers.isMetaPressed,
                                extendSelection = pressedModifiers.isShiftPressed
                            )
                        )
                    }
                }
                .heightIn(min = ROW_MIN_HEIGHT)
                .padding(horizontal = ROW_INNER_PADDING),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.width(ROW_ICON_LEADING_GAP))
            Box(Modifier.width(ROW_ICON_SLOT), contentAlignment = Alignment.Center) {
                if (!note.icon.isNullOrEmpty()) {
                    NoteIconView(savedIcon = note.icon, iconSize = 18.dp) { emoji ->
                        Text(text = emoji, fontSize = 18.sp, textAlign = TextAlign.Center)
                    }
                } else {
                    Icon(
                        painterResource(if (note.kind == NoteKind.CANVAS) Res.drawable.group else Res.drawable.file_text),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(
                            alpha = if (isActive || isHovered || isSelected) 0.9f else 0.55f
                        ),
                        modifier = Modifier.size(ROW_ICON_SIZE)
                    )
                }
            }
            Spacer(Modifier.width(ROW_LABEL_GAP))
            Text(
                text = shownNoteTitle(note.title),
                style = sidebarRowTextStyle,
                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isActive) 1f else 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            when {
                isSelected -> SidebarTrailingCheck()
                note.isFavorite -> {
                    Icon(
                        painterResource(Res.drawable.star),
                        contentDescription = stringResource(Res.string.home_favorite),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        modifier = Modifier.padding(end = 6.dp).size(14.dp)
                    )
                }
            }

            Box {
                EmberrDesktopMenu(expanded = showRenamePopup, onDismissRequest = { showRenamePopup = false }, modifier = Modifier.width(EmberrDesktopNameMenuWidth)) {
                    DesktopNamePopup(
                        title = stringResource(Res.string.desktop_rename_note),
                        initialValue = note.title,
                        onNameSave = onRename,
                        onDone = { showRenamePopup = false },
                        onOpenChange = onNameMenuOpenChange
                    )
                }
            }
        }

        // Right-click context menu, anchored at the exact press position
        Box(modifier = Modifier.offset(x = contextMenuOffset.x, y = contextMenuOffset.y)) {
            EmberrDesktopMenu(
                expanded = showContextMenu,
                onDismissRequest = { showContextMenu = false },
                offset = DpOffset.Zero
            ) {
                SidebarMenuItems {
                    val showsNoteOnlyActions = menu.showNoteOnlyActions && note.canBeDuplicated()
                    val showsNoteActions = menu.showRename || menu.showFavorite || showsNoteOnlyActions
                    val hasItemsAboveDelete = onOpenInSplitView != null || showsNoteActions
                    if (onOpenInSplitView != null) {
                        SidebarMenuItem(stringResource(Res.string.desktop_split_view), Res.drawable.sidebar) { showContextMenu = false; onOpenInSplitView() }
                        if (showsNoteActions) EmberrDesktopMenuDivider()
                    }
                    if (menu.showRename) {
                        SidebarMenuItem(stringResource(Res.string.home_rename), Res.drawable.pen) { showContextMenu = false; showRenamePopup = true }
                    }
                    if (menu.showFavorite) {
                        val favoriteIcon = if (menu.makeFavorite) Res.drawable.star_outline else Res.drawable.star
                        SidebarMenuItem(menu.shortFavoriteLabel(), favoriteIcon) { showContextMenu = false; onToggleFavorite() }
                    }
                    if (showsNoteOnlyActions) {
                        SidebarMenuItem(stringResource(Res.string.home_duplicate), Res.drawable.copy) { showContextMenu = false; onDuplicate() }
                        NoteMoveDesktopSubmenu(
                            moveOptions,
                            onCloseMenu = { showContextMenu = false },
                            onPickInOtherSpace = { destination -> placeToCopyTo = destination }
                        )
                    }
                    if (hasItemsAboveDelete) EmberrDesktopMenuDivider()
                    SidebarMenuItem(menu.deleteLabel(), Res.drawable.trash, isDestructive = true) { showContextMenu = false; onDelete() }
                    if (menu.selectedCount == 1) {
                        EmberrDesktopMenuDivider()
                        EmberrDesktopMenuSectionHeading(dateAndTimePhrase(Res.string.home_last_edited_at, note.lastEditedAtForDisplay()))
                        EmberrDesktopMenuSectionHeading(dateAndTimePhrase(Res.string.home_created_at, note.createdAt))
                    }
                }
            }
            CopyToOtherSpaceDialog(place = placeToCopyTo, onDismiss = { placeToCopyTo = null }, onCopy = moveOptions.onCopyToSpace)
        }

        if (afterAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(2.dp)
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(1.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = afterAlpha))
                    .scale(scaleX = afterAlpha, scaleY = 1f)
                    .zIndex(10f)
            )
        }
    }
}

private fun DrawScope.drawSidebarGuideLines(level: Int, guideLines: TreeGuideLines, color: Color) {
    if (level == 0) return

    val indentStep = INDENT_STEP.toPx()
    val guideColumnStart = GUIDE_COLUMN_START.toPx()
    val lineWidth = GUIDE_WIDTH.toPx()

    guideLines.ancestorVerticalLines.forEachIndexed { depth, isVisible ->
        if (!isVisible) return@forEachIndexed
        val x = depth * indentStep + guideColumnStart
        drawLine(
            color = color,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = lineWidth,
            cap = StrokeCap.Round
        )
    }

    val elbowX = (level - 1) * indentStep + guideColumnStart
    val middleY = size.height / 2f
    val rowBackgroundStartX = level * indentStep + SIDEBAR_BASE_START.toPx() - GUIDE_END_GAP.toPx()
    val cornerRadius = minOf(GUIDE_CORNER.toPx(), middleY, rowBackgroundStartX - elbowX)

    if (!guideLines.isLastChildOfParent) {
        drawLine(
            color = color,
            start = Offset(elbowX, 0f),
            end = Offset(elbowX, size.height),
            strokeWidth = lineWidth,
            cap = StrokeCap.Round
        )
    }

    val elbowStartY = if (guideLines.isLastChildOfParent) 0f else middleY - cornerRadius
    val elbow = Path().apply {
        moveTo(elbowX, elbowStartY)
        lineTo(elbowX, middleY - cornerRadius)
        quadraticTo(elbowX, middleY, elbowX + cornerRadius, middleY)
        lineTo(rowBackgroundStartX, middleY)
    }
    drawPath(path = elbow, color = color, style = Stroke(width = lineWidth, cap = StrokeCap.Round))
}

@Composable
fun SidebarSectionHeader(
    title: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val chevronAlpha by animateFloatAsState(if (isHovered) 0.8f else 0.6f, RowFloatSpec, label = "header_chevron_$title")
    val chevronRotation by animateFloatAsState(if (isExpanded) 0f else -90f, ChevronSpec, label = "header_turn_$title")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .hoverable(interactionSource)
            .padding(start = ROW_ICON_START, end = 10.dp)
            .padding(top = 26.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .sidebarNoRippleClickable { onToggle() }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(Res.string.desktop_toggle_section, title),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = chevronAlpha),
                modifier = Modifier.padding(start = 2.dp).size(22.dp).rotate(chevronRotation)
            )
        }
        if (trailing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                content = trailing
            )
        }
    }
}

@Composable
private fun Modifier.sidebarHoverActionSurface(interactionSource: MutableInteractionSource, isHovered: Boolean, onClick: () -> Unit): Modifier {
    val background by animateColorAsState(
        if (isHovered) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f) else Color.Transparent,
        RowColorSpec,
        label = "hover_action_bg"
    )
    return this
        .size(30.dp)
        .clip(RoundedCornerShape(7.dp))
        .background(background)
        .hoverable(interactionSource)
        .sidebarNoRippleClickable { onClick() }
}

@Composable
private fun SidebarHoverAction(painter: Painter, description: String, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    Box(
        modifier = Modifier.sidebarHoverActionSurface(interactionSource, isHovered, onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painter,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isHovered) 0.95f else 0.6f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/** Shows the ticked rounded checkbox at the end of a selected sidebar row, like selected database cards. */
@Composable
private fun SidebarTrailingCheck() {
    EmberrCheckbox(
        checked = true,
        onCheckedChange = null,
        contentDescription = stringResource(Res.string.home_selected),
        modifier = Modifier.padding(end = 2.dp)
    )
}

private val SidebarMenuWidth = 220.dp

/** Holds a sidebar right-click menu's rows at the sidebar menu width. */
@Composable
internal fun SidebarMenuItems(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.width(SidebarMenuWidth),
        content = content
    )
}

/** One sidebar menu row with an icon, in red when destructive and faded when disabled, sized like the shared desktop menu rows. */
@Composable
internal fun SidebarMenuItem(
    text: String,
    icon: DrawableResource,
    isDestructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val baseColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val contentColor = if (enabled) baseColor else baseColor.copy(alpha = 0.38f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(EmberrDesktopMenuRowOuterPadding)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(EmberrDesktopMenuRowInnerPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmberrMenuIcon(icon, tint = contentColor)
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = contentColor)
    }
}

@Composable
fun SidebarEmptyNotesHint(
    onCreateNote: () -> Unit,
    onCreateFolder: () -> Unit
) {
    val mutedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
    val actionColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ROW_ICON_START, end = 10.dp, top = 6.dp, bottom = 8.dp)
    ) {
        Text(
            text = stringResource(Res.string.desktop_empty_space),
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            phraseParts(stringResource(Res.string.desktop_empty_space_start_with_note_or_folder)).forEach { part ->
                when (part) {
                    is PhrasePart.Words -> Text(
                        text = part.text,
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor
                    )
                    is PhrasePart.Slot -> Text(
                        text = stringResource(if (part.number == 1) Res.string.desktop_empty_space_a_note else Res.string.home_empty_space_a_folder),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = actionColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .sidebarNoRippleClickable(if (part.number == 1) onCreateNote else onCreateFolder)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
