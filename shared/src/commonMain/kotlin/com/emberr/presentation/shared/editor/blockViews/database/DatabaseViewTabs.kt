// The database block's view tabs: switching, renaming, reordering, deleting and adding views.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.layout.horizontalScrollFromBackAndForwardButtons
import com.emberr.presentation.shared.components.menus.EmberrDesktopNameMenuContent
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.domain.database.activeView
import com.emberr.domain.database.allViews
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.DatabaseViewType
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.drag.ViewPillDragState
import com.emberr.presentation.shared.components.drag.ViewPillSpan
import com.emberr.presentation.shared.components.drag.dropKeepsViewInPlace
import com.emberr.presentation.shared.components.drag.viewDropLine
import com.emberr.presentation.shared.components.drag.viewPillDragGesture
import com.emberr.presentation.shared.components.drag.viewToDropBefore
import com.emberr.presentation.shared.editor.GlobalEditorState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.kanban
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.table
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.unordered_list
import emberr.shared.generated.resources.widget
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.database_add_view
import emberr.shared.generated.resources.database_delete_view
import emberr.shared.generated.resources.database_rename
import emberr.shared.generated.resources.database_rename_view
import emberr.shared.generated.resources.database_view_name
import org.jetbrains.compose.resources.stringResource
import com.emberr.ui.theme.paperGrainIgnoresScrollInside
import emberr.shared.generated.resources.timeline

private val ViewPillHorizontalPadding = 12.dp
private val ViewPillVerticalPadding = 6.dp

/** Returns the icon shown beside a view of this type in the view tabs and menus. */
internal fun DatabaseViewType.iconResource(): DrawableResource = when (this) {
    DatabaseViewType.TABLE -> Res.drawable.table
    DatabaseViewType.GALLERY -> Res.drawable.widget
    DatabaseViewType.BOARD -> Res.drawable.kanban
    DatabaseViewType.LIST -> Res.drawable.unordered_list
    DatabaseViewType.CALENDAR -> Res.drawable.calendar
    DatabaseViewType.TIMELINE -> Res.drawable.timeline
}

