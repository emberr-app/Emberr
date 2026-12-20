// The Timeline view of a database block: an endless strip of days with the month header and zoom menu, one line per row with a bar across its dates, and saving dragged bars.
package com.emberr.presentation.shared.editor.blockViews.database.timeline

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.DatabaseBoardGroupValue
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.TimelineBarPart
import com.emberr.domain.database.TimelineZoom
import com.emberr.domain.database.afterTimelineDrag
import com.emberr.domain.database.calendarDateColumn
import com.emberr.domain.database.calendarDays
import com.emberr.domain.database.coveredDays
import com.emberr.domain.database.manualRowOrderWithRowPlaced
import com.emberr.domain.database.rowWithId
import com.emberr.domain.database.timelineDayMovedBy
import com.emberr.domain.database.timelineDayShiftKeptInView
import com.emberr.domain.database.todayInThisTimeZone
import com.emberr.domain.database.withRowAt
import com.emberr.domain.database.withoutDateIn
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseDateGrouping
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.PropertyDateRange
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.DAYS_IN_WEEK
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenu
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDateViewDesktopButtons
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDateViewHeader
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDateViewMenuButton
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDateViewMessage
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseActionsMenu
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseNewRowLine
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseSidePadding
import com.emberr.presentation.shared.editor.blockViews.database.ForgetPendingDropWhenSaved
import com.emberr.presentation.shared.editor.blockViews.database.displayName
import com.emberr.presentation.shared.editor.blockViews.database.openActionsMenu
import com.emberr.presentation.shared.editor.blockViews.database.rememberVerticalDragAutoScroll
import com.emberr.presentation.shared.editor.blockViews.database.verticalDragAutoScroll
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.database_calendar_next_month
import emberr.shared.generated.resources.database_calendar_previous_month
import emberr.shared.generated.resources.database_timeline_needs_date_column
import emberr.shared.generated.resources.database_timeline_next_quarter
import emberr.shared.generated.resources.database_timeline_next_week
import emberr.shared.generated.resources.database_timeline_next_year
import emberr.shared.generated.resources.database_timeline_previous_quarter
import emberr.shared.generated.resources.database_timeline_previous_week
import emberr.shared.generated.resources.database_timeline_previous_year
import emberr.shared.generated.resources.database_timeline_zoom
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil

private const val DAYS_IN_LONGEST_MONTH = 31
private const val DAYS_IN_LONGEST_QUARTER = 92
private const val DAYS_IN_YEAR = 365
private val TimelineHeaderBottomGap = 8.dp
private val MinimumWeekDayWidth = 64.dp
private val MinimumMonthDayWidth = 48.dp
private val MinimumQuarterDayWidth = 10.dp
private val MinimumYearDayWidth = 3.dp

