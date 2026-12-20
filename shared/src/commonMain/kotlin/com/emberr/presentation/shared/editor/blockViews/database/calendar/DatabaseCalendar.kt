// The Calendar view of a database block: the month header, the rows placed on days, and dragging rows to other days.
package com.emberr.presentation.shared.editor.blockViews.database.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.database.DatabaseBoardGroupValue
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.calendarDateColumn
import com.emberr.domain.database.calendarDays
import com.emberr.domain.database.coveringDay
import com.emberr.domain.database.dayAfterMove
import com.emberr.domain.database.rowWithId
import com.emberr.domain.database.todayInThisTimeZone
import com.emberr.domain.database.withCellMovedBetweenGroups
import com.emberr.domain.database.withRowShownAs
import com.emberr.domain.database.withoutDateIn
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseDateGrouping
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.monthGridDates
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDateViewDesktopButtons
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDateViewHeader
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDateViewMessage
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowChip
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenu
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.DateViewRowChipShape
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemShadowElevation
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemZIndex
import com.emberr.presentation.shared.editor.blockViews.database.ForgetPendingDropWhenSaved
import com.emberr.presentation.shared.editor.blockViews.database.rememberVerticalDragAutoScroll
import com.emberr.presentation.shared.editor.blockViews.database.verticalDragAutoScroll
import com.emberr.ui.theme.LocalFirstDayOfWeek
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_calendar_needs_date_column
import emberr.shared.generated.resources.database_calendar_next_month
import emberr.shared.generated.resources.database_calendar_previous_month
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val CalendarHeaderBottomGap = 8.dp

