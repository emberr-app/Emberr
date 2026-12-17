// The strip of all-day events and to-dos above the day and week grid, and the sheet that lists them when they do not fit.
package com.emberr.presentation.calendar

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.isBirthday
import com.emberr.domain.calendar.isTask
import com.emberr.domain.calendar.lastShownDate
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.triggerHapticFeedback
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.tasks.TaskStatusCheckbox
import com.emberr.presentation.shared.components.tasks.showsInProgressMark
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.presentation.shared.components.colorpicker.readableTextColorOn
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_all_day_on_date
import emberr.shared.generated.resources.calendar_hidden_more
import kotlin.math.roundToInt
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

const val MAX_ALL_DAY_ROWS_SHOWN = 2

private val AllDayBarHeight = 28.dp
private val AllDayBarGap = 2.dp
private val AllDayBarInset = 2.dp
private val AllDayBarCorner = 6.dp
private val AllDayStripVerticalPadding = 4.dp
private val AllDayMoreLineHeight = 18.dp
private val EmptyAllDayStripHeight = 36.dp
private val ColumnDividerThickness = 1.dp
private val DesktopEdgeHandleWidth = 6.dp
private val TouchEdgeHandleWidth = 14.dp
private val NarrowestAllDayBarWithCheckbox = 56.dp
private val AllDayBarCheckboxSize = 18.dp

data class AllDayBar(
    val item: CalendarItem,
    val firstColumn: Int,
    val lastColumn: Int,
    val row: Int,
    val startsBeforeWindow: Boolean,
    val endsAfterWindow: Boolean
)

data class AllDayStripLayout(
    val shownBars: List<AllDayBar>,
    val shownRowCount: Int,
    val hiddenCountByColumn: List<Int>
) {
    val hasHiddenBars: Boolean get() = hiddenCountByColumn.any { it > 0 }
}

enum class AllDayDragKind { MOVE, START_EDGE, END_EDGE }

data class AllDaySpanPreview(
    val item: CalendarItem,
    val startDate: LocalDate,
    val lengthInDays: Int,
    val dropsIntoTimeline: Boolean = false
) {
    val isUnchanged: Boolean
        get() = startDate.toString() == item.dateString && lengthInDays == item.allDay?.lengthInDays
}

class AllDayDragState {
    var selectedItem by mutableStateOf<CalendarItem?>(null)
    var preview by mutableStateOf<AllDaySpanPreview?>(null)
    var isDragging = false
}

/** Works out an all-day item's new first day and length while it is moved or one of its edges is dragged. */
fun draggedAllDaySpan(item: CalendarItem, kind: AllDayDragKind, draggedDays: Int): AllDaySpanPreview {
    val startDate = LocalDate.parse(item.dateString)
    val lengthInDays = (item.allDay?.lengthInDays ?: 1).coerceAtLeast(1)
    return when (kind) {
        AllDayDragKind.MOVE -> AllDaySpanPreview(item, startDate.plus(draggedDays, DateTimeUnit.DAY), lengthInDays)
        AllDayDragKind.START_EDGE -> {
            val shiftedDays = minOf(draggedDays, lengthInDays - 1)
            AllDaySpanPreview(item, startDate.plus(shiftedDays, DateTimeUnit.DAY), lengthInDays - shiftedDays)
        }
        AllDayDragKind.END_EDGE -> AllDaySpanPreview(item, startDate, (lengthInDays + draggedDays).coerceAtLeast(1))
    }
}

private data class AllDayItemInWindow(val item: CalendarItem, val startDate: LocalDate, val lastDate: LocalDate)

