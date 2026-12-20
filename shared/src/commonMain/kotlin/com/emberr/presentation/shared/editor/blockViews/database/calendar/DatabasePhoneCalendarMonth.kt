// The phone layout of the database Calendar view: a small month grid with dots, and the rows of the chosen day below it, each with a row menu opened by a long press.
package com.emberr.presentation.shared.editor.blockViews.database.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.coveringDay
import com.emberr.domain.database.withRowAt
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.util.time.DAYS_IN_WEEK
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.daysOfWeekStartingFrom
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.weekdayLetter
import com.emberr.presentation.shared.components.drag.GestureCoordinates
import com.emberr.presentation.shared.components.drag.dragGesture
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseAddRowButton
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDividerLine
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowIcon
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenuAtPlace
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.DropSettleMillis
import com.emberr.presentation.shared.editor.blockViews.database.draggedSourceAlpha
import com.emberr.presentation.shared.editor.blockViews.database.rows.phoneRowMenuArea
import com.emberr.presentation.shared.editor.blockViews.database.rows.rememberDatabaseRowMenuState
import com.emberr.ui.theme.LocalFirstDayOfWeek
import kotlinx.datetime.LocalDate

private const val MOST_DOTS_PER_DAY = 3
private const val DROP_PREVIEW_ALPHA = 0.12f
private val PhoneDayHeight = 44.dp
private val PhoneDayNumberSize = 30.dp
private val SelectedDayRingWidth = 1.5.dp
private val RowDotSize = 5.dp
private val RowDotGap = 2.dp
private val DayListTopGap = 8.dp
private val WeekdayLettersGap = 6.dp
private val GapBelowWeekdayLine = DayListTopGap + RowDotSize + RowDotGap
private val DayRowShape = RoundedCornerShape(8.dp)
private val DayRowMinHeight = 44.dp
private val DayRowIconGap = 8.dp
private val DayHeadingBottomGap = 2.dp
private val DayRowHorizontalPadding = 4.dp