/** Shows an endless strip of days, from a week to a year wide, with one line per row that has dates and a bar across those dates. */
@Composable
internal fun DatabaseTimeline(
    block: DatabaseBlock,
    view: DatabaseView,
    rows: List<DatabaseRow>,
    inSelectionMode: Boolean,
    blocksEdits: Boolean,
    rowCountCaption: String?,
    editor: DatabaseBlockEditor,
    onOpenRow: (String) -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    val dateColumn = block.calendarDateColumn(view)
    if (dateColumn == null) {
        DatabaseDateViewMessage(
            text = stringResource(Res.string.database_timeline_needs_date_column),
            modifier = Modifier.padding(horizontal = DatabaseSidePadding)
        )
        DatabaseNewRowLine(
            showsNewButton = false,
            rowCountCaption = rowCountCaption,
            onNewRow = {},
            modifier = Modifier.fillMaxWidth().padding(horizontal = DatabaseSidePadding)
        )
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
    var zoom by remember(view.id) { mutableStateOf(if (isDesktopPlatform) TimelineZoom.MONTH else TimelineZoom.WEEK) }
    val scroll = remember(view.id) { TimelineScroll(today) }
    val rowsWithoutDate = remember(rows, dateColumn) { rows.withoutDateIn(dateColumn) }
    val datedRows = remember(rows, dateColumn) { rows.filter { row -> row.calendarDays(dateColumn) != null } }
    var pendingDrop by remember(view.id) { mutableStateOf<PendingTimelineDrop?>(null) }
    val shownRows = remember(datedRows, pendingDrop) { datedRowsWithDropShown(datedRows, pendingDrop) }
    val canReorder = view.sorts.isEmpty() && !blocksEdits
    val dragState = remember(scroll) { TimelineDragState(scroll) }
    val autoScroll = rememberVerticalDragAutoScroll(isDragging = dragState.isDragging, pointerInRoot = { dragState.pointerInRoot })
    val coroutineScope = rememberCoroutineScope()

    ForgetPendingDropWhenSaved(
        pendingDrop,
        datedRows,
        isSaved = { drop -> savedRowsShow(drop, datedRows, dateColumn) },
        onForget = { pendingDrop = null }
    )

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val viewportWidth = maxWidth - DatabaseSidePadding * 2
        val dayWidth = timelineDayWidth(viewportWidth, zoom)
        val density = LocalDensity.current
        val dayWidthPixels = with(density) { dayWidth.toPx() }
        val viewportWidthPixels = with(density) { viewportWidth.toPx() }
        val shownDayIndices by remember(scroll, dayWidthPixels, viewportWidthPixels) {
            derivedStateOf { scroll.shownDayIndices(dayWidthPixels, viewportWidthPixels) }
        }
        val shownDays = remember(shownDayIndices) { shownDayIndices.map { dayIndex -> scroll.dayAt(dayIndex) } }
        val hiddenLeftDayCount = ceil(viewportWidthPixels / dayWidthPixels).toInt()
        val sidePaddingPixels = with(density) { DatabaseSidePadding.toPx() }
        val sidePaddingDayCount = ceil(sidePaddingPixels / dayWidthPixels).toInt()

        /** Returns the day, counted from today, where the strip starts: a view's width of days before the first day in view. */
        fun firstStripDayIndex(): Int = shownDayIndices.first - hiddenLeftDayCount

        val stripDayIndices = firstStripDayIndex()..(shownDayIndices.last + sidePaddingDayCount)
        val stripDays = remember(stripDayIndices) { stripDayIndices.map { dayIndex -> scroll.dayAt(dayIndex) } }
        val firstDay = shownDays.first()
        val lastDay = shownDays.last()
        val middleDay = shownDays[shownDays.size / 2]
        val dayInView = if (today in firstDay..lastDay) today else middleDay

        // Hands the day width to the scroll position after each composition, so swiped pixels turn into the right number of days.
        SideEffect {
            scroll.dayWidthPixels = dayWidthPixels
        }

        /** Slides the view to [day] without blocking the tap that asked for it. */
        fun glideTo(day: LocalDate) {
            // Runs the slide in the view's own scope, so it stops if the view goes away.
            coroutineScope.launch { scroll.glideTo(day) }
        }

        /** Returns the days [row]'s bar lands on: where it is being dragged to, else where it was just dropped, else its saved dates. */
        fun landingDaysOf(row: DatabaseRow): ClosedRange<LocalDate>? {
            val savedDays = row.calendarDays(dateColumn) ?: return null
            if (row.noteId == dragState.draggedRowNoteId) {
                val draggedDays = draggedDateRange(row, dateColumn, dragState, firstDay, lastDay)?.coveredDays()
                if (draggedDays == null) return savedDays
                return draggedDays
            }
            val drop = pendingDrop
            if (drop != null && drop.rowNoteId == row.noteId) return drop.days
            return savedDays
        }

        /** Glides the dropped bar of [rowNoteId], moved [dayShift] days, from under the pointer into its spot. */
        fun settleDroppedBar(rowNoteId: String, dayShift: Int) {
            val startOffset = dragState.offsetFromLandingDay(dayShift, followsUpAndDown = canReorder)
            // Starts right away so the bar is still under the pointer on the next frame, then glides in the view's own scope.
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) { dragState.settle(rowNoteId, startOffset) }
        }

        /** Drops the dragged bar: glides it into place, shows its new days and line at once, and saves them. */
        fun dropDraggedBar() {
            val row = shownRows.rowWithId(dragState.draggedRowNoteId)
            if (row == null) {
                dragState.reset()
                return
            }
            val part = dragState.draggedPart
            val dropLineIndex = targetLineIndexOf(dragState, shownRows, canReorder)
            val newDates = draggedDateRange(row, dateColumn, dragState, firstDay, lastDay)
            val newDays = newDates?.coveredDays()
            val savedDays = row.calendarDays(dateColumn)
            if (newDates == null || newDays == null || savedDays == null) {
                dragState.reset()
                return
            }
            if (part == TimelineBarPart.WHOLE) settleDroppedBar(row.noteId, savedDays.start.daysUntil(newDays.start))
            dragState.reset()
            pendingDrop = PendingTimelineDrop(rowNoteId = row.noteId, days = newDays, lineIndex = dropLineIndex)
            saveTimelineDrop(
                editor = editor,
                blockId = block.id,
                viewId = view.id,
                dateColumn = dateColumn,
                row = row,
                part = part,
                savedDays = savedDays,
                newDates = newDates,
                newDays = newDays,
                newManualRowOrder = manualRowOrderAfterDrop(view, rows, shownRows, row, dropLineIndex)
            )
        }

        /** Adds a row dated [day]; the new row then opens like on a Board. */
        fun addRowOn(day: LocalDate) {
            editor.addRowInGroup(block.id, dateColumn, DatabaseBoardGroupValue.DatePeriod(day, DatabaseDateGrouping.DAY))
        }

        val zoomButton: @Composable () -> Unit = {
            DatabaseTimelineZoomButton(
                zoom = zoom,
                enabled = !inSelectionMode,
                runAfterKeyboardCloses = runAfterKeyboardCloses,
                onZoomChosen = { newZoom -> zoom = newZoom }
            )
        }

        Column(modifier = Modifier.fillMaxWidth().verticalDragAutoScroll(autoScroll)) {
            DatabaseDateViewHeader(
                title = formatDate(middleDay, DateTextStyle.MONTH_YEAR),
                previousDescription = stringResource(timelinePreviousDescription(zoom)),
                nextDescription = stringResource(timelineNextDescription(zoom)),
                inSelectionMode = inSelectionMode,
                onPrevious = { glideTo(timelineDayMovedBy(middleDay, zoom, -1)) },
                onNext = { glideTo(timelineDayMovedBy(middleDay, zoom, 1)) },
                onToday = { glideTo(today) },
                modifier = Modifier.padding(start = DatabaseSidePadding, end = DatabaseSidePadding, bottom = TimelineHeaderBottomGap),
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
                            runAfterKeyboardCloses = runAfterKeyboardCloses,
                            besideDatePropertyButton = zoomButton
                        )
                    }
                }
            )
            DatabaseTimelineGrid(
                rows = shownRows,
                canReorder = canReorder,
                stripDays = stripDays,
                firstStripDayIndex = firstStripDayIndex(),
                dayWidth = dayWidth,
                trackOffsetPixels = { firstStripDayIndex() * dayWidthPixels - scroll.leftEdgePixels(dayWidthPixels, viewportWidthPixels) },
                scroll = scroll,
                zoom = zoom,
                today = today,
                showsIcon = view.showsIcon,
                canOpen = !inSelectionMode,
                canDrag = !blocksEdits,
                dragState = dragState,
                dateColumn = dateColumn,
                landingDaysOf = { row -> landingDaysOf(row) },
                onOpenRow = onOpenRow,
                onDrop = { dropDraggedBar() },
                onAddRowOn = { day -> addRowOn(day) },
                rowMenu = rowMenu
            )
            DatabaseNewRowLine(
                showsNewButton = !blocksEdits,
                rowCountCaption = rowCountCaption,
                onNewRow = { addRowOn(dayInView) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = DatabaseSidePadding),
                endContent = if (isDesktopPlatform) null else zoomButton
            )
        }
    }
}

