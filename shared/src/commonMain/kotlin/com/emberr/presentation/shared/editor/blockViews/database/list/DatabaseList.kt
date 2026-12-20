// The List view of a database block: one line per row, with its shown properties and a row menu opened by a right-click or a phone long press, optionally under group headings, reordered by dragging with a glide and slide into place.
package com.emberr.presentation.shared.editor.blockViews.database.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.database.DatabaseBoardGroup
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.listGroupColumn
import com.emberr.domain.database.rowWithId
import com.emberr.domain.database.visibleColumns
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.tagPoolKey
import com.emberr.domain.model.valueTypeOf
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.drag.GestureCoordinates
import com.emberr.presentation.shared.components.drag.dragGesture
import com.emberr.presentation.shared.components.drag.longPressWithoutDrag
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.components.controls.EmberrCheckboxDefaultSize
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBoardGroupLabel
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDividerLine
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseInlineIconSize
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowIcon
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenu
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenuAtPlace
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowDropLine
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowSelection
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowValue
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemShadowElevation
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemZIndex
import com.emberr.presentation.shared.editor.blockViews.database.rows.RowGutterState
import com.emberr.presentation.shared.editor.blockViews.database.RowReorderDragState
import com.emberr.presentation.shared.editor.blockViews.database.displayLabelOf
import com.emberr.presentation.shared.editor.blockViews.database.draggedSourceAlpha
import com.emberr.presentation.shared.editor.blockViews.database.rows.phoneRowMenuArea
import com.emberr.presentation.shared.editor.blockViews.database.rows.rememberDatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.rememberGroupCalculationLabel
import com.emberr.presentation.shared.editor.blockViews.database.rows.reportsPressPlace
import com.emberr.presentation.shared.editor.blockViews.database.rememberRowGroups
import com.emberr.presentation.shared.editor.blockViews.database.rememberVerticalDragAutoScroll
import com.emberr.presentation.shared.editor.blockViews.database.rows.reportsRowHover
import com.emberr.presentation.shared.editor.blockViews.database.rows.selectedRowHighlight
import com.emberr.presentation.shared.editor.blockViews.database.showsValueAt
import com.emberr.presentation.shared.editor.blockViews.database.rows.slidesToNewPlace
import com.emberr.presentation.shared.editor.blockViews.database.verticalDragAutoScroll
import com.emberr.presentation.shared.editor.blockViews.opensMenuOnRightClick
import kotlin.math.roundToInt

private val ListRowShape = RoundedCornerShape(8.dp)
internal val ListRowMinHeight = if (isDesktopPlatform) 36.dp else 44.dp
private val ListRowHorizontalPadding = 8.dp
private val ListRowVerticalPadding = if (isDesktopPlatform) 4.dp else 8.dp
private val ListIconGap = 8.dp
private val ListValueGap = 16.dp
private val ListTitleToValuesGap = 12.dp
private val ListNumberWidth = 96.dp
private val ListGroupGap = 12.dp
private val ListGroupHeadingVerticalPadding = 4.dp
private val ListGroupHeadingGap = 8.dp
private val ListValuesBelowTitleGap = 4.dp

/** Shows the rows as a list, grouped under headings when the view has a Group by column. */
@Composable
internal fun DatabaseList(
    block: DatabaseBlock,
    view: DatabaseView,
    rows: List<DatabaseRow>,
    inSelectionMode: Boolean,
    canReorder: Boolean,
    dragState: RowReorderDragState,
    gutterState: RowGutterState,
    editor: DatabaseBlockEditor,
    rowSelection: DatabaseRowSelection,
    onOpenRow: (String) -> Unit,
    onDrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val groupColumn = block.listGroupColumn(view)
    if (groupColumn == null) {
        DatabaseUngroupedList(
            block = block,
            view = view,
            shownRows = rows,
            inSelectionMode = inSelectionMode,
            canReorder = canReorder,
            dragState = dragState,
            gutterState = gutterState,
            editor = editor,
            rowSelection = rowSelection,
            onOpenRow = onOpenRow,
            onDrop = onDrop,
            modifier = modifier
        )
    } else {
        DatabaseGroupedList(
            block = block,
            view = view,
            rows = rows,
            groupColumn = groupColumn,
            inSelectionMode = inSelectionMode,
            editor = editor,
            rowSelection = rowSelection,
            onOpenRow = onOpenRow,
            modifier = modifier
        )
    }
}

