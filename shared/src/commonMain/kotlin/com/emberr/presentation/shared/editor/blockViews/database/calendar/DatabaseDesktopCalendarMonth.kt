// The desktop month grid of the database Calendar view: day cells, and rows drawn as bars across the days they cover, with a row menu on right-click.
package com.emberr.presentation.shared.editor.blockViews.database.calendar

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.CalendarBar
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.calendarBarsInWeek
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.util.time.DAYS_IN_WEEK
import com.emberr.domain.util.time.daysOfWeekStartingFrom
import com.emberr.domain.util.time.shortWeekdayName
import com.emberr.presentation.shared.components.drag.GestureCoordinates
import com.emberr.presentation.shared.components.drag.dragGesture
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth
import com.emberr.presentation.shared.editor.blockViews.opensMenuOnRightClick
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowChip
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenuAtPlace
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseTableBorderWidth
import com.emberr.presentation.shared.editor.blockViews.database.DropSettleMillis
import com.emberr.presentation.shared.editor.blockViews.database.WEEKEND_DAY_ALPHA
import com.emberr.presentation.shared.editor.blockViews.database.draggedSourceAlpha
import com.emberr.presentation.shared.editor.blockViews.database.isWeekend
import com.emberr.presentation.shared.editor.blockViews.database.rows.rememberDatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.rows.reportsPressPlace
import com.emberr.presentation.shared.editor.blockViews.database.shape
import com.emberr.ui.theme.LocalFirstDayOfWeek
import com.emberr.ui.theme.tableGridLineColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_new_row
import emberr.shared.generated.resources.plus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val DROP_PREVIEW_ALPHA = 0.16f
private val DayNumberRowHeight = 32.dp
private val DayNumberSize = 22.dp
private val DayCellPadding = 4.dp
private val AddRowButtonSize = 22.dp
private val AddRowButtonShape = RoundedCornerShape(6.dp)
private val WeekdayNameVerticalPadding = 6.dp
private val AddRowIconSize = 14.dp
private val BarHeight = 28.dp
private val LaneHeight = 33.dp
private val BarSideInset = 3.dp
private val WeekBottomPadding = 8.dp
private val MinimumWeekHeight = 112.dp

/** Shows the weekday names and one line per week, with rows drawn as bars across their days that open [rowMenu] on right-click. */
@Composable
internal fun DatabaseDesktopCalendarMonth(
    showsIcon: Boolean,
    gridDays: List<LocalDate>,
    shownMonth: LocalDate,
    today: LocalDate,
    rows: List<DatabaseRow>,
    dateColumn: DatabaseColumnTarget,
    inSelectionMode: Boolean,
    blocksEdits: Boolean,
    dragState: CalendarDragState,
    dropPreviewDays: ClosedRange<LocalDate>?,
    onOpenRow: (String) -> Unit,
    onAddRowOn: (LocalDate) -> Unit,
    onDrop: () -> Unit,
    rowMenu: @Composable (row: DatabaseRow, menuState: DatabaseRowMenuState) -> Unit
) {
    val lineColor = tableGridLineColor
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val lineWidth = wholePixelLineWidth(DatabaseTableBorderWidth)
                drawLine(lineColor, Offset(0f, size.height - lineWidth / 2), Offset(size.width, size.height - lineWidth / 2), lineWidth)
            }
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            daysOfWeekStartingFrom(LocalFirstDayOfWeek.current).forEach { dayOfWeek ->
                Text(
                    text = shortWeekdayName(dayOfWeek),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = DayCellPadding * 2, vertical = WeekdayNameVerticalPadding)
                )
            }
        }
        gridDays.chunked(DAYS_IN_WEEK).forEach { week ->
            key(week.first()) {
                DatabaseCalendarWeek(
                    showsIcon = showsIcon,
                    week = week,
                    shownMonth = shownMonth.month,
                    today = today,
                    rows = rows,
                    dateColumn = dateColumn,
                    inSelectionMode = inSelectionMode,
                    blocksEdits = blocksEdits,
                    dragState = dragState,
                    dropPreviewDays = dropPreviewDays,
                    lineColor = lineColor,
                    onOpenRow = onOpenRow,
                    onAddRowOn = onAddRowOn,
                    onDrop = onDrop,
                    rowMenu = rowMenu
                )
            }
        }
    }
}