/** Returns each day's width: [viewportWidth] split into the days of [zoom]'s longest period, but never under that zoom's minimum. */
private fun timelineDayWidth(viewportWidth: Dp, zoom: TimelineZoom): Dp = when (zoom) {
    TimelineZoom.WEEK -> maxOf(viewportWidth / DAYS_IN_WEEK, MinimumWeekDayWidth)
    TimelineZoom.MONTH -> maxOf(viewportWidth / DAYS_IN_LONGEST_MONTH, MinimumMonthDayWidth)
    TimelineZoom.QUARTER -> maxOf(viewportWidth / DAYS_IN_LONGEST_QUARTER, MinimumQuarterDayWidth)
    TimelineZoom.YEAR -> maxOf(viewportWidth / DAYS_IN_YEAR, MinimumYearDayWidth)
}

/** Returns the dates the dragged bar of [row] would get if dropped at the pointer, kept so the bar stays in view, or null without a start date. */
private fun draggedDateRange(
    row: DatabaseRow,
    dateColumn: DatabaseColumnTarget,
    dragState: TimelineDragState,
    firstDay: LocalDate,
    lastDay: LocalDate
): PropertyDateRange? {
    val savedDates = row.cell(dateColumn)?.dateRange ?: return null
    val savedDays = savedDates.coveredDays() ?: return null
    val dayShift = timelineDayShiftKeptInView(dragState.draggedPart, savedDays, firstDay, lastDay, dragState.dayShift())
    return savedDates.afterTimelineDrag(dragState.draggedPart, dayShift)
}

