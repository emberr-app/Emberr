// The lines of the database Timeline view: the day or month header, one line per row, and empty lines to add rows on, all scrolling sideways together.
package com.emberr.presentation.shared.editor.blockViews.database.timeline

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.TimelineBarPart
import com.emberr.domain.database.TimelineZoom
import com.emberr.domain.database.calendarBarBetween
import com.emberr.domain.database.calendarDays
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.monthName
import com.emberr.domain.util.time.shortMonthName
import com.emberr.domain.util.time.shortWeekdayName
import com.emberr.presentation.shared.components.drag.scrollWhenPointerNearEdges
import com.emberr.presentation.shared.components.layout.horizontalScrollFromBackAndForwardButtons
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseSidePadding
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseTableBorderWidth
import com.emberr.presentation.shared.editor.blockViews.database.DateViewRowChipShape
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemZIndex
import com.emberr.presentation.shared.editor.blockViews.database.DropSettleMillis
import com.emberr.presentation.shared.editor.blockViews.database.WEEKEND_DAY_ALPHA
import com.emberr.presentation.shared.editor.blockViews.database.isWeekend
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.LocalFirstDayOfWeek
import com.emberr.ui.theme.tableGridLineColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_new_row
import emberr.shared.generated.resources.plus
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val MINIMUM_LINE_COUNT = 2
private val EdgeScrollZone = 48.dp
private val TodayRedOnLight = Color(0xFFC92A2A)
private val TodayRedOnDark = Color(0xFFFF6B6B)
private val LineHeight = 40.dp
private val OneLineHeaderHeight = 28.dp
private val TwoLineHeaderHeight = 40.dp
private val MonthHeaderLabelInset = 4.dp
private val MinimumDayLabelWidth = 22.dp
private val TodayLineWidth = 2.dp
private val AddRowIconSize = 14.dp
private const val ADD_ROW_GHOST_ALPHA = 0.06f

