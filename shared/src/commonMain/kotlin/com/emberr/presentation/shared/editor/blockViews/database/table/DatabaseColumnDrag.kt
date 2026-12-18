// Dragging a database table column to a new place: the drag state, the drop line, and the gesture that starts it.
package com.emberr.presentation.shared.editor.blockViews.database.table

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemZIndex
import kotlinx.coroutines.CancellationException

private val ColumnDropLineWidth = 2.dp

/** A column header's left and right edges in the header row, in pixels. */
internal data class HeaderSpan(val left: Float, val right: Float) {
    val center: Float get() = (left + right) / 2
}

/** Returns the first column whose header middle is right of [pointerX], or null to drop at the end. */
internal fun columnToDropBefore(
    columns: List<DatabaseColumnTarget>,
    headerSpans: Map<DatabaseColumnTarget, HeaderSpan>,
    pointerX: Float
): DatabaseColumnTarget? =
    columns.firstOrNull { column ->
        val headerSpan = headerSpans[column]
        headerSpan != null && pointerX < headerSpan.center
    }

/** Returns true when dropping before [beforeColumn] would leave the dragged column where it already is. */
internal fun dropKeepsColumnInPlace(
    columns: List<DatabaseColumnTarget>,
    draggedColumn: DatabaseColumnTarget,
    beforeColumn: DatabaseColumnTarget?
): Boolean = beforeColumn == draggedColumn || beforeColumn == columns.getOrNull(columns.indexOf(draggedColumn) + 1)

/** Holds the column being dragged, where the pointer is, and where each column header sits. */
@Stable
internal class DatabaseColumnDragState {
    var draggedColumn by mutableStateOf<DatabaseColumnTarget?>(null)
        private set
    var pointerX by mutableStateOf(0f)
    private var grabX by mutableStateOf(0f)
    val headerSpans = mutableStateMapOf<DatabaseColumnTarget, HeaderSpan>()

    val isDragging: Boolean get() = draggedColumn != null

    /** Starts dragging [column], remembering where in its header it was grabbed. */
    fun start(column: DatabaseColumnTarget, grabXInHeader: Float) {
        val headerLeft = headerSpans[column]?.left ?: return
        draggedColumn = column
        grabX = grabXInHeader
        pointerX = headerLeft + grabXInHeader
    }

    /** Moves the pointer for [column] to [pointerXInHeader], measured from that column's header. */
    fun moveTo(column: DatabaseColumnTarget, pointerXInHeader: Float) {
        if (draggedColumn != column) return
        val headerLeft = headerSpans[column]?.left ?: return
        pointerX = headerLeft + pointerXInHeader
    }

    /** Returns how far [column] is shifted sideways to follow the pointer, or 0 when it isn't dragged. */
    fun offsetOf(column: DatabaseColumnTarget): Float {
        if (draggedColumn != column) return 0f
        val headerLeft = headerSpans[column]?.left ?: return 0f
        return pointerX - headerLeft - grabX
    }

    /** Ends the drag without moving any column. */
    fun reset() {
        draggedColumn = null
    }
}

/** Draws the vertical line where the dragged column will land, when the drop would move it. */
internal fun Modifier.columnDropLine(
    dragState: DatabaseColumnDragState,
    columns: List<DatabaseColumnTarget>,
    lineColor: Color
): Modifier = drawWithContent {
    drawContent()
    val draggedColumn = dragState.draggedColumn ?: return@drawWithContent
    val beforeColumn = columnToDropBefore(columns, dragState.headerSpans, dragState.pointerX)
    if (dropKeepsColumnInPlace(columns, draggedColumn, beforeColumn)) return@drawWithContent
    val lineX = if (beforeColumn == null) {
        val lastColumn = columns.lastOrNull() ?: return@drawWithContent
        dragState.headerSpans[lastColumn]?.right
    } else {
        dragState.headerSpans[beforeColumn]?.left
    }
    if (lineX == null) return@drawWithContent
    drawLine(lineColor, Offset(lineX, 0f), Offset(lineX, size.height), ColumnDropLineWidth.toPx())
}

/** Draws [column] above the others while it is dragged. */
internal fun Modifier.raisedWhileColumnDragged(dragState: DatabaseColumnDragState, column: DatabaseColumnTarget): Modifier =
    zIndex(if (dragState.draggedColumn == column) DraggedItemZIndex else 0f)

/** Shifts [column] with the pointer and tints it while it is dragged. */
internal fun Modifier.followsColumnDrag(
    dragState: DatabaseColumnDragState,
    column: DatabaseColumnTarget,
    draggedBackground: Color
): Modifier = this
    .graphicsLayer { translationX = dragState.offsetOf(column) }
    .then(if (dragState.draggedColumn == column) Modifier.background(draggedBackground) else Modifier)

/** Lets a column header be dragged: after a small move on desktop or a long press on phones, ending in [onDrop]. */
internal fun Modifier.columnDragGesture(
    dragState: DatabaseColumnDragState,
    column: DatabaseColumnTarget,
    isEnabled: Boolean,
    onDrop: () -> Unit
): Modifier = pointerInput(column, isEnabled) {
    if (!isEnabled) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val dragStart = if (isDesktopPlatform) {
            awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
        } else {
            awaitLongPressOrCancellation(down.id)
        } ?: return@awaitEachGesture

        dragState.start(column, grabXInHeader = down.position.x)
        dragState.moveTo(column, dragStart.position.x)
        try {
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == dragStart.id }
                if (change == null || change.changedToUpIgnoreConsumed()) {
                    change?.consume()
                    onDrop()
                    return@awaitEachGesture
                }
                dragState.moveTo(column, change.position.x)
                change.consume()
            }
        } catch (cancellation: CancellationException) {
            dragState.reset()
            throw cancellation
        }
    }
}