/** Shows the month as a small grid with a dot per row on each day, then the rows of the selected day, each opening [rowMenu] when a long press ends without dragging. */
@Composable
internal fun DatabasePhoneCalendarMonth(
    view: DatabaseView,
    gridDays: List<LocalDate>,
    shownMonth: LocalDate,
    today: LocalDate,
    selectedDay: LocalDate,
    rows: List<DatabaseRow>,
    leavingRow: LeavingRow?,
    dateColumn: DatabaseColumnTarget,
    inSelectionMode: Boolean,
    blocksEdits: Boolean,
    dragState: CalendarDragState,
    dropPreviewDays: ClosedRange<LocalDate>?,
    onSelectDay: (LocalDate) -> Unit,
    onOpenRow: (String) -> Unit,
    onAddRowOn: (LocalDate) -> Unit,
    onDrop: () -> Unit,
    rowMenu: @Composable (row: DatabaseRow, menuState: DatabaseRowMenuState) -> Unit
) {
    val rowCountByDay = remember(rows, dateColumn, gridDays) {
        gridDays.associateWith { day -> rows.coveringDay(day, dateColumn).size }
    }
    val selectedDayRows = remember(rows, dateColumn, selectedDay) { rows.coveringDay(selectedDay, dateColumn) }
    val listedRows = remember(selectedDayRows, leavingRow) { dayRowsWithLeavingRow(selectedDayRows, leavingRow) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = WeekdayLettersGap)) {
            daysOfWeekStartingFrom(LocalFirstDayOfWeek.current).forEach { dayOfWeek ->
                Text(
                    text = weekdayLetter(dayOfWeek),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        DatabaseDividerLine(modifier = Modifier.padding(bottom = GapBelowWeekdayLine))
        gridDays.chunked(DAYS_IN_WEEK).forEach { week ->
            key(week.first()) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        DatabasePhoneCalendarDay(
                            day = day,
                            isInShownMonth = day.month == shownMonth.month,
                            isToday = day == today,
                            isSelected = day == selectedDay,
                            isDropPreview = dropPreviewDays?.contains(day) == true,
                            rowCount = rowCountByDay[day] ?: 0,
                            enabled = !inSelectionMode,
                            dragState = dragState,
                            onSelect = { onSelectDay(day) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        DatabaseDividerLine(modifier = Modifier.padding(top = DayListTopGap))
        Text(
            text = formatDate(selectedDay, DateTextStyle.FULL_WEEKDAY_FULL_MONTH_DAY),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = DayListTopGap, bottom = DayHeadingBottomGap)
        )
        listedRows.forEach { row ->
            key(row.noteId) {
                val isLeaving = row.noteId == leavingRow?.row?.noteId
                val isSettling = row.noteId == dragState.settlingRowNoteId
                AnimatedVisibility(
                    visible = !isLeaving,
                    exit = shrinkVertically(tween(DropSettleMillis)) + fadeOut(tween(DropSettleMillis))
                ) {
                    DatabasePhoneCalendarRow(
                        view = view,
                        row = row,
                        selectedDay = selectedDay,
                        canOpen = !inSelectionMode,
                        canDrag = !blocksEdits,
                        isSettling = isSettling,
                        reportsLandingBounds = isSettling && !isLeaving,
                        dragState = dragState,
                        onOpen = { onOpenRow(row.noteId) },
                        onDrop = onDrop,
                        rowMenu = rowMenu
                    )
                }
            }
        }
        if (!blocksEdits) {
            DatabaseAddRowButton(onClick = { onAddRowOn(selectedDay) })
        }
    }
}

/** Shows one day of the small grid: its number (filled for today, ringed when selected) and a dot for each of its rows. */
@Composable
private fun DatabasePhoneCalendarDay(
    day: LocalDate,
    isInShownMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    isDropPreview: Boolean,
    rowCount: Int,
    enabled: Boolean,
    dragState: CalendarDragState,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val numberBackground = when {
        isToday -> MaterialTheme.colorScheme.primary
        isDropPreview -> MaterialTheme.colorScheme.primary.copy(alpha = DROP_PREVIEW_ALPHA)
        else -> Color.Transparent
    }
    val numberColor = when {
        isToday -> MaterialTheme.colorScheme.onPrimary
        isInShownMonth -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.outline
    }
    val ringColor = if (isSelected && !isToday) MaterialTheme.colorScheme.onSurface else Color.Transparent

    // Forgets this day's place when the month changes, so drops only land on days that are shown.
    DisposableEffect(day) {
        onDispose { dragState.dayBoundsInRoot.remove(day) }
    }

    Column(
        modifier = modifier
            .height(PhoneDayHeight)
            .onGloballyPositioned { dragState.dayBoundsInRoot[day] = it.boundsInRoot() }
            .clip(DayRowShape)
            .clickable(enabled = enabled, onClick = onSelect),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(PhoneDayNumberSize)
                .background(numberBackground, CircleShape)
                .border(SelectedDayRingWidth, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = day.day.toString(), style = MaterialTheme.typography.labelSmall, color = numberColor, maxLines = 1)
        }
        Row(
            modifier = Modifier.height(RowDotSize + RowDotGap).padding(top = RowDotGap),
            horizontalArrangement = Arrangement.spacedBy(RowDotGap)
        ) {
            repeat(minOf(rowCount, MOST_DOTS_PER_DAY)) {
                Box(modifier = Modifier.size(RowDotSize).background(MaterialTheme.colorScheme.outline, CircleShape))
            }
        }
    }
}

/** Shows one row of the selected day that opens on tap, picks up on long press and opens [rowMenu] over itself when a long press ends without moving; it hides while its dropped copy glides onto it. */
@Composable
private fun DatabasePhoneCalendarRow(
    view: DatabaseView,
    row: DatabaseRow,
    selectedDay: LocalDate,
    canOpen: Boolean,
    canDrag: Boolean,
    isSettling: Boolean,
    reportsLandingBounds: Boolean,
    dragState: CalendarDragState,
    onOpen: () -> Unit,
    onDrop: () -> Unit,
    rowMenu: @Composable (row: DatabaseRow, menuState: DatabaseRowMenuState) -> Unit
) {
    val gestureCoordinates = remember { GestureCoordinates() }
    val latestOnDrop by rememberUpdatedState(onDrop)
    val latestSelectedDay by rememberUpdatedState(selectedDay)
    val isBeingDragged = dragState.draggedRowNoteId == row.noteId
    val menuState = rememberDatabaseRowMenuState()

    Box(modifier = Modifier.fillMaxWidth().phoneRowMenuArea(menuState)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = DayRowMinHeight)
                .onGloballyPositioned { coordinates ->
                    gestureCoordinates.coordinates = coordinates
                    if (reportsLandingBounds) dragState.glide.landingBoundsInRoot = coordinates.boundsInRoot()
                }
                .alpha(draggedSourceAlpha(isBeingDragged, isSettling))
                .clip(DayRowShape)
                .clickable(enabled = canOpen, onClick = onOpen)
                .dragGesture(
                    key = row.noteId,
                    isEnabled = canDrag,
                    gestureCoordinates = gestureCoordinates,
                    onStart = { pointerInRoot, pointerInRow, rowSize ->
                        dragState.startDrag(row.noteId, latestSelectedDay, pointerInRoot, pointerInRow, rowSize)
                    },
                    onMove = { dragState.pointerInRoot = it },
                    onDrop = { latestOnDrop() },
                    onCancel = { dragState.reset() },
                    onLongPressWithoutDrag = if (canOpen) ({ menuState.showsMenu = true }) else null
                )
                .padding(horizontal = DayRowHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (view.showsIcon) {
                DatabaseRowIcon(icon = row.icon, emojiStyle = MaterialTheme.typography.bodyLarge)
                Spacer(modifier = Modifier.width(DayRowIconGap))
            }
            Text(
                text = shownNoteTitle(row.title),
                style = MaterialTheme.typography.bodyLarge,
                color = if (row.title.isBlank()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        DatabaseRowMenuAtPlace(place = IntOffset.Zero) {
            rowMenu(row, menuState)
        }
    }
}

/** Returns the selected day's [dayRows] with [leavingRow] kept at its old place while it folds out of the list. */
private fun dayRowsWithLeavingRow(dayRows: List<DatabaseRow>, leavingRow: LeavingRow?): List<DatabaseRow> {
    if (leavingRow == null || dayRows.any { row -> row.noteId == leavingRow.row.noteId }) return dayRows
    return dayRows.withRowAt(leavingRow.row, leavingRow.listIndex)
}
