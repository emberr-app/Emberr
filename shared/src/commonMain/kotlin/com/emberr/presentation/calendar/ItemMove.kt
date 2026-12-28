// Moving events and to-dos by drag: tracking the pointer, finding the day and time it lands on, and the floating box.
package com.emberr.presentation.calendar

import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.isTask
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.DEFAULT_ALL_DAY_REMINDER_HOUR
import com.emberr.presentation.calendar.itemeditor.peopleShownOnItem
import com.emberr.presentation.shared.components.people.PersonOption
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import kotlin.math.roundToInt
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

const val MovedItemOriginalAlpha = 0.4f
private val EdgeHoldPointerZone = 24.dp
private const val EdgeHoldNanosBeforeSwitch = 600_000_000L

enum class EdgeHoldDirection { PREVIOUS, NEXT }

data class ItemMovePreview(
    val item: CalendarItem,
    val targetDate: LocalDate,
    val timeRange: ItemTimeRange,
    val becomesAllDay: Boolean = false
)

class ActiveItemMove(
    val item: CalendarItem,
    val pointerId: PointerId,
    val startPointerMinuteOfDay: Float,
    val hourHeightPx: Float,
    val grabOffsetInCard: Offset,
    val cardSize: IntSize,
    val startedInAllDayStrip: Boolean = false,
    val daysAfterStart: Int = 0
)

class ItemMoveTracker {
    var preview by mutableStateOf<ItemMovePreview?>(null)
    var activeMove by mutableStateOf<ActiveItemMove?>(null)
        private set
    var pointerInWindow by mutableStateOf(Offset.Zero)
        private set
    var gridCoordinates: LayoutCoordinates? = null
    var autoScroll: ItemResizeAutoScroll? = null
    var visibleDates: List<LocalDate> = emptyList()
    var hourHeightPx = 0f
    var allDayDropZone: LayoutCoordinates? = null
    private val columnCoordinatesByDate = mutableMapOf<LocalDate, LayoutCoordinates>()

    fun registerColumn(date: LocalDate, coordinates: LayoutCoordinates) {
        columnCoordinatesByDate[date] = coordinates
    }

    fun unregisterColumn(date: LocalDate, coordinates: LayoutCoordinates?) {
        if (columnCoordinatesByDate[date] === coordinates) columnCoordinatesByDate.remove(date)
    }

    fun start(
        item: CalendarItem,
        pointerId: PointerId,
        pointerInWindow: Offset,
        cardTopLeftInWindow: Offset,
        cardSize: IntSize,
        sourceColumn: LayoutCoordinates,
        hourHeightPx: Float,
        daysAfterStart: Int = 0
    ) {
        val pointerYInColumn = sourceColumn.windowToLocal(pointerInWindow).y
        this.pointerInWindow = pointerInWindow
        activeMove = ActiveItemMove(
            item = item,
            pointerId = pointerId,
            startPointerMinuteOfDay = pointerYInColumn / hourHeightPx * 60f,
            hourHeightPx = hourHeightPx,
            grabOffsetInCard = pointerInWindow - cardTopLeftInWindow,
            cardSize = cardSize,
            daysAfterStart = daysAfterStart
        )
    }

    fun startFromAllDayStrip(item: CalendarItem, pointerId: PointerId, pointerInWindow: Offset) {
        if (hourHeightPx <= 0f) return
        val (_, column) = columnUnderPointer(pointerInWindow.x) ?: return
        val cardSize = IntSize(column.size.width, (hourHeightPx * item.durationMinutes / 60f).roundToInt())
        this.pointerInWindow = pointerInWindow
        activeMove = ActiveItemMove(
            item = item,
            pointerId = pointerId,
            startPointerMinuteOfDay = item.timeRange().startMinuteOfDay.toFloat(),
            hourHeightPx = hourHeightPx,
            grabOffsetInCard = Offset(cardSize.width / 2f, 0f),
            cardSize = cardSize,
            startedInAllDayStrip = true
        )
        refreshPreview()
    }