/** Shows a month of the calendar with each row on the days its date covers. */
@Composable
internal fun DatabaseCalendar(
    block: DatabaseBlock,
    view: DatabaseView,
    rows: List<DatabaseRow>,
    inSelectionMode: Boolean,
    blocksEdits: Boolean,
    editor: DatabaseBlockEditor,
    onOpenRow: (String) -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val dateColumn = block.calendarDateColumn(view)
    if (dateColumn == null) {
        DatabaseDateViewMessage(text = stringResource(Res.string.database_calendar_needs_date_column), modifier = modifier)
        return
    }

    val today = remember { todayInThisTimeZone() }
    val rowIds = remember(rows) { rows.map { it.noteId } }
    val rowMenu: @Composable (DatabaseRow, DatabaseRowMenuState) -> Unit = { row, menuState ->
        DatabaseRowMenu(
            block = block,
            row = row,
            editor = editor,
            menuState = menuState,
            shownRowIds = rowIds,
            onOpen = { onOpenRow(row.noteId) }
        )
    }
    var shownMonthStart by remember(view.id) { mutableStateOf(firstDayOfMonth(today)) }
    var selectedDay by remember(view.id) { mutableStateOf(today) }
    val firstDayOfWeek = LocalFirstDayOfWeek.current
    val gridDays = remember(shownMonthStart, firstDayOfWeek) { monthGridDates(shownMonthStart, firstDayOfWeek) }
    val rowsWithoutDate = remember(rows, dateColumn) { rows.withoutDateIn(dateColumn) }
    var pendingMovedRow by remember(view.id) { mutableStateOf<DatabaseRow?>(null) }
    var leavingRow by remember(view.id) { mutableStateOf<LeavingRow?>(null) }
    val shownRows = remember(rows, pendingMovedRow) { rows.withRowShownAs(pendingMovedRow) }
    val dragState = remember { CalendarDragState() }
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    var calendarOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val autoScroll = rememberVerticalDragAutoScroll(isDragging = dragState.isDragging, pointerInRoot = { dragState.pointerInRoot })
    val dropPreviewDays = dragState.previewDays(shownRows, dateColumn)

    ForgetPendingDropWhenSaved(
        pendingMovedRow,
        rows,
        isSaved = { movedRow -> savedCalendarShows(movedRow, rows, dateColumn) },
        onForget = { pendingMovedRow = null }
    )

    /** Shows the month starting on [monthStart] and selects today in it, or else its first day. */
    fun showMonth(monthStart: LocalDate) {
        shownMonthStart = monthStart
        selectedDay = if (firstDayOfMonth(today) == monthStart) today else monthStart
    }

    /** Glides the dropped [row] from [startBounds] onto [droppedDay]; on phones a row leaving the selected day folds out of the list. */
    fun settleDroppedRow(row: DatabaseRow, droppedDay: LocalDate, startBounds: Rect, movedRow: DatabaseRow) {
        val staysInDayList = movedRow.calendarDays(dateColumn)?.contains(selectedDay) == true
        val fadesIntoDay = !isDesktopPlatform && !staysInDayList
        leavingRow = if (fadesIntoDay) {
            LeavingRow(row = row, listIndex = shownRows.coveringDay(selectedDay, dateColumn).indexOf(row))
        } else {
            null
        }
        // Starts right away so the copy is still under the pointer on the next frame, then glides in the view's own scope.
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            dragState.settle(row.noteId, droppedDay, startBounds, fadesIntoDay)
            leavingRow = null
        }
    }

    /** Moves the dragged row by the days it was dragged, keeping its length, and shows it there before the save; a drop outside goes back. */
    fun dropDraggedRow() {
        val row = shownRows.rowWithId(dragState.draggedRowNoteId)
        val grabbedDay = dragState.grabbedDay
        val droppedDay = dragState.dayAt(dragState.pointerInRoot) ?: grabbedDay
        val startBounds = dragState.liftedBoundsInRoot()
        dragState.reset()
        if (row == null || grabbedDay == null || droppedDay == null) return
        val start = row.calendarDays(dateColumn)?.start ?: return
        val from = DatabaseBoardGroupValue.DatePeriod(start, DatabaseDateGrouping.DAY)
        val to = DatabaseBoardGroupValue.DatePeriod(dayAfterMove(start, grabbedDay, droppedDay), DatabaseDateGrouping.DAY)
        val movedRow = row.withCellMovedBetweenGroups(dateColumn, from, to)
        settleDroppedRow(row, droppedDay, startBounds, movedRow)
        if (from == to) return
        pendingMovedRow = movedRow
        editor.moveCard(
            blockId = block.id,
            viewId = view.id,
            rowNoteId = row.noteId,
            column = dateColumn,
            from = from,
            to = to,
            newManualRowOrder = null
        )
    }

    /** Adds a row whose date is [day]; the new row then opens like on a Board. */
    fun addRowOn(day: LocalDate) {
        editor.addRowInGroup(block.id, dateColumn, DatabaseBoardGroupValue.DatePeriod(day, DatabaseDateGrouping.DAY))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalDragAutoScroll(autoScroll)
            .onGloballyPositioned { calendarOriginInRoot = it.positionInRoot() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DatabaseDateViewHeader(
                title = formatDate(shownMonthStart, DateTextStyle.MONTH_YEAR),
                previousDescription = stringResource(Res.string.database_calendar_previous_month),
                nextDescription = stringResource(Res.string.database_calendar_next_month),
                inSelectionMode = inSelectionMode,
                onPrevious = { showMonth(shownMonthStart.minus(1, DateTimeUnit.MONTH)) },
                onNext = { showMonth(shownMonthStart.plus(1, DateTimeUnit.MONTH)) },
                onToday = { showMonth(firstDayOfMonth(today)) },
                modifier = Modifier.padding(bottom = CalendarHeaderBottomGap),
                endButtons = {
                    if (isDesktopPlatform) {
                        DatabaseDateViewDesktopButtons(
                            block = block,
                            view = view,
                            editor = editor,
                            dateColumn = dateColumn,
                            rowsWithoutDate = rowsWithoutDate,
                            inSelectionMode = inSelectionMode,
                            onOpenRow = onOpenRow,
                            runAfterKeyboardCloses = runAfterKeyboardCloses
                        )
                    }
                }
            )
            if (isDesktopPlatform) {
                DatabaseDesktopCalendarMonth(
                    showsIcon = view.showsIcon,
                    gridDays = gridDays,
                    shownMonth = shownMonthStart,
                    today = today,
                    rows = shownRows,
                    dateColumn = dateColumn,
                    inSelectionMode = inSelectionMode,
                    blocksEdits = blocksEdits,
                    dragState = dragState,
                    dropPreviewDays = dropPreviewDays,
                    onOpenRow = onOpenRow,
                    onAddRowOn = { day -> addRowOn(day) },
                    onDrop = { dropDraggedRow() },
                    rowMenu = rowMenu
                )
            } else {
                DatabasePhoneCalendarMonth(
                    view = view,
                    gridDays = gridDays,
                    shownMonth = shownMonthStart,
                    today = today,
                    selectedDay = selectedDay,
                    rows = shownRows,
                    leavingRow = leavingRow,
                    dateColumn = dateColumn,
                    inSelectionMode = inSelectionMode,
                    blocksEdits = blocksEdits,
                    dragState = dragState,
                    dropPreviewDays = dropPreviewDays,
                    onSelectDay = { day -> selectedDay = day },
                    onOpenRow = onOpenRow,
                    onAddRowOn = { day -> addRowOn(day) },
                    onDrop = { dropDraggedRow() },
                    rowMenu = rowMenu
                )
            }
        }

        val liftedRow = shownRows.rowWithId(dragState.draggedRowNoteId ?: dragState.settlingRowNoteId)
        if (liftedRow != null) {
            val liftedBounds = if (dragState.isDragging) dragState.liftedBoundsInRoot() else dragState.glide.boundsInRoot
            val itemOffset = liftedBounds.topLeft - calendarOriginInRoot
            DatabaseRowChip(
                row = liftedRow,
                showsIcon = view.showsIcon,
                shape = DateViewRowChipShape,
                modifier = Modifier
                    .zIndex(DraggedItemZIndex)
                    .offset { IntOffset(itemOffset.x.roundToInt(), itemOffset.y.roundToInt()) }
                    .size(with(density) { liftedBounds.width.toDp() }, with(density) { liftedBounds.height.toDp() })
                    .alpha(if (dragState.isDragging) 1f else dragState.glide.alpha)
                    .shadow(elevation = DraggedItemShadowElevation, shape = DateViewRowChipShape)
            )
        }
    }
}