/** Shows [shownRows] in one list that can be reordered by dragging with [dragState], the dropped row gliding and the others sliding into their new places. */
@Composable
private fun DatabaseUngroupedList(
    block: DatabaseBlock,
    view: DatabaseView,
    shownRows: List<DatabaseRow>,
    inSelectionMode: Boolean,
    canReorder: Boolean,
    dragState: RowReorderDragState,
    gutterState: RowGutterState,
    editor: DatabaseBlockEditor,
    rowSelection: DatabaseRowSelection,
    onOpenRow: (String) -> Unit,
    onDrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var listOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val autoScroll = rememberVerticalDragAutoScroll(isDragging = dragState.isDragging, pointerInRoot = { dragState.pointerInRoot })
    val shownRowIds = remember(shownRows) { shownRows.map { it.noteId } }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalDragAutoScroll(autoScroll)
            .onGloballyPositioned { coordinates -> listOriginInRoot = coordinates.positionInRoot() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            shownRows.forEachIndexed { rowIndex, row ->
                key(row.noteId) {
                    Column(modifier = Modifier.fillMaxWidth().slidesToNewPlace()) {
                        if (rowIndex > 0) DatabaseDividerLine()
                        DatabaseDraggableListRow(
                            block = block,
                            view = view,
                            row = row,
                            inSelectionMode = inSelectionMode,
                            canReorder = canReorder,
                            dragState = dragState,
                            gutterState = gutterState,
                            editor = editor,
                            shownRowIds = shownRowIds,
                            rowSelection = rowSelection,
                            onOpen = { onOpenRow(row.noteId) },
                            onDrop = onDrop
                        )
                    }
                }
            }
        }

        DatabaseRowDropLine(rows = shownRows, dragState = dragState, originInRoot = listOriginInRoot)

        val liftedRow = shownRows.rowWithId(dragState.liftedRowNoteId)
        if (liftedRow != null) {
            val liftedBounds = dragState.shownLiftedBoundsInRoot()
            val rowOffset = liftedBounds.topLeft - listOriginInRoot
            DatabaseListRow(
                block = block,
                view = view,
                row = liftedRow,
                inSelectionMode = true,
                onOpen = {},
                modifier = Modifier
                    .zIndex(DraggedItemZIndex)
                    .offset { IntOffset(rowOffset.x.roundToInt(), rowOffset.y.roundToInt()) }
                    .size(with(density) { liftedBounds.width.toDp() }, with(density) { liftedBounds.height.toDp() })
                    .alpha(dragState.liftedAlpha)
                    .shadow(elevation = DraggedItemShadowElevation, shape = ListRowShape)
                    .background(MaterialTheme.colorScheme.surface, ListRowShape)
            )
        }
    }
}

/** Shows one list row that reports where it sits and when the mouse is over it, can be picked up to reorder, opens its menu when a phone long press ends without dragging and hides while its dropped copy glides onto it. */
@Composable
private fun DatabaseDraggableListRow(
    block: DatabaseBlock,
    view: DatabaseView,
    row: DatabaseRow,
    inSelectionMode: Boolean,
    canReorder: Boolean,
    dragState: RowReorderDragState,
    gutterState: RowGutterState,
    editor: DatabaseBlockEditor,
    shownRowIds: List<String>,
    rowSelection: DatabaseRowSelection,
    onOpen: () -> Unit,
    onDrop: () -> Unit
) {
    val gestureCoordinates = remember { GestureCoordinates() }
    val latestOnDrop by rememberUpdatedState(onDrop)
    val isBeingDragged = dragState.draggedRowNoteId == row.noteId
    val isSettling = dragState.isSettling(row.noteId)
    val menuState = rememberDatabaseRowMenuState()

    // Forgets this row's place when it leaves the list, so a drop never lands next to a row that is gone.
    DisposableEffect(row.noteId) {
        onDispose { dragState.rowBoundsInRoot.remove(row.noteId) }
    }

    DatabaseListRowWithMenu(
        block = block,
        view = view,
        row = row,
        inSelectionMode = inSelectionMode,
        editor = editor,
        shownRowIds = shownRowIds,
        rowSelection = rowSelection,
        onOpen = onOpen,
        menuState = menuState,
        modifier = Modifier
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInRoot()
                gestureCoordinates.coordinates = coordinates
                dragState.rowBoundsInRoot[row.noteId] = bounds
                gutterState.onRowMoved(row.noteId, bounds.top)
                if (isSettling) dragState.glide.landingBoundsInRoot = bounds
            }
            .alpha(draggedSourceAlpha(isBeingDragged, isSettling))
            .reportsRowHover(row.noteId, gutterState),
        gestureModifier = Modifier.dragGesture(
            key = row.noteId,
            isEnabled = canReorder,
            gestureCoordinates = gestureCoordinates,
            onStart = { pointerInRoot, pointerInRow, rowSize -> dragState.startDrag(row.noteId, pointerInRoot, pointerInRow, rowSize) },
            onMove = { dragState.pointerInRoot = it },
            onDrop = { latestOnDrop() },
            onCancel = { dragState.reset() },
            onLongPressWithoutDrag = if (inSelectionMode || rowSelection.isSelecting) null else ({ menuState.showsMenu = true })
        )
    )
}