    fun cancelMove() {
        activeMove = null
        preview = null
    }

    fun moveTo(pointerInWindow: Offset) {
        this.pointerInWindow = pointerInWindow
        refreshPreview()
    }

    fun refreshPreview() {
        val move = activeMove ?: return
        val (targetDate, targetColumn) = columnUnderPointer(pointerInWindow.x) ?: return
        if (move.item.allDay == null && isOverAllDayDropZone(pointerInWindow)) {
            preview = ItemMovePreview(
                item = move.item,
                targetDate = targetDate,
                timeRange = ItemTimeRange(DEFAULT_ALL_DAY_REMINDER_HOUR * 60, move.item.durationMinutes),
                becomesAllDay = true
            )
            return
        }
        val pointerMinuteOfDay = targetColumn.windowToLocal(pointerInWindow).y / move.hourHeightPx * 60f
        val draggedMinutes = pointerMinuteOfDay - move.startPointerMinuteOfDay
        preview = if (move.item.crossesMidnight()) {
            val moved = moveOvernightItem(move.item.timeRange(), draggedMinutes)
            ItemMovePreview(
                item = move.item,
                targetDate = targetDate.plus(moved.daysLater - move.daysAfterStart, DateTimeUnit.DAY),
                timeRange = moved.timeRange
            )
        } else {
            ItemMovePreview(
                item = move.item,
                targetDate = targetDate,
                timeRange = moveItemTimeRange(move.item.timeRange(), draggedMinutes)
            )
        }
    }

    fun finish(): ItemMovePreview? {
        val finished = preview?.takeIf { activeMove != null }
        activeMove = null
        val isUnchanged = finished == null || (
            !finished.becomesAllDay &&
                finished.item.allDay == null &&
                finished.targetDate.toString() == finished.item.dateString &&
                finished.timeRange == finished.item.timeRange()
            )
        if (isUnchanged) {
            preview = null
            return null
        }
        return finished
    }

    fun edgeHoldDirection(pointerZonePx: Float): EdgeHoldDirection? {
        if (activeMove == null) return null
        val columns = visibleAttachedColumns().values
        if (columns.isEmpty()) return null
        val daysLeft = columns.minOf { it.positionInWindow().x }
        val daysRight = columns.maxOf { it.positionInWindow().x + it.size.width }
        return when {
            pointerInWindow.x <= daysLeft + pointerZonePx -> EdgeHoldDirection.PREVIOUS
            pointerInWindow.x >= daysRight - pointerZonePx -> EdgeHoldDirection.NEXT
            else -> null
        }
    }

    fun floatingCardOffsetInGrid(): IntOffset {
        val move = activeMove ?: return IntOffset.Zero
        val grid = gridCoordinates?.takeIf { it.isAttached } ?: return IntOffset.Zero
        val cardTopLeft = grid.windowToLocal(pointerInWindow - move.grabOffsetInCard)
        return IntOffset(cardTopLeft.x.roundToInt(), cardTopLeft.y.roundToInt())
    }

    fun isOverAllDayDropZone(pointerInWindow: Offset): Boolean {
        val zone = allDayDropZone?.takeIf { it.isAttached } ?: return false
        val top = zone.positionInWindow().y
        return pointerInWindow.y <= top + zone.size.height
    }

    private fun columnUnderPointer(pointerX: Float): Pair<LocalDate, LayoutCoordinates>? =
        visibleAttachedColumns().entries
            .minByOrNull { (_, column) -> horizontalDistance(column, pointerX) }
            ?.toPair()

    private fun visibleAttachedColumns(): Map<LocalDate, LayoutCoordinates> =
        columnCoordinatesByDate.filter { (date, column) -> date in visibleDates && column.isAttached }

    private fun horizontalDistance(column: LayoutCoordinates, pointerX: Float): Float {
        val left = column.positionInWindow().x
        val right = left + column.size.width
        return when {
            pointerX < left -> left - pointerX
            pointerX > right -> pointerX - right
            else -> 0f
        }
    }
}