/** Places all-day events and tasks in rows so overlapping ones don't cover each other, and counts the ones that don't fit per day. */
fun layoutAllDayStrip(items: List<CalendarItem>, windowDates: List<LocalDate>): AllDayStripLayout {
    val windowStart = windowDates.first()
    val windowEnd = windowDates.last()
    val itemsInWindow = items
        .filter { it.allDay != null }
        .map { item -> AllDayItemInWindow(item, LocalDate.parse(item.dateString), item.lastShownDate()) }
        .filter { it.startDate <= windowEnd && it.lastDate >= windowStart }
        .sortedWith(
            compareBy<AllDayItemInWindow> { it.startDate }
                .thenByDescending { it.startDate.daysUntil(it.lastDate) }
                .thenBy { it.item.title }
        )

    val occupiedColumnsByRow = mutableListOf<BooleanArray>()
    val bars = itemsInWindow.map { (item, startDate, lastDate) ->
        val firstColumn = windowStart.daysUntil(maxOf(startDate, windowStart))
        val lastColumn = windowStart.daysUntil(minOf(lastDate, windowEnd))
        val columns = firstColumn..lastColumn
        var row = occupiedColumnsByRow.indexOfFirst { occupied -> columns.none { occupied[it] } }
        if (row == -1) {
            occupiedColumnsByRow.add(BooleanArray(windowDates.size))
            row = occupiedColumnsByRow.lastIndex
        }
        columns.forEach { occupiedColumnsByRow[row][it] = true }
        AllDayBar(
            item = item,
            firstColumn = firstColumn,
            lastColumn = lastColumn,
            row = row,
            startsBeforeWindow = startDate < windowStart,
            endsAfterWindow = lastDate > windowEnd
        )
    }

    val (shownBars, hiddenBars) = bars.partition { it.row < MAX_ALL_DAY_ROWS_SHOWN }
    return AllDayStripLayout(
        shownBars = shownBars,
        shownRowCount = minOf(occupiedColumnsByRow.size, MAX_ALL_DAY_ROWS_SHOWN),
        hiddenCountByColumn = windowDates.indices.map { column ->
            hiddenBars.count { column in it.firstColumn..it.lastColumn }
        }
    )
}

/** Returns true when a bar that covers this many day columns is wide enough to show a task's checkbox. */
private fun isWideEnoughForCheckbox(columnStep: Dp, columnsCovered: Int): Boolean =
    columnStep * columnsCovered >= NarrowestAllDayBarWithCheckbox

