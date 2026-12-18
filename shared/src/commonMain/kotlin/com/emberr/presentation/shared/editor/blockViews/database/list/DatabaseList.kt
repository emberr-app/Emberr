// The List view of a database block: one line per row, with its shown properties, optionally under group headings.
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.database.DatabaseBoardGroup
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.dropMovesRow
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
import com.emberr.presentation.shared.components.drag.boardDragGesture
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBoardGroupLabel
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDividerLine
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDropIndicator
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseInlineIconSize
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowIcon
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowValue
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemShadowElevation
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemSourceAlpha
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemZIndex
import com.emberr.presentation.shared.editor.blockViews.database.DropIndicatorThickness
import com.emberr.presentation.shared.editor.blockViews.database.RowReorderDragState
import com.emberr.presentation.shared.editor.blockViews.database.displayLabelOf
import com.emberr.presentation.shared.editor.blockViews.database.rememberGroupCalculationLabel
import com.emberr.presentation.shared.editor.blockViews.database.rememberRowGroups
import com.emberr.presentation.shared.editor.blockViews.database.rememberVerticalDragAutoScroll
import com.emberr.presentation.shared.editor.blockViews.database.showsValueAt
import com.emberr.presentation.shared.editor.blockViews.database.verticalDragAutoScroll
import kotlin.math.roundToInt

private val ListRowShape = RoundedCornerShape(8.dp)
private val ListRowMinHeight = if (isDesktopPlatform) 36.dp else 44.dp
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
    editor: DatabaseBlockEditor,
    onOpenRow: (String) -> Unit,
    onMoveRow: (rowNoteId: String, nextToRowId: String, isAfter: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val groupColumn = block.listGroupColumn(view)
    if (groupColumn == null) {
        DatabaseUngroupedList(
            block = block,
            view = view,
            rows = rows,
            inSelectionMode = inSelectionMode,
            canReorder = canReorder,
            onOpenRow = onOpenRow,
            onMoveRow = onMoveRow,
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
            onOpenRow = onOpenRow,
            modifier = modifier
        )
    }
}