/** Returns whether the saved [rows] already show [movedRow] on its new days, or no longer hold it at all. */
private fun savedCalendarShows(movedRow: DatabaseRow, rows: List<DatabaseRow>, dateColumn: DatabaseColumnTarget): Boolean {
    val savedRow = rows.rowWithId(movedRow.noteId) ?: return true
    return savedRow.calendarDays(dateColumn) == movedRow.calendarDays(dateColumn)
}

/** Returns the first day of the month [day] is in. */
private fun firstDayOfMonth(day: LocalDate): LocalDate = LocalDate(day.year, day.month, 1)

/** Returns the days the dragged row would cover if it were dropped now, or null when nothing is being dragged over a day. */
private fun CalendarDragState.previewDays(rows: List<DatabaseRow>, dateColumn: DatabaseColumnTarget): ClosedRange<LocalDate>? {
    val rowNoteId = draggedRowNoteId ?: return null
    val dayItWasOn = grabbedDay ?: return null
    val dayUnderPointer = dayAt(pointerInRoot) ?: return null
    val row = rows.rowWithId(rowNoteId) ?: return null
    val days = row.calendarDays(dateColumn) ?: return null
    val previewStart = dayAfterMove(days.start, dayItWasOn, dayUnderPointer)
    val previewEnd = dayAfterMove(days.endInclusive, dayItWasOn, dayUnderPointer)
    return previewStart..previewEnd
}