/** The strip above the time grid that shows all-day events and tasks as bars you can tap, move and stretch. */
@Composable
fun AllDayStrip(
    windowDates: List<LocalDate>,
    items: List<CalendarItem>,
    categories: List<CalendarCategory>,
    dragState: AllDayDragState,
    moveTracker: ItemMoveTracker,
    onItemClick: (CalendarItem) -> Unit,
    onTaskDoneChange: (CalendarItem, Boolean) -> Unit,
    onEmptyDateClick: (LocalDate) -> Unit,
    onMoreClick: (LocalDate) -> Unit,
    onDropIntoTimeline: (ItemMovePreview) -> Unit,
    onAllDaySpanChange: (AllDaySpanPreview) -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = remember(items, windowDates) { layoutAllDayStrip(items, windowDates) }
    val density = LocalDensity.current
    LaunchedEffect(items) {
        if (!dragState.isDragging) dragState.preview = null
    }
    val rowsHeight = AllDayBarHeight * layout.shownRowCount + AllDayBarGap * (layout.shownRowCount - 1).coerceAtLeast(0)
    val moreLineHeight = if (layout.hasHiddenBars) AllDayBarGap + AllDayMoreLineHeight else 0.dp
    val isReceivingTimedItem = moveTracker.preview?.becomesAllDay == true
    val targetHeight = if (layout.shownBars.isEmpty() && !isReceivingTimedItem) {
        0.dp
    } else {
        maxOf(EmptyAllDayStripHeight, AllDayStripVerticalPadding * 2 + rowsHeight + moreLineHeight)
    }
    val stripHeight by animateDpAsState(targetHeight, label = "AllDayStripHeight")
    val emptyAreaInteractionSource = remember { MutableInteractionSource() }
    var stripCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Row(modifier = modifier.fillMaxWidth().height(stripHeight)) {
        Box(modifier = Modifier.width(56.dp))

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clipToBounds()
                .onPlaced { stripCoordinates = it }
        ) {
            val columnWidth = (maxWidth - ColumnDividerThickness * (windowDates.size - 1)) / windowDates.size
            val columnStep = columnWidth + ColumnDividerThickness
            val columnStepPx = with(density) { columnStep.toPx() }
            val isNarrow = windowDates.size >= 7

            /** Returns true when the finger has moved below the strip, into the time grid. */
            fun isBelowStrip(pointerInWindow: Offset): Boolean {
                val strip = stripCoordinates?.takeIf { it.isAttached } ?: return false
                return pointerInWindow.y > strip.positionInWindow().y + strip.size.height
            }

            /** Updates the dragged bar's preview, and hands the item to the time grid when it is dragged below the strip. */
            fun showDragPreview(item: CalendarItem, kind: AllDayDragKind, dragX: Float, pointerInWindow: Offset, pointerId: PointerId?) {
                dragState.isDragging = true
                if (kind == AllDayDragKind.MOVE && pointerId != null && isBelowStrip(pointerInWindow)) {
                    if (moveTracker.activeMove == null) {
                        moveTracker.startFromAllDayStrip(item, pointerId, pointerInWindow)
                    } else {
                        moveTracker.moveTo(pointerInWindow)
                    }
                } else if (moveTracker.activeMove?.startedInAllDayStrip == true) {
                    moveTracker.cancelMove()
                }
                dragState.preview = draggedAllDaySpan(item, kind, (dragX / columnStepPx).roundToInt())
                    .copy(dropsIntoTimeline = moveTracker.activeMove?.startedInAllDayStrip == true)
            }

            /** Ends a drag: saves the new days, drops the item into the time grid, or puts it back if the drag was cancelled. */
            fun finishDrag(released: Boolean) {
                dragState.isDragging = false
                val preview = dragState.preview
                if (preview?.dropsIntoTimeline == true) {
                    val timedPreview = if (released) {
                        moveTracker.finish()
                    } else {
                        moveTracker.cancelMove()
                        null
                    }
                    if (timedPreview == null) dragState.preview = null else onDropIntoTimeline(timedPreview)
                    return
                }
                when {
                    !released || preview == null || preview.isUnchanged -> dragState.preview = null
                    else -> onAllDaySpanChange(preview)
                }
            }

            Row(modifier = Modifier.fillMaxSize()) {
                windowDates.forEachIndexed { index, date ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(interactionSource = emptyAreaInteractionSource, indication = null) {
                                if (dragState.selectedItem != null) dragState.selectedItem = null else onEmptyDateClick(date)
                            }
                    )
                    if (index != windowDates.lastIndex) {
                        VerticalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f).orHighContrastLine(),
                            thickness = ColumnDividerThickness,
                            modifier = Modifier.fillMaxHeight()
                        )
                    }
                }
            }

            layout.shownBars.forEach { bar ->
                key(bar.item.kind, bar.item.id, bar.item.occurrenceDateString) {
                    val columnsCovered = bar.lastColumn - bar.firstColumn + 1
                    val isDraggedAway = bar.item.isSameOccurrenceAs(dragState.preview?.item)
                    AllDayBarChip(
                        item = bar.item,
                        category = categories.firstOrNull { it.id == bar.item.categoryId },
                        startsBeforeWindow = bar.startsBeforeWindow,
                        endsAfterWindow = bar.endsAfterWindow,
                        isSelected = bar.item.isSameOccurrenceAs(dragState.selectedItem),
                        canBeChanged = !bar.item.isBirthday,
                        onLongPress = {
                            triggerHapticFeedback()
                            dragState.selectedItem = bar.item
                        },
                        onDrag = { kind, dragX, pointerInWindow, pointerId ->
                            showDragPreview(bar.item, kind, dragX, pointerInWindow, pointerId)
                        },
                        onDragEnd = ::finishDrag,
                        onClick = {
                            dragState.selectedItem = null
                            onItemClick(bar.item)
                        },
                        onDoneChange = { isDone -> onTaskDoneChange(bar.item, isDone) },
                        showsCheckbox = isWideEnoughForCheckbox(columnStep, columnsCovered),
                        modifier = Modifier
                            .offset(
                                x = columnStep * bar.firstColumn + AllDayBarInset,
                                y = AllDayStripVerticalPadding + (AllDayBarHeight + AllDayBarGap) * bar.row
                            )
                            .width(columnStep * columnsCovered - ColumnDividerThickness - AllDayBarInset * 2)
                            .height(AllDayBarHeight)
                            .alpha(if (isDraggedAway) MovedItemOriginalAlpha else 1f)
                    )
                }
            }

            val incomingTimedItem = moveTracker.preview?.takeIf { it.becomesAllDay }
            val stripPreview = dragState.preview?.takeIf { !it.dropsIntoTimeline }
                ?: incomingTimedItem?.let { AllDaySpanPreview(it.item, it.targetDate, lengthInDays = 1) }
            stripPreview?.let { preview ->
                val windowStart = windowDates.first()
                val windowEnd = windowDates.last()
                val previewLastDate = preview.startDate.plus(preview.lengthInDays - 1, DateTimeUnit.DAY)
                if (preview.startDate <= windowEnd && previewLastDate >= windowStart) {
                    val firstColumn = windowStart.daysUntil(maxOf(preview.startDate, windowStart))
                    val lastColumn = windowStart.daysUntil(minOf(previewLastDate, windowEnd))
                    val row = layout.shownBars.firstOrNull { it.item.isSameOccurrenceAs(preview.item) }?.row
                        ?: (0 until layout.shownRowCount).firstOrNull { candidateRow ->
                            layout.shownBars.none { it.row == candidateRow && firstColumn in it.firstColumn..it.lastColumn }
                        }
                        ?: 0
                    AllDayBarLook(
                        item = preview.item,
                        category = categories.firstOrNull { it.id == preview.item.categoryId },
                        startsBeforeWindow = preview.startDate < windowStart,
                        endsAfterWindow = previewLastDate > windowEnd,
                        isLifted = true,
                        showsCheckbox = isWideEnoughForCheckbox(columnStep, lastColumn - firstColumn + 1),
                        modifier = Modifier
                            .offset(
                                x = columnStep * firstColumn + AllDayBarInset,
                                y = AllDayStripVerticalPadding + (AllDayBarHeight + AllDayBarGap) * row
                            )
                            .width(columnStep * (lastColumn - firstColumn + 1) - ColumnDividerThickness - AllDayBarInset * 2)
                            .height(AllDayBarHeight)
                    )
                }
            }

            layout.hiddenCountByColumn.forEachIndexed { column, hiddenCount ->
                if (hiddenCount > 0) {
                    Text(
                        text = if (isNarrow) "+$hiddenCount" else pluralStringResource(Res.plurals.calendar_hidden_more, hiddenCount, hiddenCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier
                            .offset(
                                x = columnStep * column,
                                y = AllDayStripVerticalPadding + (AllDayBarHeight + AllDayBarGap) * MAX_ALL_DAY_ROWS_SHOWN
                            )
                            .width(columnWidth)
                            .height(AllDayMoreLineHeight)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onMoreClick(windowDates[column]) }
                            .wrapContentHeight(Alignment.CenterVertically)
                    )
                }
            }
        }
    }
}

