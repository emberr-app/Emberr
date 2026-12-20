// The Table view of a database block: its header, rows and calculation row in a sideways-scrolling table with resizable and draggable columns and draggable rows, then its New line and scrollbar.
package com.emberr.presentation.shared.editor.blockViews.database.table

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.activeView
import com.emberr.domain.database.frozenColumns
import com.emberr.domain.database.visibleColumns
import com.emberr.domain.database.visibleColumnsInTableOrder
import com.emberr.domain.database.wrapsTextIn
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.columnKey
import com.emberr.domain.table.DeviceTableLayoutStore
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.buttons.LoadMoreButton
import com.emberr.presentation.shared.components.layout.EmberrHorizontalScrollbar
import com.emberr.presentation.shared.components.layout.horizontalScrollFromBackAndForwardButtons
import com.emberr.presentation.shared.editor.GlobalEditorState
import com.emberr.presentation.shared.editor.blockViews.database.ColumnAutoScrollEdgeWidth
import com.emberr.presentation.shared.editor.blockViews.database.ColumnAutoScrollMaxStep
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseGutterWidth
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseNewRowLine
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseSidePadding
import com.emberr.presentation.shared.editor.blockViews.database.RowReorderDragState
import com.emberr.presentation.shared.editor.blockViews.database.defaultColumnWidth
import com.emberr.presentation.shared.editor.blockViews.database.edgeAutoScrollStep
import com.emberr.presentation.shared.editor.blockViews.database.rememberVerticalDragAutoScroll
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowSelection
import com.emberr.presentation.shared.editor.blockViews.database.rows.RowGutterState
import com.emberr.presentation.shared.editor.blockViews.database.verticalDragAutoScroll
import com.emberr.presentation.shared.editor.blockViews.rememberDeviceTableLayout
import com.emberr.ui.theme.paperGrainIgnoresScrollInside
import org.koin.compose.koinInject

private val LoadMoreVerticalPadding = 2.dp
private val TableScrollbarTopPadding = 4.dp