suspend fun PointerInputScope.followItemMovePointer(
    tracker: ItemMoveTracker,
    onMoveFinished: (ItemMovePreview) -> Unit
) {
    awaitPointerEventScope {
        while (true) {
            val pointerEvent = awaitPointerEvent()
            val move = tracker.activeMove?.takeIf { !it.startedInAllDayStrip } ?: continue
            val change = pointerEvent.changes.firstOrNull { it.id == move.pointerId } ?: continue
            change.consume()
            if (!change.pressed) {
                tracker.finish()?.let(onMoveFinished)
                continue
            }
            val grid = tracker.gridCoordinates?.takeIf { it.isAttached } ?: continue
            tracker.moveTo(grid.localToWindow(change.position))
        }
    }
}

@Composable
fun ItemMoveFrameEffect(
    tracker: ItemMoveTracker,
    onHoldAtPreviousEdge: () -> Unit,
    onHoldAtNextEdge: () -> Unit
) {
    val density = LocalDensity.current
    val pointerZonePx = with(density) { EdgeHoldPointerZone.toPx() }
    val currentOnHoldAtPreviousEdge by rememberUpdatedState(onHoldAtPreviousEdge)
    val currentOnHoldAtNextEdge by rememberUpdatedState(onHoldAtNextEdge)

    LaunchedEffect(tracker.activeMove, pointerZonePx) {
        if (tracker.activeMove == null) return@LaunchedEffect
        var heldDirection: EdgeHoldDirection? = null
        var heldSinceNanos = 0L
        var hasLeftStartingEdge = tracker.edgeHoldDirection(pointerZonePx) == null
        while (true) {
            val frameNanos = withFrameNanos { it }
            if (tracker.preview?.becomesAllDay != true) tracker.autoScroll?.scrollTowards(tracker.pointerInWindow)

            val edgeUnderPointer = tracker.edgeHoldDirection(pointerZonePx)
                .takeIf { tracker.activeMove?.startedInAllDayStrip != true }
            if (edgeUnderPointer == null) hasLeftStartingEdge = true
            val direction = edgeUnderPointer.takeIf { hasLeftStartingEdge }
            if (direction != heldDirection) {
                heldDirection = direction
                heldSinceNanos = frameNanos
            } else if (direction != null && frameNanos - heldSinceNanos >= EdgeHoldNanosBeforeSwitch) {
                when (direction) {
                    EdgeHoldDirection.PREVIOUS -> currentOnHoldAtPreviousEdge()
                    EdgeHoldDirection.NEXT -> currentOnHoldAtNextEdge()
                }
                heldSinceNanos = frameNanos
            }

            tracker.refreshPreview()
        }
    }
}

/** Draws the box that follows the finger while an item is being moved in the day or week grid. */
@Composable
fun FloatingMovedItemCard(tracker: ItemMoveTracker, categories: List<CalendarCategory>, peopleById: Map<String, PersonOption>) {
    val move = tracker.activeMove ?: return
    if (tracker.preview?.becomesAllDay == true) return
    val density = LocalDensity.current
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val category = categories.firstOrNull { it.id == move.item.categoryId }
    val timeRange = tracker.preview?.timeRange ?: move.item.timeRange()

    CalendarItemMovePreviewChip(
        text = move.item.title,
        timeText = formatItemTimeRange(timeRange, usesTwentyFourHourClock),
        color = category?.colorHex?.toCategoryColor() ?: MaterialTheme.colorScheme.surface,
        hasCategory = category != null,
        isDone = move.item.isDone,
        isTask = move.item.isTask,
        taskPriority = move.item.taskPriority,
        taskIsInProgress = move.item.taskIsInProgress,
        height = with(density) { move.cardSize.height.toDp() },
        people = peopleShownOnItem(move.item.personNoteIds, peopleById),
        modifier = Modifier
            .offset { tracker.floatingCardOffsetInGrid() }
            .width(with(density) { move.cardSize.width.toDp() })
    )
}