/** One all-day event or task bar, with tap, long press, move and edge-drag gestures. */
@Composable
private fun AllDayBarChip(
    item: CalendarItem,
    category: CalendarCategory?,
    startsBeforeWindow: Boolean,
    endsAfterWindow: Boolean,
    isSelected: Boolean,
    canBeChanged: Boolean,
    onLongPress: () -> Unit,
    onDrag: (kind: AllDayDragKind, dragX: Float, pointerInWindow: Offset, pointerId: PointerId?) -> Unit,
    onDragEnd: (released: Boolean) -> Unit,
    onClick: () -> Unit,
    onDoneChange: (Boolean) -> Unit,
    showsCheckbox: Boolean,
    modifier: Modifier = Modifier
) {
    var barCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentIsSelected by rememberUpdatedState(isSelected)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val showsEdgeHandles = canBeChanged && (isDesktopPlatform || isSelected)

    AllDayBarLook(
        item = item,
        category = category,
        startsBeforeWindow = startsBeforeWindow,
        endsAfterWindow = endsAfterWindow,
        isSelected = isSelected,
        onDoneChange = onDoneChange,
        showsCheckbox = showsCheckbox,
        modifier = modifier,
        gestureModifier = Modifier
            .clickable(onClick = onClick)
            .onPlaced { barCoordinates = it }
            .pointerInput(canBeChanged) {
                if (!canBeChanged) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (isDesktopPlatform && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                    val coordinates = barCoordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    val moveStart = when {
                        isDesktopPlatform -> awaitItemMoveStart(down, viewConfiguration.touchSlop * MouseMoveStartSlopRatio)
                        currentIsSelected -> awaitItemMoveStart(down, viewConfiguration.touchSlop)
                        else -> awaitItemMoveStartAfterLongPress(down) { currentOnLongPress() }
                    } ?: return@awaitEachGesture
                    currentOnDrag(AllDayDragKind.MOVE, moveStart.position.x - down.position.x, coordinates.localToWindow(moveStart.position), moveStart.id)
                    val released = drag(moveStart.id) { change ->
                        change.consume()
                        currentOnDrag(AllDayDragKind.MOVE, change.position.x - down.position.x, coordinates.localToWindow(change.position), change.id)
                    }
                    currentOnDragEnd(released)
                }
            }
    ) {
        if (showsEdgeHandles && !startsBeforeWindow) {
            AllDayEdgeHandle(
                kind = AllDayDragKind.START_EDGE,
                showsDash = isSelected,
                onDrag = { dragX -> currentOnDrag(AllDayDragKind.START_EDGE, dragX, Offset.Zero, null) },
                onDragEnd = { released -> currentOnDragEnd(released) },
                modifier = Modifier.align(Alignment.CenterStart)
            )
        }
        if (showsEdgeHandles && !endsAfterWindow) {
            AllDayEdgeHandle(
                kind = AllDayDragKind.END_EDGE,
                showsDash = isSelected,
                onDrag = { dragX -> currentOnDrag(AllDayDragKind.END_EDGE, dragX, Offset.Zero, null) },
                onDragEnd = { released -> currentOnDragEnd(released) },
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

/** The handle at the start or end of an all-day bar that the user drags to change its first or last day. */
@Composable
private fun AllDayEdgeHandle(
    kind: AllDayDragKind,
    showsDash: Boolean,
    onDrag: (dragX: Float) -> Unit,
    onDragEnd: (released: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .width(if (isDesktopPlatform) DesktopEdgeHandleWidth else TouchEdgeHandleWidth)
            .fillMaxHeight()
            .desktopPointerCursor(DesktopCursor.RESIZE_HORIZONTAL)
            .pointerInput(kind) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val released = drag(down.id) { change ->
                        change.consume()
                        currentOnDrag(change.position.x - down.position.x)
                    }
                    currentOnDragEnd(released)
                }
            }
    ) {
        if (showsDash) {
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 12.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), RoundedCornerShape(percent = 50))
            )
        }
    }
}