/** Shows the day header, one line per row and empty lines to add rows on, from edge to edge, with the days in view starting [DatabaseSidePadding] in, where [trackOffsetPixels] is measured from. */
@Composable
internal fun DatabaseTimelineGrid(
    rows: List<DatabaseRow>,
    canReorder: Boolean,
    stripDays: List<LocalDate>,
    firstStripDayIndex: Int,
    dayWidth: Dp,
    trackOffsetPixels: () -> Float,
    scroll: TimelineScroll,
    zoom: TimelineZoom,
    today: LocalDate,
    showsIcon: Boolean,
    canOpen: Boolean,
    canDrag: Boolean,
    dragState: TimelineDragState,
    dateColumn: DatabaseColumnTarget,
    landingDaysOf: (DatabaseRow) -> ClosedRange<LocalDate>?,
    onOpenRow: (String) -> Unit,
    onDrop: () -> Unit,
    onAddRowOn: (LocalDate) -> Unit,
    rowMenu: @Composable (row: DatabaseRow, menuState: DatabaseRowMenuState) -> Unit
) {
    val lineColor = tableGridLineColor
    val weekendColor = MaterialTheme.colorScheme.onSurface.copy(alpha = WEEKEND_DAY_ALPHA)
    val todayColor = if (LocalAppIsDark.current) TodayRedOnDark else TodayRedOnLight
    val headerHeight = timelineHeaderHeight(zoom)
    val emptyLineCount = maxOf(MINIMUM_LINE_COUNT - rows.size, 1)
    val density = LocalDensity.current
    val lineHeightPixels = with(density) { LineHeight.toPx() }
    val dayWidthPixels = with(density) { dayWidth.toPx() }
    val edgeScrollZonePixels = with(density) { EdgeScrollZone.toPx() }
    val trackWidth = dayWidth * stripDays.size
    val firstStripDay = stripDays.first()
    val lastStripDay = stripDays.last()
    val targetLineIndex = targetLineIndexOf(dragState, rows, canReorder)
    var viewportLeftInRoot by remember { mutableFloatStateOf(0f) }
    var viewportWidthPixels by remember { mutableIntStateOf(0) }

    // Scrolls the days sideways while a dragged bar is near the left or right edge.
    LaunchedEffect(dragState.isDragging) {
        while (dragState.isDragging) {
            scroll.scrollableState.scrollWhenPointerNearEdges(
                pointerX = dragState.pointerInRoot.x - viewportLeftInRoot,
                viewportWidthPx = viewportWidthPixels,
                edgeZonePx = edgeScrollZonePixels
            )
            withFrameNanos { }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .onGloballyPositioned { coordinates ->
                viewportLeftInRoot = coordinates.positionInRoot().x
                viewportWidthPixels = coordinates.size.width
            }
            .horizontalScrollFromBackAndForwardButtons(scroll.scrollableState, movesPaperGrain = false)
            .scrollable(scroll.scrollableState, Orientation.Horizontal, reverseDirection = true)
    ) {
        Column(
            modifier = Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .width(trackWidth)
                .offset { IntOffset((DatabaseSidePadding.toPx() + trackOffsetPixels()).roundToInt(), 0) }
                .drawBehind {
                    if (zoom.marksMonths()) drawMonthStarts(stripDays, dayWidthPixels, lineColor) else drawWeekends(stripDays, dayWidthPixels, weekendColor)
                    drawToday(stripDays, dayWidthPixels, today, todayColor, TodayLineWidth.toPx())
                }
        ) {
            val headerModifier = Modifier.fillMaxWidth().height(headerHeight).drawBottomLine(lineColor)
            if (zoom.marksMonths()) {
                DatabaseTimelineMonthHeader(stripDays = stripDays, zoom = zoom, dayWidth = dayWidth, modifier = headerModifier)
            } else {
                DatabaseTimelineDayHeader(
                    stripDays = stripDays,
                    zoom = zoom,
                    today = today,
                    todayColor = todayColor,
                    dayWidth = dayWidth,
                    modifier = headerModifier
                )
            }
            rows.forEachIndexed { lineIndex, row ->
                key(row.noteId) {
                    DatabaseTimelineLine(
                        row = row,
                        lineIndex = lineIndex,
                        targetLineIndex = targetLineIndex,
                        landingDays = landingDaysOf(row),
                        firstStripDay = firstStripDay,
                        lastStripDay = lastStripDay,
                        firstStripDayIndex = firstStripDayIndex,
                        dayWidth = dayWidth,
                        dayWidthPixels = dayWidthPixels,
                        lineHeightPixels = lineHeightPixels,
                        trackWidth = trackWidth,
                        trackOffsetPixels = trackOffsetPixels,
                        lineColor = lineColor,
                        canReorder = canReorder,
                        showsIcon = showsIcon,
                        canOpen = canOpen,
                        canDrag = canDrag,
                        dragState = dragState,
                        dateColumn = dateColumn,
                        onOpen = { onOpenRow(row.noteId) },
                        onDrop = onDrop,
                        rowMenu = rowMenu
                    )
                }
            }
            repeat(emptyLineCount) {
                DatabaseTimelineEmptyLine(
                    stripDays = stripDays,
                    dayWidth = dayWidth,
                    canAdd = canDrag && !dragState.isDragging,
                    lineColor = lineColor,
                    onAddRowOn = onAddRowOn
                )
            }
        }
    }
}

/** Shows one row's line, sliding to its place when rows reorder, with its bar and the faint spot a dragged bar lands on. */
@Composable
private fun DatabaseTimelineLine(
    row: DatabaseRow,
    lineIndex: Int,
    targetLineIndex: Int?,
    landingDays: ClosedRange<LocalDate>?,
    firstStripDay: LocalDate,
    lastStripDay: LocalDate,
    firstStripDayIndex: Int,
    dayWidth: Dp,
    dayWidthPixels: Float,
    lineHeightPixels: Float,
    trackWidth: Dp,
    trackOffsetPixels: () -> Float,
    lineColor: Color,
    canReorder: Boolean,
    showsIcon: Boolean,
    canOpen: Boolean,
    canDrag: Boolean,
    dragState: TimelineDragState,
    dateColumn: DatabaseColumnTarget,
    onOpen: () -> Unit,
    onDrop: () -> Unit,
    rowMenu: @Composable (row: DatabaseRow, menuState: DatabaseRowMenuState) -> Unit
) {
    val isDraggedRow = row.noteId == dragState.draggedRowNoteId
    val isMovingWholeBar = isDraggedRow && dragState.draggedPart == TimelineBarPart.WHOLE
    val savedDays = row.calendarDays(dateColumn)
    val barDays = if (isMovingWholeBar) savedDays else landingDays
    val keepsWholeBar = isDraggedRow && savedDays != null
    val barRangeStart = if (keepsWholeBar) minOf(firstStripDay, savedDays.start) else firstStripDay
    val barRangeEnd = if (keepsWholeBar) maxOf(lastStripDay, savedDays.endInclusive) else lastStripDay
    val bar = if (barDays == null) null else calendarBarBetween(row, barDays, barRangeStart, barRangeEnd)
    val barDayCount = if (barDays == null) 0 else barDays.start.daysUntil(barDays.endInclusive) + 1
    val landingBar = if (isMovingWholeBar && landingDays != null) {
        calendarBarBetween(row, landingDays, firstStripDay, lastStripDay)
    } else {
        null
    }
    val linesMoved = if (isDraggedRow && targetLineIndex != null) targetLineIndex - lineIndex else 0
    val isSettlingRow = row.noteId == dragState.settlingRowNoteId
    val lineTop by animateFloatAsState(targetValue = lineIndex * lineHeightPixels, animationSpec = tween(DropSettleMillis))
    Box(
        modifier = Modifier
            .zIndex(if (isDraggedRow || isSettlingRow) DraggedItemZIndex else 0f)
            .offset { IntOffset(0, (lineTop - lineIndex * lineHeightPixels).roundToInt()) }
            .fillMaxWidth()
            .height(LineHeight)
            .drawBottomLine(lineColor)
    ) {
        if (landingBar != null) {
            DatabaseTimelineLandingSpot(
                bar = landingBar,
                firstStripDayIndex = firstStripDayIndex,
                dayWidth = dayWidth,
                linesMoved = linesMoved,
                lineHeightPixels = lineHeightPixels
            )
        }
        if (bar != null) {
            DatabaseTimelineBar(
                bar = bar,
                barDayCount = barDayCount,
                barRangeStartIndex = firstStripDayIndex + firstStripDay.daysUntil(barRangeStart),
                firstStripDayIndex = firstStripDayIndex,
                dayWidth = dayWidth,
                dayWidthPixels = dayWidthPixels,
                lineHeightPixels = lineHeightPixels,
                followsPointer = isMovingWholeBar,
                isSettling = isSettlingRow,
                canMoveUpAndDown = canReorder,
                trackWidth = trackWidth,
                trackOffsetPixels = trackOffsetPixels,
                showsIcon = showsIcon,
                canOpen = canOpen,
                canDrag = canDrag,
                dragState = dragState,
                onOpen = onOpen,
                onDrop = onDrop,
                rowMenu = rowMenu
            )
        }
    }
}

/** Draws a line along the bottom edge, rounded to whole pixels. */
private fun Modifier.drawBottomLine(color: Color): Modifier = drawBehind {
    val lineWidth = wholePixelLineWidth(DatabaseTableBorderWidth)
    drawLine(color, Offset(0f, size.height - lineWidth / 2), Offset(size.width, size.height - lineWidth / 2), lineWidth)
}

/** Returns whether [this] zoom is so wide that the header names months and thin lines mark where months start, in place of weekend tints. */
private fun TimelineZoom.marksMonths(): Boolean = this == TimelineZoom.QUARTER || this == TimelineZoom.YEAR

/** Returns how tall the header is: two lines when it shows weekday names or week start dates under its main labels. */
private fun timelineHeaderHeight(zoom: TimelineZoom): Dp = when (zoom) {
    TimelineZoom.WEEK, TimelineZoom.QUARTER -> TwoLineHeaderHeight
    TimelineZoom.MONTH, TimelineZoom.YEAR -> OneLineHeaderHeight
}

/** Tints the weekend days, each [dayWidthPixels] wide, with edges rounded to whole pixels. */
private fun DrawScope.drawWeekends(stripDays: List<LocalDate>, dayWidthPixels: Float, weekendColor: Color) {
    stripDays.forEachIndexed { dayIndex, day ->
        if (isWeekend(day)) {
            val left = (dayWidthPixels * dayIndex).roundToInt().toFloat()
            val right = (dayWidthPixels * (dayIndex + 1)).roundToInt().toFloat()
            drawRect(weekendColor, topLeft = Offset(left, 0f), size = Size(right - left, size.height))
        }
    }
}

/** Draws a thin line, rounded to whole pixels, down the left edge of each month's first day, with days [dayWidthPixels] wide. */
private fun DrawScope.drawMonthStarts(stripDays: List<LocalDate>, dayWidthPixels: Float, lineColor: Color) {
    val lineWidth = wholePixelLineWidth(DatabaseTableBorderWidth)
    stripDays.forEachIndexed { dayIndex, day ->
        if (day.day == 1) {
            val x = (dayWidthPixels * dayIndex).roundToInt() + lineWidth / 2
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), lineWidth)
        }
    }
}