/** Shows the rows under one heading per group, skipping groups with no rows; on phones a long press on a row that ends without moving opens its menu. */
@Composable
private fun DatabaseGroupedList(
    block: DatabaseBlock,
    view: DatabaseView,
    rows: List<DatabaseRow>,
    groupColumn: DatabaseColumnTarget,
    inSelectionMode: Boolean,
    editor: DatabaseBlockEditor,
    rowSelection: DatabaseRowSelection,
    onOpenRow: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val valueType = block.valueTypeOf(groupColumn) ?: return
    val tagPoolKey = groupColumn.tagPoolKey
    val allGroups = rememberRowGroups(rows, groupColumn, valueType, view.dateGrouping, editor)
    val groups = remember(allGroups) { allGroups.filter { group -> group.rows.isNotEmpty() } }
    val shownRowIds = remember(rows) { rows.map { it.noteId } }
    val columnLabel = block.displayLabelOf(groupColumn)
    val calculationLabel = rememberGroupCalculationLabel(block, view)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
        groups.forEach { group ->
            key(group.key) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    DatabaseListGroupHeading(
                        group = group,
                        columnLabel = columnLabel,
                        tagPoolKey = tagPoolKey,
                        calculationLabel = calculationLabel(group.rows)
                    )
                    group.rows.forEachIndexed { rowIndex, row ->
                        key(row.noteId) {
                            if (rowIndex > 0) DatabaseDividerLine()
                            val menuState = rememberDatabaseRowMenuState()
                            val holdModifier = if (inSelectionMode || rowSelection.isSelecting) {
                                Modifier
                            } else {
                                Modifier.longPressWithoutDrag(key = row.noteId) { menuState.showsMenu = true }
                            }
                            DatabaseListRowWithMenu(
                                block = block,
                                view = view,
                                row = row,
                                inSelectionMode = inSelectionMode,
                                editor = editor,
                                shownRowIds = shownRowIds,
                                rowSelection = rowSelection,
                                onOpen = { onOpenRow(row.noteId) },
                                menuState = menuState,
                                gestureModifier = holdModifier
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Shows a group's label, its row count and its calculation, if the view has one. */
@Composable
private fun DatabaseListGroupHeading(
    group: DatabaseBoardGroup,
    columnLabel: String,
    tagPoolKey: String?,
    calculationLabel: String?
) {
    Row(
        modifier = Modifier.padding(horizontal = ListRowHorizontalPadding, vertical = ListGroupHeadingVerticalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f, fill = false)) {
            DatabaseBoardGroupLabel(value = group.value, columnLabel = columnLabel, tagPoolKey = tagPoolKey)
        }
        Spacer(modifier = Modifier.width(ListGroupHeadingGap))
        Text(text = group.rows.size.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
        if (calculationLabel != null) {
            Spacer(modifier = Modifier.width(ListGroupHeadingGap))
            Text(
                text = calculationLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Shows one row with its row menu, opened at a right-click on desktop or over the row on phones; a click selects it while [rowSelection] is selecting. */
@Composable
private fun DatabaseListRowWithMenu(
    block: DatabaseBlock,
    view: DatabaseView,
    row: DatabaseRow,
    inSelectionMode: Boolean,
    editor: DatabaseBlockEditor,
    shownRowIds: List<String>,
    rowSelection: DatabaseRowSelection,
    onOpen: () -> Unit,
    menuState: DatabaseRowMenuState,
    modifier: Modifier = Modifier,
    gestureModifier: Modifier = Modifier
) {
    var menuPlace by remember { mutableStateOf(IntOffset.Zero) }
    val onRowClick: () -> Unit = {
        if (rowSelection.isSelecting) rowSelection.toggle(row.noteId) else onOpen()
    }
    val isSelected = rowSelection.isSelected(row.noteId)
    Box(modifier = modifier.phoneRowMenuArea(menuState)) {
        DatabaseListRow(
            block = block,
            view = view,
            row = row,
            inSelectionMode = inSelectionMode,
            onOpen = onRowClick,
            showsSelectionTick = rowSelection.isSelecting,
            isSelected = isSelected,
            modifier = Modifier
                .selectedRowHighlight(isSelected, ListRowShape)
                .reportsPressPlace { pressPlace -> menuPlace = pressPlace }
                .opensMenuOnRightClick(isEnabled = !inSelectionMode && !rowSelection.isSelecting) { menuState.showsMenu = true },
            gestureModifier = gestureModifier
        )
        DatabaseRowMenuAtPlace(place = if (isDesktopPlatform) menuPlace else IntOffset.Zero) {
            DatabaseRowMenu(
                block = block,
                row = row,
                editor = editor,
                menuState = menuState,
                shownRowIds = shownRowIds,
                onOpen = onOpen,
                onSelect = { rowSelection.select(row.noteId) }
            )
        }
    }
}

/** Shows one row, with a tick saying whether it [isSelected] when [showsSelectionTick]: on desktop its properties sit at the end of the line, on phones they go on a second line. */
@Composable
private fun DatabaseListRow(
    block: DatabaseBlock,
    view: DatabaseView,
    row: DatabaseRow,
    inSelectionMode: Boolean,
    onOpen: () -> Unit,
    showsSelectionTick: Boolean = false,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier,
    gestureModifier: Modifier = Modifier
) {
    val shownColumns = block.visibleColumns().filter { row.showsValueAt(it) }
    val rowModifier = modifier
        .fillMaxWidth()
        .heightIn(min = ListRowMinHeight)
        .clip(ListRowShape)
        .clickable(enabled = !inSelectionMode, onClick = onOpen)
        .then(gestureModifier)
        .padding(horizontal = ListRowHorizontalPadding, vertical = ListRowVerticalPadding)

    if (isDesktopPlatform) {
        Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
            DatabaseListRowTitle(
                view = view,
                row = row,
                showsSelectionTick = showsSelectionTick,
                isSelected = isSelected,
                modifier = Modifier.weight(1f)
            )
            if (shownColumns.isNotEmpty()) {
                Spacer(modifier = Modifier.width(ListTitleToValuesGap))
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(ListValueGap, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    shownColumns.forEach { column ->
                        DatabaseRowValue(
                            block = block,
                            row = row,
                            column = column,
                            inSelectionMode = inSelectionMode,
                            onOpen = onOpen,
                            numberModifier = Modifier.width(ListNumberWidth)
                        )
                    }
                }
            }
        }
    } else {
        Column(modifier = rowModifier, verticalArrangement = Arrangement.Center) {
            DatabaseListRowTitle(view = view, row = row, showsSelectionTick = showsSelectionTick, isSelected = isSelected)
            if (shownColumns.isNotEmpty()) {
                DatabaseListRowValuesBelowTitle(
                    block = block,
                    row = row,
                    columns = shownColumns,
                    inSelectionMode = inSelectionMode,
                    onOpen = onOpen,
                    modifier = Modifier.padding(start = titleStartRoom(view, showsSelectionTick), top = ListValuesBelowTitleGap)
                )
            }
        }
    }
}

/** Shows a row's properties wrapped onto as many lines as they need, under its title. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DatabaseListRowValuesBelowTitle(
    block: DatabaseBlock,
    row: DatabaseRow,
    columns: List<DatabaseColumnTarget>,
    inSelectionMode: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ListValueGap),
        verticalArrangement = Arrangement.spacedBy(ListValuesBelowTitleGap)
    ) {
        columns.forEach { column ->
            DatabaseRowValue(
                block = block,
                row = row,
                column = column,
                inSelectionMode = inSelectionMode,
                onOpen = onOpen,
                numberModifier = Modifier.width(ListNumberWidth)
            )
        }
    }
}

/** Returns how far the title text starts after the row's start: past the selection tick and the icon when they show. */
private fun titleStartRoom(view: DatabaseView, showsSelectionTick: Boolean): Dp {
    val tickRoom = if (showsSelectionTick) EmberrCheckboxDefaultSize + ListIconGap else 0.dp
    val iconRoom = if (view.showsIcon) DatabaseInlineIconSize + ListIconGap else 0.dp
    return tickRoom + iconRoom
}

/** Shows the selection tick when [showsSelectionTick], the row's icon when the view shows icons, and its title on one line. */
@Composable
private fun DatabaseListRowTitle(
    view: DatabaseView,
    row: DatabaseRow,
    showsSelectionTick: Boolean,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (showsSelectionTick) {
            EmberrCheckbox(checked = isSelected, onCheckedChange = null)
            Spacer(modifier = Modifier.width(ListIconGap))
        }
        if (view.showsIcon) {
            DatabaseRowIcon(icon = row.icon, emojiStyle = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.width(ListIconGap))
        }
        Text(
            text = shownNoteTitle(row.title),
            style = MaterialTheme.typography.bodyLarge,
            color = if (row.title.isBlank()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