/** Draws how an all-day bar looks: its category color, a checkbox for tasks when the bar is wide enough, the title, and square edges where it runs past the visible days. */
@Composable
private fun AllDayBarLook(
    item: CalendarItem,
    category: CalendarCategory?,
    startsBeforeWindow: Boolean,
    endsAfterWindow: Boolean,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isLifted: Boolean = false,
    onDoneChange: ((Boolean) -> Unit)? = null,
    showsCheckbox: Boolean = true,
    gestureModifier: Modifier = Modifier,
    handles: @Composable BoxScope.() -> Unit = {}
) {
    val startCorner = if (startsBeforeWindow) 0.dp else AllDayBarCorner
    val endCorner = if (endsAfterWindow) 0.dp else AllDayBarCorner
    val shape = RoundedCornerShape(topStart = startCorner, bottomStart = startCorner, topEnd = endCorner, bottomEnd = endCorner)
    val categoryColor = category?.colorHex?.toCategoryColor()
    val textColor = if (categoryColor != null) readableTextColorOn(categoryColor) else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .then(if (isLifted) Modifier.shadow(6.dp, shape) else Modifier)
            .clip(shape)
            .background(categoryColor ?: MaterialTheme.colorScheme.surface)
            .then(if (isSelected) Modifier.border(1.5.dp, textColor, shape) else Modifier)
            .then(gestureModifier),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(modifier = Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.isTask && showsCheckbox) {
                TaskStatusCheckbox(
                    isChecked = item.isDone,
                    isInProgress = showsInProgressMark(item.taskIsInProgress),
                    priority = item.taskPriority,
                    canChangeStatus = false,
                    onCheckedChange = onDoneChange,
                    onInProgressChange = null,
                    modifier = Modifier.padding(end = 4.dp),
                    checkboxSize = AllDayBarCheckboxSize
                )
            }
            Text(
                text = item.titleOrUntitled(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = if (item.isDone) textColor.copy(alpha = CheckedTaskTitleAlpha) else textColor,
                textDecoration = if (item.isDone) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        handles()
    }
}

/** The sheet that lists every all-day event and task on one day, opened from the "+N more" label. */
@Composable
fun AllDayItemsSheet(
    date: LocalDate?,
    items: List<CalendarItem>,
    categories: List<CalendarCategory>,
    onItemClick: (CalendarItem) -> Unit,
    onTaskDoneChange: (CalendarItem, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    EmberrBottomSheet(
        expanded = date != null,
        onDismiss = onDismiss,
        title = date?.let { stringResource(Res.string.calendar_all_day_on_date, formatFullDate(it)) }
    ) { closeAnd ->
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { item ->
                MonthItemRow(
                    item = item,
                    category = categories.firstOrNull { it.id == item.categoryId },
                    onClick = { closeAnd { onItemClick(item) } },
                    onDoneChange = { isDone -> onTaskDoneChange(item, isDone) }
                )
            }
        }
    }
}
