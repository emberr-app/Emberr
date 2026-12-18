// The lines of the database Timeline view: the day header, one line per row, and empty lines to add rows on, all scrolling sideways together.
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
import com.emberr.domain.database.calendarBarBetween
import com.emberr.domain.database.calendarDays
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseDateGrouping
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.shortWeekdayName
import com.emberr.presentation.shared.components.drag.scrollWhenPointerNearEdges
import com.emberr.presentation.shared.components.layout.horizontalScrollFromBackAndForwardButtons
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseTableBorderWidth
import com.emberr.presentation.shared.editor.blockViews.database.DateViewRowChipShape
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemZIndex
import com.emberr.presentation.shared.editor.blockViews.database.DropSettleMillis
import com.emberr.presentation.shared.editor.blockViews.database.WEEKEND_DAY_ALPHA
import com.emberr.presentation.shared.editor.blockViews.database.isWeekend
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.tableGridLineColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_new_row
import emberr.shared.generated.resources.plus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val MINIMUM_LINE_COUNT = 3
private val EdgeScrollZone = 48.dp
private val TodayRedOnLight = Color(0xFFC92A2A)
private val TodayRedOnDark = Color(0xFFFF6B6B)
private val LineHeight = 40.dp
private val MonthDayHeaderHeight = 28.dp
private val WeekDayHeaderHeight = 40.dp
private val MinimumDayLabelWidth = 22.dp
private val TodayLineWidth = 2.dp
private val AddRowIconSize = 14.dp
private const val ADD_ROW_GHOST_ALPHA = 0.06f

/** Shows the day header, one line per row and at least one empty line to add rows on, all moving sideways together when swiped or scrolled. */
@Composable
internal fun DatabaseTimelineGrid(
    rows: List<DatabaseRow>,
    canReorder: Boolean,
    shownDays: List<LocalDate>,
    firstShownDayIndex: Int,
    dayWidth: Dp,
    trackOffsetPixels: () -> Float,
    scroll: TimelineScroll,
    zoom: DatabaseDateGrouping,
    today: LocalDate,
    showsIcon: Boolean,
    canOpen: Boolean,
    canDrag: Boolean,
    dragState: TimelineDragState,
    dateColumn: DatabaseColumnTarget,
    landingDaysOf: (DatabaseRow) -> ClosedRange<LocalDate>?,
    onOpenRow: (String) -> Unit,
    onDrop: () -> Unit,
    onAddRowOn: (LocalDate) -> Unit
) {
    val lineColor = tableGridLineColor
    val weekendColor = MaterialTheme.colorScheme.onSurface.copy(alpha = WEEKEND_DAY_ALPHA)
    val todayColor = if (LocalAppIsDark.current) TodayRedOnDark else TodayRedOnLight
    val headerHeight = if (zoom == DatabaseDateGrouping.WEEK) WeekDayHeaderHeight else MonthDayHeaderHeight
    val emptyLineCount = maxOf(MINIMUM_LINE_COUNT - rows.size, 1)
    val density = LocalDensity.current
    val lineHeightPixels = with(density) { LineHeight.toPx() }
    val dayWidthPixels = with(density) { dayWidth.toPx() }
    val edgeScrollZonePixels = with(density) { EdgeScrollZone.toPx() }
    val trackWidth = dayWidth * shownDays.size
    val firstShownDay = shownDays.first()
    val lastShownDay = shownDays.last()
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
                .offset { IntOffset(trackOffsetPixels().roundToInt(), 0) }
                .drawBehind { drawWeekendsAndToday(shownDays, today, weekendColor, todayColor, TodayLineWidth.toPx()) }
        ) {
            DatabaseTimelineDayHeader(
                shownDays = shownDays,
                zoom = zoom,
                today = today,
                todayColor = todayColor,
                dayWidth = dayWidth,
                modifier = Modifier.fillMaxWidth().height(headerHeight).drawBottomLine(lineColor)
            )
            rows.forEachIndexed { lineIndex, row ->
                key(row.noteId) {
                    DatabaseTimelineLine(
                        row = row,
                        lineIndex = lineIndex,
                        targetLineIndex = targetLineIndex,
                        landingDays = landingDaysOf(row),
                        firstShownDay = firstShownDay,
                        lastShownDay = lastShownDay,
                        firstShownDayIndex = firstShownDayIndex,
                        dayWidth = dayWidth,
                        dayWidthPixels = dayWidthPixels,
                        lineHeightPixels = lineHeightPixels,
                        trackWidth = trackWidth,
                        lineColor = lineColor,
                        canReorder = canReorder,
                        showsIcon = showsIcon,
                        canOpen = canOpen,
                        canDrag = canDrag,
                        dragState = dragState,
                        dateColumn = dateColumn,
                        onOpen = { onOpenRow(row.noteId) },
                        onDrop = onDrop
                    )
                }
            }
            repeat(emptyLineCount) {
                DatabaseTimelineEmptyLine(
                    shownDays = shownDays,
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
    firstShownDay: LocalDate,
    lastShownDay: LocalDate,
    firstShownDayIndex: Int,
    dayWidth: Dp,
    dayWidthPixels: Float,
    lineHeightPixels: Float,
    trackWidth: Dp,
    lineColor: Color,
    canReorder: Boolean,
    showsIcon: Boolean,
    canOpen: Boolean,
    canDrag: Boolean,
    dragState: TimelineDragState,
    dateColumn: DatabaseColumnTarget,
    onOpen: () -> Unit,
    onDrop: () -> Unit
) {
    val isDraggedRow = row.noteId == dragState.draggedRowNoteId
    val isMovingWholeBar = isDraggedRow && dragState.draggedPart == TimelineBarPart.WHOLE
    val savedDays = row.calendarDays(dateColumn)
    val barDays = if (isMovingWholeBar) savedDays else landingDays
    val keepsWholeBar = isDraggedRow && savedDays != null
    val barRangeStart = if (keepsWholeBar) minOf(firstShownDay, savedDays.start) else firstShownDay
    val barRangeEnd = if (keepsWholeBar) maxOf(lastShownDay, savedDays.endInclusive) else lastShownDay
    val bar = if (barDays == null) null else calendarBarBetween(row, barDays, barRangeStart, barRangeEnd)
    val landingBar = if (isMovingWholeBar && landingDays != null) {
        calendarBarBetween(row, landingDays, firstShownDay, lastShownDay)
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
                firstShownDayIndex = firstShownDayIndex,
                dayWidth = dayWidth,
                linesMoved = linesMoved,
                lineHeightPixels = lineHeightPixels
            )
        }
        if (bar != null) {
            DatabaseTimelineBar(
                bar = bar,
                barRangeStartIndex = firstShownDayIndex + firstShownDay.daysUntil(barRangeStart),
                firstShownDayIndex = firstShownDayIndex,
                dayWidth = dayWidth,
                dayWidthPixels = dayWidthPixels,
                lineHeightPixels = lineHeightPixels,
                followsPointer = isMovingWholeBar,
                isSettling = isSettlingRow,
                canMoveUpAndDown = canReorder,
                trackWidth = trackWidth,
                showsIcon = showsIcon,
                canOpen = canOpen,
                canDrag = canDrag,
                dragState = dragState,
                onOpen = onOpen,
                onDrop = onDrop
            )
        }
    }
}