/** Shows the Table view of [shownRows]: column widths are saved per device, and [rowDragState] and [rowGutterState] are shared with the List view. */
@Composable
internal fun DatabaseTableView(
    block: DatabaseBlock,
    rows: List<DatabaseRow>,
    visibleRows: List<DatabaseRow>,
    shownRows: List<DatabaseRow>,
    shownRowIds: List<String>,
    hasMoreRows: Boolean,
    rowIdsShownDespiteFilters: Set<String>,
    inSelectionMode: Boolean,
    blocksEdits: Boolean,
    rowSelection: DatabaseRowSelection,
    rowDragState: RowReorderDragState,
    rowGutterState: RowGutterState,
    rowToFocus: String?,
    rowCountCaption: String?,
    scrollState: ScrollState,
    editor: DatabaseBlockEditor,
    onLoadMore: () -> Unit,
    onOpenRow: (String) -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    val activeView = block.activeView()
    val historyStepsApplied by editor.historyStepsApplied.collectAsState()
    val columnDragState = remember { DatabaseColumnDragState() }
    var tableViewportWidth by remember { mutableIntStateOf(0) }
    var tableRowsOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val tableLayoutStore = koinInject<DeviceTableLayoutStore>()
    val deviceLayout = rememberDeviceTableLayout(block.id)
    val liveColumnWidths = remember(block.columnWidths, deviceLayout.columnWidths) { mutableStateMapOf<String, Int>() }
    val tableAutoScroll = rememberVerticalDragAutoScroll(isDragging = rowDragState.isDragging, pointerInRoot = { rowDragState.pointerInRoot })

    /** Returns a column's saved width: this device's own width first, then the note's on desktop, then the default. */
    fun savedColumnWidth(target: DatabaseColumnTarget): Int {
        val widthSavedInTheNote = if (isDesktopPlatform) block.columnWidths[target.columnKey] else null
        val widthSavedOnThisDevice = deviceLayout.columnWidths[target.columnKey]
        return when {
            widthSavedOnThisDevice != null -> widthSavedOnThisDevice
            widthSavedInTheNote != null -> widthSavedInTheNote
            else -> defaultColumnWidth(target)
        }
    }

    /** Returns a column's width, using the width it is being dragged to while a resize is in progress. */
    fun columnWidth(target: DatabaseColumnTarget): Int =
        liveColumnWidths[target.columnKey] ?: savedColumnWidth(target)

    /** Saves the width a column was resized to on this device, or drops the live width when it did not change. */
    fun chooseColumnWidth(target: DatabaseColumnTarget, width: Int) {
        if (width == savedColumnWidth(target)) {
            liveColumnWidths.remove(target.columnKey)
            return
        }
        tableLayoutStore.setColumnWidth(block.id, target.columnKey, width)
    }

    val selectionColumnWidth = if (rowSelection.isSelecting) DatabaseSelectionColumnWidth else 0.dp
    val tableWidth = (columnWidth(DatabaseColumnTarget.NotesTitle) + block.visibleColumns().sumOf { columnWidth(it) }).dp +
        DatabaseGutterWidth + selectionColumnWidth
    val frozenColumns = block.frozenColumns(deviceLayout.freezesTitleColumn(activeView))

    // Scrolls the table sideways while a dragged column is near its left or right edge.
    LaunchedEffect(columnDragState.isDragging) {
        if (!columnDragState.isDragging) return@LaunchedEffect
        val tableStartPx = with(density) { DatabaseSidePadding.toPx() }
        val edgeWidthPx = with(density) { ColumnAutoScrollEdgeWidth.toPx() }
        val maxStepPx = with(density) { ColumnAutoScrollMaxStep.toPx() }
        while (true) {
            withFrameNanos { }
            val pointerInViewport = columnDragState.pointerX + tableStartPx - scrollState.value
            val step = edgeAutoScrollStep(pointerInViewport, tableViewportWidth.toFloat(), edgeWidthPx, maxStepPx)
            if (step != 0f) columnDragState.pointerX += scrollState.scrollBy(step)
        }
    }

    /** Shows one table row, in its place or as the lifted copy that follows a row drag. */
    @Composable
    fun TableRow(row: DatabaseRow, isLiftedCopy: Boolean, modifier: Modifier) {
        DatabaseRowItem(
            row = row,
            database = block,
            shownRowIds = shownRowIds,
            rowCount = rows.size,
            columnWidth = { columnWidth(it) },
            onColumnWidthDragged = { target, width -> liveColumnWidths[target.columnKey] = width },
            onColumnWidthChosen = { target, width -> chooseColumnWidth(target, width) },
            showsIcon = activeView.showsIcon,
            wrapsText = { activeView.wrapsTextIn(it) },
            frozenColumns = frozenColumns,
            tableScrollState = scrollState,
            rowSelection = rowSelection,
            inSelectionMode = inSelectionMode || isLiftedCopy,
            isLocked = block.isLocked,
            shouldTakeFocus = !isLiftedCopy && rowToFocus == row.noteId,
            historyStepsApplied = historyStepsApplied,
            columnDragState = columnDragState,
            editor = editor,
            onOpenRow = onOpenRow,
            runAfterKeyboardCloses = runAfterKeyboardCloses,
            modifier = modifier
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { tableViewportWidth = it.width }
                .horizontalScrollFromBackAndForwardButtons(scrollState, movesPaperGrain = false)
                .paperGrainIgnoresScrollInside()
                .horizontalScroll(scrollState)
                .verticalDragAutoScroll(tableAutoScroll)
        ) {
            Column(modifier = Modifier.padding(horizontal = DatabaseSidePadding)) {
                Box(modifier = Modifier.onGloballyPositioned { tableRowsOriginInRoot = it.positionInRoot() }) {
                    Column(
                        modifier = Modifier.columnDropLine(
                            dragState = columnDragState,
                            columns = block.visibleColumnsInTableOrder(),
                            lineColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        DatabaseHeaderRow(
                            block = block,
                            rowCount = rows.size,
                            inSelectionMode = blocksEdits,
                            columnWidth = { columnWidth(it) },
                            onColumnWidthDragged = { target, width -> liveColumnWidths[target.columnKey] = width },
                            onColumnWidthChosen = { target, width -> chooseColumnWidth(target, width) },
                            dragState = columnDragState,
                            frozenColumns = frozenColumns,
                            tableScrollState = scrollState,
                            rowSelection = rowSelection,
                            shownRowIds = shownRowIds,
                            editor = editor,
                            runAfterKeyboardCloses = runAfterKeyboardCloses
                        )
                        shownRows.forEach { row ->
                            key(row.noteId) {
                                TableRow(
                                    row = row,
                                    isLiftedCopy = false,
                                    modifier = Modifier
                                        .movableTableRow(row.noteId, rowDragState, rowGutterState)
                                        .then(if (row.noteId in rowIdsShownDespiteFilters) Modifier.marksPressesAsOnNewRow() else Modifier)
                                )
                            }
                        }
                        if (hasMoreRows) {
                            LoadMoreButton(
                                onClick = onLoadMore,
                                modifier = Modifier.padding(vertical = LoadMoreVerticalPadding)
                            )
                        }
                    }
                    DatabaseTableRowDragOverlay(
                        rows = shownRows,
                        dragState = rowDragState,
                        rowsOriginInRoot = tableRowsOriginInRoot,
                        rowCopy = { row, copyModifier -> TableRow(row = row, isLiftedCopy = true, modifier = copyModifier) }
                    )
                }

                DatabaseCalculationRow(
                    block = block,
                    rows = visibleRows,
                    columnWidth = { columnWidth(it) },
                    columnDragState = columnDragState,
                    frozenColumns = frozenColumns,
                    tableScrollState = scrollState,
                    showsSelectionColumn = rowSelection.isSelecting
                )
            }
        }

        DatabaseNewRowLine(
            showsNewButton = !blocksEdits,
            rowCountCaption = rowCountCaption,
            onNewRow = { editor.addRow(block.id) },
            modifier = Modifier
                .padding(horizontal = DatabaseSidePadding)
                .widthIn(max = tableWidth)
                .fillMaxWidth()
        )

        EmberrHorizontalScrollbar(
            scrollState = scrollState,
            modifier = Modifier.fillMaxWidth().padding(start = DatabaseSidePadding, end = DatabaseSidePadding, top = TableScrollbarTopPadding),
            showsWhenScrollbarsAreOff = true
        )
    }
}

/** Notes that a press began on a newly added row, so the editor doesn't count it as a tap outside the new rows. */
private fun Modifier.marksPressesAsOnNewRow(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        GlobalEditorState.pressStartedOnNewDatabaseRow = true
    }
}