@Composable
internal fun DatabaseViewTabs(
    block: DatabaseBlock,
    editor: DatabaseBlockEditor,
    inSelectionMode: Boolean,
    isLocked: Boolean,
    runAfterKeyboardCloses: (() -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val views = block.allViews()
    val activeViewId = block.activeView().id
    val viewIds = views.map { it.id }
    val latestViewIds by rememberUpdatedState(viewIds)
    val dragState = remember { ViewPillDragState() }
    val dropLineColor = MaterialTheme.colorScheme.primary
    val scrollState = rememberScrollState()
    var viewportWidth by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    LaunchedEffect(dragState.isDragging) {
        if (!dragState.isDragging) return@LaunchedEffect
        val edgeWidthPx = with(density) { ColumnAutoScrollEdgeWidth.toPx() }
        val maxStepPx = with(density) { ColumnAutoScrollMaxStep.toPx() }
        while (true) {
            withFrameNanos { }
            val pointerInViewport = dragState.pointerX - scrollState.value
            val step = edgeAutoScrollStep(pointerInViewport, viewportWidth.toFloat(), edgeWidthPx, maxStepPx)
            if (step != 0f) dragState.shiftPointerBy(scrollState.scrollBy(step))
        }
    }

    fun dropDraggedView() {
        val draggedViewId = dragState.draggedViewId ?: return
        val viewIdsNow = latestViewIds
        val beforeViewId = viewToDropBefore(viewIdsNow, dragState.pillSpans, dragState.pointerX)
        dragState.reset()
        if (!dropKeepsViewInPlace(viewIdsNow, draggedViewId, beforeViewId)) {
            editor.moveViewBefore(block.id, draggedViewId, beforeViewId)
        }
    }

    Row(
        modifier = modifier
            .onSizeChanged { viewportWidth = it.width }
            .horizontalScrollFromBackAndForwardButtons(scrollState, movesPaperGrain = false)
            .paperGrainIgnoresScrollInside()
            .horizontalScroll(scrollState)
            .viewDropLine(dragState, viewIds, dropLineColor),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        views.forEach { view ->
            key(view.id) {
                DatabaseViewTab(
                    block = block,
                    view = view,
                    isActive = view.id == activeViewId,
                    canDelete = views.size > 1,
                    enabled = !inSelectionMode,
                    canEdit = !isLocked,
                    dragState = dragState,
                    onDrop = ::dropDraggedView,
                    editor = editor,
                    runAfterKeyboardCloses = runAfterKeyboardCloses
                )
            }
        }
        if (!isLocked) {
            DatabaseAddViewButton(block = block, enabled = !inSelectionMode, editor = editor, runAfterKeyboardCloses = runAfterKeyboardCloses)
        }
    }
}

/** Shows one view's tab: tapping switches to it, and the active tab opens its menu to rename or delete it, or it can be dragged to reorder. */
@Composable
private fun DatabaseViewTab(
    block: DatabaseBlock,
    view: DatabaseView,
    isActive: Boolean,
    canDelete: Boolean,
    enabled: Boolean,
    canEdit: Boolean,
    dragState: ViewPillDragState,
    onDrop: () -> Unit,
    editor: DatabaseBlockEditor,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    var showsRenameSheet by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()
    val viewName = view.shownName()
    val color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
    val openMenu = {
        if (canEdit) {
            if (isDesktopPlatform) runAfterKeyboardCloses { showMenu = true } else showMenu = true
        }
    }
    val latestOpenMenu by rememberUpdatedState(openMenu)
    val latestOnDrop by rememberUpdatedState(onDrop)
    val isDragged = dragState.draggedViewId == view.id
    val pillBackground = when {
        isDragged -> draggedColumnBackground()
        isActive -> MaterialTheme.colorScheme.surface
        else -> Color.Transparent
    }

    // Clears the pointer-over-tab flag when this tab leaves or is disabled, so it never stays stuck on.
    DisposableEffect(enabled) {
        onDispose { GlobalEditorState.isPointerOverDatabaseViewPill = false }
    }

    Box(
        modifier = Modifier
            .then(if (isDesktopPlatform) Modifier else Modifier.mobileMenuArea(menuAnchor))
            .onPlaced { coordinates ->
                val pillLeft = coordinates.positionInParent().x
                val span = ViewPillSpan(left = pillLeft, right = pillLeft + coordinates.size.width)
                if (dragState.pillSpans[view.id] != span) dragState.pillSpans[view.id] = span
            }
            .zIndex(if (isDragged) 1f else 0f)
            .viewPillDragGesture(
                dragState = dragState,
                viewId = view.id,
                isEnabled = enabled && canEdit,
                onDrop = { latestOnDrop() },
                onLongPressWithoutDrag = { latestOpenMenu() }
            )
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer { translationX = dragState.offsetOf(view.id) }
                .then(if (isDesktopPlatform) Modifier else Modifier.mobileMenuTrigger(menuAnchor))
                .clip(RoundedCornerShape(8.dp))
                .background(pillBackground)
                .then(
                    if (isDesktopPlatform && enabled) {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    when (event.type) {
                                        PointerEventType.Enter -> GlobalEditorState.isPointerOverDatabaseViewPill = true
                                        PointerEventType.Exit -> GlobalEditorState.isPointerOverDatabaseViewPill = false
                                        PointerEventType.Press -> if (event.buttons.isSecondaryPressed) {
                                            event.changes.forEach { it.consume() }
                                            latestOpenMenu()
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                .clickable(enabled = enabled) {
                    if (!isActive) editor.showView(block.id, view.id) else openMenu()
                }
                .padding(horizontal = ViewPillHorizontalPadding, vertical = ViewPillVerticalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painter = painterResource(view.type.iconResource()), contentDescription = null, tint = databaseInlineIconTint(mobileTint = color), modifier = Modifier.size(DatabaseInlineIconSize))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = view.shownName(),
                style = if (isDesktopPlatform) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.labelSmall,
                color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                maxLines = 1
            )
        }

        DatabaseActionsMenu(
            anchor = menuAnchor,
            expanded = showMenu,
            title = viewName,
            onDismiss = { showMenu = false }
        ) { closeAnd ->
            if (isDesktopPlatform) {
                DatabaseMenuLayer(
                    title = stringResource(Res.string.database_rename_view),
                    showsCloseButton = false,
                    anchor = { openLayer ->
                        DatabaseMenuOption(label = stringResource(Res.string.database_rename), icon = { DatabaseOptionIcon(Res.drawable.pen) }, onClick = openLayer)
                    }
                ) { closeLayerAnd ->
                    EmberrDesktopNameMenuContent(
                        title = stringResource(Res.string.database_rename_view),
                        initialName = viewName,
                        placeholder = stringResource(Res.string.database_view_name),
                        onNameSave = { name -> editor.renameView(block.id, view.id, name) },
                        onDone = { closeLayerAnd { closeAnd { } } }
                    )
                }
            } else {
                DatabaseMenuOption(
                    label = stringResource(Res.string.database_rename),
                    icon = { DatabaseOptionIcon(Res.drawable.pen) },
                    onClick = { closeAnd { showsRenameSheet = true } }
                )
            }
            if (canDelete) {
                DatabaseMenuOption(
                    label = stringResource(Res.string.database_delete_view),
                    icon = { DatabaseOptionIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
                    labelColor = MaterialTheme.colorScheme.error,
                    onClick = { closeAnd { editor.deleteView(block.id, view.id) } }
                )
            }
        }

        if (!isDesktopPlatform) {
            DatabaseMenu(
                expanded = showsRenameSheet,
                title = stringResource(Res.string.database_rename_view),
                onDismiss = { showsRenameSheet = false },
                showsCloseButton = false
            ) { closeAnd ->
                DatabaseRenameViewPage(
                    currentName = viewName,
                    onCancel = { closeAnd { } },
                    onRename = { name -> closeAnd { editor.renameView(block.id, view.id, name) } }
                )
            }
        }
    }
}

@Composable
private fun DatabaseRenameViewPage(currentName: String, onCancel: () -> Unit, onRename: (String) -> Unit) {
    var name by remember { mutableStateOf(currentName) }
    val saveName = { if (name.isNotBlank()) onRename(name.trim()) }

    DatabaseMenuContent {
        EmberrTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = stringResource(Res.string.database_view_name),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            onSubmit = saveName
        )
    }
    DatabaseMenuButtons(
        cancelText = stringResource(Res.string.common_cancel),
        onCancel = onCancel,
        confirmText = stringResource(Res.string.common_save),
        onConfirm = saveName
    )
}

@Composable
private fun DatabaseAddViewButton(
    block: DatabaseBlock,
    enabled: Boolean,
    editor: DatabaseBlockEditor,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()

    Box(modifier = if (isDesktopPlatform) Modifier else Modifier.mobileMenuArea(menuAnchor)) {
        IconTooltip(text = stringResource(Res.string.database_add_view)) {
            Icon(
                painter = painterResource(Res.drawable.plus),
                contentDescription = stringResource(Res.string.database_add_view),
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier
                    .then(
                        if (isDesktopPlatform || !enabled) {
                            Modifier
                        } else {
                            Modifier
                                .mobileMenuTrigger(menuAnchor)
                                .opensMobileMenuOnHold(menuAnchor) { showMenu = true }
                        }
                    )
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        enabled = enabled,
                        interactionSource = null,
                        indication = if (isDesktopPlatform) LocalIndication.current else null
                    ) { if (isDesktopPlatform) runAfterKeyboardCloses { showMenu = true } else showMenu = true }
                    .padding(6.dp)
                    .size(16.dp)
            )
        }

        DatabaseActionsMenu(
            anchor = menuAnchor,
            expanded = showMenu,
            title = stringResource(Res.string.database_add_view),
            onDismiss = { showMenu = false }
        ) { closeAnd ->
            DatabaseViewType.entries.forEach { type ->
                DatabaseMenuOption(
                    label = type.displayName(),
                    icon = { DatabaseOptionIcon(type.iconResource()) },
                    onClick = { closeAnd { editor.addView(block.id, type) } }
                )
            }
        }
    }
}