/** Draws a line along the bottom edge, rounded to whole pixels. */
private fun Modifier.drawBottomLine(color: Color): Modifier = drawBehind {
    val lineWidth = wholePixelLineWidth(DatabaseTableBorderWidth)
    drawLine(color, Offset(0f, size.height - lineWidth / 2), Offset(size.width, size.height - lineWidth / 2), lineWidth)
}

/** Tints the weekend days with edges rounded to whole pixels, and draws a line down the middle of today. */
private fun DrawScope.drawWeekendsAndToday(
    shownDays: List<LocalDate>,
    today: LocalDate,
    weekendColor: Color,
    todayColor: Color,
    todayLineWidth: Float
) {
    val dayWidth = size.width / shownDays.size
    shownDays.forEachIndexed { dayIndex, day ->
        if (isWeekend(day)) {
            val left = (dayWidth * dayIndex).roundToInt().toFloat()
            val right = (dayWidth * (dayIndex + 1)).roundToInt().toFloat()
            drawRect(weekendColor, topLeft = Offset(left, 0f), size = Size(right - left, size.height))
        }
    }
    val todayIndex = shownDays.indexOf(today)
    if (todayIndex >= 0) {
        val x = dayWidth * todayIndex + dayWidth / 2
        drawLine(todayColor, Offset(x, 0f), Offset(x, size.height), todayLineWidth)
    }
}

/** Shows each day's number, today's in [todayColor], with weekday names in the week zoom; narrow days label only every few days. */
@Composable
private fun DatabaseTimelineDayHeader(
    shownDays: List<LocalDate>,
    zoom: DatabaseDateGrouping,
    today: LocalDate,
    todayColor: Color,
    dayWidth: Dp,
    modifier: Modifier = Modifier
) {
    val labelEveryDays = ceil(MinimumDayLabelWidth / dayWidth).toInt().coerceAtLeast(1)
    Row(modifier = modifier) {
        shownDays.forEach { day ->
            Column(
                modifier = Modifier.width(dayWidth).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (today.daysUntil(day).mod(labelEveryDays) == 0) {
                    if (zoom == DatabaseDateGrouping.WEEK) {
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

/** Shows an empty line that adds a row on the day clicked, with a faint + on the day under the mouse on desktop. */
@Composable
private fun DatabaseTimelineEmptyLine(
    shownDays: List<LocalDate>,
    dayWidth: Dp,
    canAdd: Boolean,
    lineColor: Color,
    onAddRowOn: (LocalDate) -> Unit
) {
    var hoveredDayIndex by remember { mutableStateOf<Int?>(null) }
    val latestOnAddRowOn by rememberUpdatedState(onAddRowOn)
    val shownGhostDayIndex = hoveredDayIndex

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(LineHeight)
            .drawBottomLine(lineColor)
            .pointerInput(canAdd, shownDays) {
                if (!canAdd) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pointerX = event.changes.firstOrNull()?.position?.x ?: continue
                        hoveredDayIndex = if (event.type == PointerEventType.Exit) null else dayIndexAt(pointerX, size.width, shownDays.size)
                    }
                }
            }
            .pointerInput(canAdd, shownDays) {
                if (!canAdd) return@pointerInput
                detectTapGestures { tap -> latestOnAddRowOn(shownDays[dayIndexAt(tap.x, size.width, shownDays.size)]) }
            }
    ) {
        if (canAdd && isDesktopPlatform && shownGhostDayIndex != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = dayWidth * shownGhostDayIndex + BarSideInset)
                    .width(dayWidth - BarSideInset * 2)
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