/** Shows the rows in one list that can be reordered by dragging. */
@Composable
private fun DatabaseUngroupedList(
    block: DatabaseBlock,
    view: DatabaseView,
    rows: List<DatabaseRow>,
    inSelectionMode: Boolean,
    canReorder: Boolean,
    onOpenRow: (String) -> Unit,
    onMoveRow: (rowNoteId: String, nextToRowId: String, isAfter: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val dragState = remember { RowReorderDragState(placesByHeight = true) }
    val density = LocalDensity.current
    var listOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var listWidthPx by remember { mutableIntStateOf(0) }
    val autoScroll = rememberVerticalDragAutoScroll(isDragging = dragState.isDragging, pointerInRoot = { dragState.pointerInRoot })
    val shownRowIds = rows.map { it.noteId }
    val latestShownRowIds by rememberUpdatedState(shownRowIds)
    val latestOnMoveRow by rememberUpdatedState(onMoveRow)

    /** Moves the dragged row next to the row it was dropped on, when that changes its place. */
    fun dropDraggedRow() {
        val draggedRowId = dragState.draggedRowNoteId
        val spot = dragState.dropSpot()
        if (draggedRowId != null && spot != null && dropMovesRow(latestShownRowIds, draggedRowId, spot.nextToRowId, spot.isAfter)) {
            latestOnMoveRow(draggedRowId, spot.nextToRowId, spot.isAfter)
        }
        dragState.reset()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalDragAutoScroll(autoScroll)
            .onGloballyPositioned { coordinates ->
                listOriginInRoot = coordinates.positionInRoot()
                listWidthPx = coordinates.size.width
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { rowIndex, row ->
                key(row.noteId) {
                    if (rowIndex > 0) DatabaseDividerLine()
                    DatabaseDraggableListRow(
                        block = block,
                        view = view,
                        row = row,
                        inSelectionMode = inSelectionMode,
                        canReorder = canReorder,
                        dragState = dragState,
                        onOpen = { onOpenRow(row.noteId) },
                        onDrop = { dropDraggedRow() }
                    )
                }
            }
        }

        val draggedRow = rows.rowWithId(dragState.draggedRowNoteId)
        if (draggedRow != null) {
            val spot = dragState.dropSpot()
            val spotBounds = if (spot == null) null else dragState.rowBoundsInRoot[spot.nextToRowId]
            if (spot != null && spotBounds != null && dropMovesRow(shownRowIds, draggedRow.noteId, spot.nextToRowId, spot.isAfter)) {
                val lineY = if (spot.isAfter) spotBounds.bottom else spotBounds.top
                DatabaseDropIndicator(
                    offset = Offset(0f, lineY) - Offset(0f, listOriginInRoot.y),
                    width = with(density) { listWidthPx.toDp() },
                    height = DropIndicatorThickness
                )
            }

            val rowOffset = dragState.pointerInRoot - listOriginInRoot - dragState.grabOffset
            DatabaseListRow(
                block = block,
                view = view,
                row = draggedRow,
                inSelectionMode = true,
                onOpen = {},
                modifier = Modifier
                    .zIndex(DraggedItemZIndex)
                    .offset { IntOffset(rowOffset.x.roundToInt(), rowOffset.y.roundToInt()) }
                    .size(with(density) { dragState.draggedRowSize.width.toDp() }, with(density) { dragState.draggedRowSize.height.toDp() })
                    .shadow(elevation = DraggedItemShadowElevation, shape = ListRowShape)
                    .background(MaterialTheme.colorScheme.surface, ListRowShape)
            )
        }
    }
}

/** Shows one list row that reports where it sits and can be picked up to reorder. */
@Composable
private fun DatabaseDraggableListRow(
    block: DatabaseBlock,
    view: DatabaseView,
    row: DatabaseRow,
    inSelectionMode: Boolean,
    canReorder: Boolean,
    dragState: RowReorderDragState,
    onOpen: () -> Unit,
    onDrop: () -> Unit
) {
    val gestureCoordinates = remember { GestureCoordinates() }
    val latestOnDrop by rememberUpdatedState(onDrop)

    // Forgets this row's place when it leaves the list, so a drop never lands next to a row that is gone.
    DisposableEffect(row.noteId) {
        onDispose { dragState.rowBoundsInRoot.remove(row.noteId) }
    }

    DatabaseListRow(
        block = block,
        view = view,
        row = row,
        inSelectionMode = inSelectionMode,
        onOpen = onOpen,
        modifier = Modifier
            .onGloballyPositioned { coordinates ->
                gestureCoordinates.coordinates = coordinates
                dragState.rowBoundsInRoot[row.noteId] = coordinates.boundsInRoot()
            }
            .alpha(if (dragState.draggedRowNoteId == row.noteId) DraggedItemSourceAlpha else 1f),
        gestureModifier = Modifier.boardDragGesture(
            key = row.noteId,
            isEnabled = canReorder,
            gestureCoordinates = gestureCoordinates,
            onStart = { pointerInRoot, pointerInRow, rowSize -> dragState.startDrag(row.noteId, pointerInRoot, pointerInRow, rowSize) },
            onMove = { dragState.pointerInRoot = it },
            onDrop = { latestOnDrop() },
            onCancel = { dragState.reset() }
        )
    )
}

/** Shows the rows under one heading per group, skipping groups with no rows. */
@Composable
private fun DatabaseGroupedList(
    block: DatabaseBlock,
    view: DatabaseView,
    rows: List<DatabaseRow>,
    groupColumn: DatabaseColumnTarget,
    inSelectionMode: Boolean,
    editor: DatabaseBlockEditor,
    onOpenRow: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val valueType = block.valueTypeOf(groupColumn) ?: return
    val tagPoolKey = groupColumn.tagPoolKey
    val allGroups = rememberRowGroups(rows, groupColumn, valueType, view.dateGrouping, editor)
    val groups = remember(allGroups) { allGroups.filter { group -> group.rows.isNotEmpty() } }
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
                            DatabaseListRow(
                                block = block,
                                view = view,
                                row = row,
                                inSelectionMode = inSelectionMode,
                                onOpen = { onOpenRow(row.noteId) }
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

/** Shows one row: on desktop its properties sit at the end of the line, on phones they go on a second line. */
@Composable
private fun DatabaseListRow(
    block: DatabaseBlock,
    view: DatabaseView,
    row: DatabaseRow,
    inSelectionMode: Boolean,
    onOpen: () -> Unit,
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
            DatabaseListRowTitle(view = view, row = row, modifier = Modifier.weight(1f))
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
            DatabaseListRowTitle(view = view, row = row)
            if (shownColumns.isNotEmpty()) {
                DatabaseListRowValuesBelowTitle(
                    block = block,
                    row = row,
                    columns = shownColumns,
                    inSelectionMode = inSelectionMode,
                    onOpen = onOpen,
                    modifier = Modifier.padding(start = if (view.showsIcon) DatabaseInlineIconSize + ListIconGap else 0.dp, top = ListValuesBelowTitleGap)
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

/** Shows a row's icon, when the view shows icons, and its title on one line. */
@Composable
private fun DatabaseListRowTitle(view: DatabaseView, row: DatabaseRow, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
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