/** Shows one week line: its day cells, with a + on the day under the mouse, and the bars of the rows in that week. */
@Composable
private fun DatabaseCalendarWeek(
    showsIcon: Boolean,
    week: List<LocalDate>,
    shownMonth: Month,
    today: LocalDate,
    rows: List<DatabaseRow>,
    dateColumn: DatabaseColumnTarget,
    inSelectionMode: Boolean,
    blocksEdits: Boolean,
    dragState: CalendarDragState,
    dropPreviewDays: ClosedRange<LocalDate>?,
    lineColor: Color,
    onOpenRow: (String) -> Unit,
    onAddRowOn: (LocalDate) -> Unit,
    onDrop: () -> Unit,
    rowMenu: @Composable (row: DatabaseRow, menuState: DatabaseRowMenuState) -> Unit
) {
    val bars = remember(rows, dateColumn, week.first()) { calendarBarsInWeek(rows, dateColumn, week.first()) }
    val laneCount = if (bars.isEmpty()) 0 else bars.maxOf { it.lane } + 1
    val weekHeight = maxOf(MinimumWeekHeight, DayNumberRowHeight + LaneHeight * laneCount + WeekBottomPadding)
    val shownWeekHeight by animateDpAsState(targetValue = weekHeight, animationSpec = tween(DropSettleMillis))
    var hoveredDayIndex by remember { mutableStateOf<Int?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(shownWeekHeight)
            .drawBehind { drawWeekLines(lineColor, wholePixelLineWidth(DatabaseTableBorderWidth)) }
            .trackHoveredDay { dayIndex -> hoveredDayIndex = dayIndex }
    ) {
        val dayWidth = maxWidth / DAYS_IN_WEEK
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            week.forEachIndexed { dayIndex, day ->
                DatabaseCalendarDayCell(
                    day = day,
                    isInShownMonth = day.month == shownMonth,
                    isToday = day == today,
                    isWeekend = isWeekend(day),
                    isDropPreview = dropPreviewDays?.contains(day) == true,
                    showsAddButton = hoveredDayIndex == dayIndex && !blocksEdits && !dragState.isDragging,
                    dragState = dragState,
                    onAddRow = { onAddRowOn(day) },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
        bars.forEach { bar ->
            key(bar.row.noteId) {
                val spanDays = bar.lastDayIndex - bar.firstDayIndex + 1
                val isSettling = bar.row.noteId == dragState.settlingRowNoteId
                val barMotion: AnimationSpec<Float> = if (isSettling) snap() else tween(DropSettleMillis)
                val shownFirstDayIndex by animateFloatAsState(targetValue = bar.firstDayIndex.toFloat(), animationSpec = barMotion)
                val shownLane by animateFloatAsState(targetValue = bar.lane.toFloat(), animationSpec = barMotion)
                val landingDay = dragState.landingDay
                val holdsLandingDay = isSettling && landingDay != null && landingDay in week[bar.firstDayIndex]..week[bar.lastDayIndex]
                DatabaseCalendarBar(
                    bar = bar,
                    showsIcon = showsIcon,
                    canOpen = !inSelectionMode,
                    canDrag = !blocksEdits,
                    isSettling = isSettling,
                    reportsLandingBounds = holdsLandingDay,
                    dragState = dragState,
                    onOpen = { onOpenRow(bar.row.noteId) },
                    onDrop = onDrop,
                    rowMenu = rowMenu,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (dayWidth * shownFirstDayIndex + BarSideInset).roundToPx(),
                                y = (DayNumberRowHeight + LaneHeight * shownLane).roundToPx()
                            )
                        }
                        .width(dayWidth * spanDays - BarSideInset * 2)
                        .height(BarHeight)
                )
            }
        }
    }
}

/** Draws the line above a week, its left and right edges and the lines between its days, rounded to whole pixels so no seams show. */
private fun DrawScope.drawWeekLines(color: Color, lineWidth: Float) {
    drawLine(color, Offset(0f, lineWidth / 2), Offset(size.width, lineWidth / 2), lineWidth)
    drawLine(color, Offset(lineWidth / 2, 0f), Offset(lineWidth / 2, size.height), lineWidth)
    drawLine(color, Offset(size.width - lineWidth / 2, 0f), Offset(size.width - lineWidth / 2, size.height), lineWidth)
    for (dayIndex in 1 until DAYS_IN_WEEK) {
        val x = (size.width * dayIndex / DAYS_IN_WEEK).roundToInt().toFloat()
        drawLine(color, Offset(x, 0f), Offset(x, size.height), lineWidth)
    }
}