/** A drop shown before its save comes back: the row's new days and, when rows can be reordered, its new line. */
private data class PendingTimelineDrop(val rowNoteId: String, val days: ClosedRange<LocalDate>, val lineIndex: Int?)

/** Returns [datedRows] with the row of [drop] moved to its new line, so a reorder shows before it is saved. */
private fun datedRowsWithDropShown(datedRows: List<DatabaseRow>, drop: PendingTimelineDrop?): List<DatabaseRow> {
    if (drop == null || drop.lineIndex == null) return datedRows
    val row = datedRows.rowWithId(drop.rowNoteId) ?: return datedRows
    return datedRows.withRowAt(row, drop.lineIndex)
}

/** Returns [view]'s saved row order with [row] moved to line [dropLineIndex] of [shownRows], or null when it stays on its own line. */
private fun manualRowOrderAfterDrop(
    view: DatabaseView,
    rows: List<DatabaseRow>,
    shownRows: List<DatabaseRow>,
    row: DatabaseRow,
    dropLineIndex: Int?
): List<String>? {
    val fromLineIndex = shownRows.indexOf(row)
    if (dropLineIndex == null || fromLineIndex < 0 || dropLineIndex == fromLineIndex) return null
    return manualRowOrderWithRowPlaced(
        shownRowIds = rows.map { it.noteId },
        previousManualOrder = view.manualRowOrder,
        rowId = row.noteId,
        nextToRowId = shownRows[dropLineIndex].noteId,
        isAfter = dropLineIndex > fromLineIndex
    )
}