/** Draws a line down the middle of today, with days [dayWidthPixels] wide. */
private fun DrawScope.drawToday(stripDays: List<LocalDate>, dayWidthPixels: Float, today: LocalDate, todayColor: Color, todayLineWidth: Float) {
    val todayIndex = stripDays.indexOf(today)
    if (todayIndex >= 0) {
        val x = dayWidthPixels * todayIndex + dayWidthPixels / 2
        drawLine(todayColor, Offset(x, 0f), Offset(x, size.height), todayLineWidth)
    }
}

/** Shows each day's number, today's in [todayColor], with weekday names in the week zoom; narrow days label only every few days. */
@Composable
private fun DatabaseTimelineDayHeader(
    stripDays: List<LocalDate>,
    zoom: TimelineZoom,
    today: LocalDate,
    todayColor: Color,
    dayWidth: Dp,
    modifier: Modifier = Modifier
) {
    val labelEveryDays = ceil(MinimumDayLabelWidth / dayWidth).toInt().coerceAtLeast(1)
    Row(modifier = modifier) {
        stripDays.forEach { day ->
            Column(
                modifier = Modifier.width(dayWidth).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (today.daysUntil(day).mod(labelEveryDays) == 0) {
                    if (zoom == TimelineZoom.WEEK) {
                        Text(
                            text = shortWeekdayName(day.dayOfWeek),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Text(
                        text = day.day.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (day == today) FontWeight.Bold else null,
                        color = if (day == today) todayColor else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/** Shows each month's name at its first day, full in the quarter zoom and short in the year zoom, with the date each week starts under it in the quarter zoom. */
@Composable
private fun DatabaseTimelineMonthHeader(stripDays: List<LocalDate>, zoom: TimelineZoom, dayWidth: Dp, modifier: Modifier = Modifier) {
    val showsWeekStarts = zoom == TimelineZoom.QUARTER
    val usesFullMonthNames = zoom == TimelineZoom.QUARTER
    val firstDayOfWeek = LocalFirstDayOfWeek.current
    Column(modifier = modifier) {
        DatabaseTimelineHeaderLabelLine(
            stripDays = stripDays,
            dayWidth = dayWidth,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            labelOf = { day -> monthLabelOf(day, isFullName = usesFullMonthNames) }
        )
        if (showsWeekStarts) {
            DatabaseTimelineHeaderLabelLine(
                stripDays = stripDays,
                dayWidth = dayWidth,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.weight(1f),
                labelOf = { day -> weekStartLabelOf(day, firstDayOfWeek) }
            )
        }
    }
}

/** Returns the month's name, full or short, on the first day of a month, and null on every other day. */
private fun monthLabelOf(day: LocalDate, isFullName: Boolean): String? {
    if (day.day != 1) return null
    if (isFullName) return monthName(day.month)
    return shortMonthName(day.month)
}

/** Returns the day's number on the first day of a week, and null on every other day. */
private fun weekStartLabelOf(day: LocalDate, firstDayOfWeek: DayOfWeek): String? {
    if (day.dayOfWeek != firstDayOfWeek) return null
    return day.day.toString()
}

/** Shows a label at the start of each day that [labelOf] names, in one line across the header. */
@Composable
private fun DatabaseTimelineHeaderLabelLine(
    stripDays: List<LocalDate>,
    dayWidth: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    labelOf: (LocalDate) -> String?
) {
    Box(modifier = modifier.fillMaxWidth()) {
        stripDays.forEachIndexed { dayIndex, day ->
            val label = labelOf(day)
            if (label != null) {
                DatabaseTimelineHeaderLabel(
                    text = label,
                    color = color,
                    modifier = Modifier.align(Alignment.CenterStart).offset(x = dayWidth * dayIndex + MonthHeaderLabelInset)
                )
            }
        }
    }
}

/** Shows one small one-line label in the month header. */
@Composable
private fun DatabaseTimelineHeaderLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}

/** Shows an empty line that adds a row on the day clicked, with a faint + on the day under the mouse on desktop. */
@Composable
private fun DatabaseTimelineEmptyLine(
    stripDays: List<LocalDate>,
    dayWidth: Dp,
    canAdd: Boolean,
    lineColor: Color,
    onAddRowOn: (LocalDate) -> Unit
) {
    var hoveredDayIndex by remember { mutableStateOf<Int?>(null) }
    val latestOnAddRowOn by rememberUpdatedState(onAddRowOn)
    val shownGhostDayIndex = hoveredDayIndex
    val ghostWidth = maxOf(dayWidth - barSideInset(dayWidth) * 2, BarHeight)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(LineHeight)
            .drawBottomLine(lineColor)
            .pointerInput(canAdd, stripDays) {
                if (!canAdd) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pointerX = event.changes.firstOrNull()?.position?.x ?: continue
                        hoveredDayIndex = if (event.type == PointerEventType.Exit) null else dayIndexAt(pointerX, size.width, stripDays.size)
                    }
                }
            }
            .pointerInput(canAdd, stripDays) {
                if (!canAdd) return@pointerInput
                detectTapGestures { tap -> latestOnAddRowOn(stripDays[dayIndexAt(tap.x, size.width, stripDays.size)]) }
            }
    ) {
        if (canAdd && isDesktopPlatform && shownGhostDayIndex != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = dayWidth * shownGhostDayIndex + (dayWidth - ghostWidth) / 2)
                    .width(ghostWidth)
                    .height(BarHeight)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = ADD_ROW_GHOST_ALPHA), DateViewRowChipShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(Res.drawable.plus),
                    contentDescription = stringResource(Res.string.database_new_row),
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(AddRowIconSize)
                )
            }
        }
    }
}

/** Returns which of [dayCount] equal days the point [x] pixels from the left falls on, in a line [width] pixels wide. */
private fun dayIndexAt(x: Float, width: Int, dayCount: Int): Int =
    (x / (width.toFloat() / dayCount)).toInt().coerceIn(0, dayCount - 1)