/** Reports which day of the week line the mouse is over, or null when it leaves, even while it is over a bar. */
private fun Modifier.trackHoveredDay(onHoveredDayChange: (Int?) -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pointerX = event.changes.firstOrNull()?.position?.x ?: continue
            if (event.type == PointerEventType.Exit) {
                onHoveredDayChange(null)
            } else {
                val dayIndex = (pointerX / (size.width.toFloat() / DAYS_IN_WEEK)).toInt().coerceIn(0, DAYS_IN_WEEK - 1)
                onHoveredDayChange(dayIndex)
            }
        }
    }
}

/** Shows one day: its number, in a filled circle for today and grey outside the shown month, a light tint on weekends, a + to add a row on it, and a tint while a row is dragged over it. */
@Composable
private fun DatabaseCalendarDayCell(
    day: LocalDate,
    isInShownMonth: Boolean,
    isToday: Boolean,
    isWeekend: Boolean,
    isDropPreview: Boolean,
    showsAddButton: Boolean,
    dragState: CalendarDragState,
    onAddRow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val background = when {
        isDropPreview -> MaterialTheme.colorScheme.primary.copy(alpha = DROP_PREVIEW_ALPHA)
        isWeekend -> MaterialTheme.colorScheme.onSurface.copy(alpha = WEEKEND_DAY_ALPHA)
        else -> Color.Transparent
    }
    val numberColor = when {
        isToday -> MaterialTheme.colorScheme.onPrimary
        isInShownMonth -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.outline
    }

    // Forgets this day's place when the month changes, so drops only land on days that are shown.
    DisposableEffect(day) {
        onDispose { dragState.dayBoundsInRoot.remove(day) }
    }

    Box(
        modifier = modifier
            .background(background)
            .onGloballyPositioned { dragState.dayBoundsInRoot[day] = it.boundsInRoot() }
            .padding(DayCellPadding)
    ) {
        Box(
            modifier = Modifier
                .size(DayNumberSize)
                .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = day.day.toString(), style = MaterialTheme.typography.labelSmall, color = numberColor, maxLines = 1)
        }
        if (showsAddButton) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(AddRowButtonSize)
                    .clip(AddRowButtonShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = onAddRow),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(Res.drawable.plus),
                    contentDescription = stringResource(Res.string.database_new_row),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(AddRowIconSize)
                )
            }
        }
    }
}

/** Shows one row's bar in a week line, square where it carries on into another week, hidden while its dropped copy glides onto it, opening [rowMenu] where it is right-clicked. */
@Composable
private fun DatabaseCalendarBar(
    bar: CalendarBar,
    showsIcon: Boolean,
    canOpen: Boolean,
    canDrag: Boolean,
    isSettling: Boolean,
    reportsLandingBounds: Boolean,
    dragState: CalendarDragState,
    onOpen: () -> Unit,
    onDrop: () -> Unit,
    rowMenu: @Composable (row: DatabaseRow, menuState: DatabaseRowMenuState) -> Unit,
    modifier: Modifier = Modifier
) {
    val gestureCoordinates = remember { GestureCoordinates() }
    val latestOnDrop by rememberUpdatedState(onDrop)
    val shape = bar.shape()
    val isBeingDragged = dragState.draggedRowNoteId == bar.row.noteId
    val menuState = rememberDatabaseRowMenuState()
    var menuPlace by remember { mutableStateOf(IntOffset.Zero) }

    Box(modifier = modifier) {
        DatabaseRowChip(
            row = bar.row,
            showsIcon = showsIcon,
            shape = shape,
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coordinates ->
                    gestureCoordinates.coordinates = coordinates
                    if (reportsLandingBounds) dragState.glide.landingBoundsInRoot = coordinates.boundsInRoot()
                }
                .alpha(draggedSourceAlpha(isBeingDragged, isSettling))
                .clip(shape)
                .reportsPressPlace { pressPlace -> menuPlace = pressPlace }
                .opensMenuOnRightClick(isEnabled = canOpen) { menuState.showsMenu = true }
                .clickable(enabled = canOpen, onClick = onOpen)
                .dragGesture(
                    key = bar.row.noteId,
                    isEnabled = canDrag,
                    gestureCoordinates = gestureCoordinates,
                    onStart = { pointerInRoot, pointerInBar, barSize ->
                        dragState.startDrag(bar.row.noteId, dragState.dayAt(pointerInRoot), pointerInRoot, pointerInBar, barSize)
                    },
                    onMove = { dragState.pointerInRoot = it },
                    onDrop = { latestOnDrop() },
                    onCancel = { dragState.reset() }
                )
        )
        DatabaseRowMenuAtPlace(place = menuPlace) {
            rowMenu(bar.row, menuState)
        }
    }
}