/** Saves a dropped bar's [newDates], and for a whole bar its [newManualRowOrder] too, as one undo step; saves nothing when nothing moved. */
private fun saveTimelineDrop(
    editor: DatabaseBlockEditor,
    blockId: String,
    viewId: String,
    dateColumn: DatabaseColumnTarget,
    row: DatabaseRow,
    part: TimelineBarPart,
    savedDays: ClosedRange<LocalDate>,
    newDates: PropertyDateRange,
    newDays: ClosedRange<LocalDate>,
    newManualRowOrder: List<String>?
) {
    if (part != TimelineBarPart.WHOLE) {
        if (newDays != savedDays) editor.updateCellDate(blockId, row.noteId, dateColumn, newDates)
        return
    }
    if (newDays == savedDays && newManualRowOrder == null) return
    editor.moveCard(
        blockId = blockId,
        viewId = viewId,
        rowNoteId = row.noteId,
        column = dateColumn,
        from = DatabaseBoardGroupValue.DatePeriod(savedDays.start, DatabaseDateGrouping.DAY),
        to = DatabaseBoardGroupValue.DatePeriod(newDays.start, DatabaseDateGrouping.DAY),
        newManualRowOrder = newManualRowOrder
    )
}

/** Returns whether the saved [datedRows] already show [drop]: the row on its new days and, when it moved line, on its new line. */
private fun savedRowsShow(drop: PendingTimelineDrop, datedRows: List<DatabaseRow>, dateColumn: DatabaseColumnTarget): Boolean {
    val lineIndex = datedRows.indexOfFirst { row -> row.noteId == drop.rowNoteId }
    if (lineIndex < 0) return true
    val isOnItsLine = drop.lineIndex == null || drop.lineIndex == lineIndex
    return isOnItsLine && datedRows[lineIndex].calendarDays(dateColumn) == drop.days
}

/** Returns the spoken name of the back arrow: the previous week, month, quarter or year. */
private fun timelinePreviousDescription(zoom: TimelineZoom): StringResource = when (zoom) {
    TimelineZoom.WEEK -> Res.string.database_timeline_previous_week
    TimelineZoom.MONTH -> Res.string.database_calendar_previous_month
    TimelineZoom.QUARTER -> Res.string.database_timeline_previous_quarter
    TimelineZoom.YEAR -> Res.string.database_timeline_previous_year
}

/** Returns the spoken name of the forward arrow: the next week, month, quarter or year. */
private fun timelineNextDescription(zoom: TimelineZoom): StringResource = when (zoom) {
    TimelineZoom.WEEK -> Res.string.database_timeline_next_week
    TimelineZoom.MONTH -> Res.string.database_calendar_next_month
    TimelineZoom.QUARTER -> Res.string.database_timeline_next_quarter
    TimelineZoom.YEAR -> Res.string.database_timeline_next_year
}

/** Shows the chosen zoom on a button that opens a menu of every zoom, with the chosen one ticked, as a small popup menu on phones. */
@Composable
private fun DatabaseTimelineZoomButton(
    zoom: TimelineZoom,
    enabled: Boolean,
    runAfterKeyboardCloses: (() -> Unit) -> Unit,
    onZoomChosen: (TimelineZoom) -> Unit
) {
    var showsMenu by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()
    Box(modifier = if (isDesktopPlatform) Modifier else Modifier.mobileMenuArea(menuAnchor)) {
        DatabaseDateViewMenuButton(
            text = zoom.displayName(),
            enabled = enabled,
            onClick = { openActionsMenu(runAfterKeyboardCloses) { showsMenu = true } },
            isMenuOpen = showsMenu,
            modifier = if (isDesktopPlatform) Modifier else Modifier.mobileMenuTrigger(menuAnchor),
            trailingIcon = Res.drawable.chevron_down
        )
        DatabaseActionsMenu(
            anchor = menuAnchor,
            expanded = showsMenu,
            title = stringResource(Res.string.database_timeline_zoom),
            onDismiss = { showsMenu = false }
        ) { closeAnd ->
            TimelineZoom.entries.forEach { zoomChoice ->
                DatabaseMenuOption(
                    label = zoomChoice.displayName(),
                    isSelected = zoomChoice == zoom,
                    onClick = { closeAnd { onZoomChosen(zoomChoice) } }
                )
            }
        }
    }
}
