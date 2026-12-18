// Follows a gallery card or list row while it is dragged to a new place among the other rows.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize

/** Follows a row being dragged; [placesByHeight] picks before or after by height, as in a list, instead of by width, as in a gallery. */
@Stable
internal class RowReorderDragState(private val placesByHeight: Boolean = false) {
    var draggedRowNoteId by mutableStateOf<String?>(null)
    var pointerInRoot by mutableStateOf(Offset.Zero)
    var grabOffset by mutableStateOf(Offset.Zero)
    var draggedRowSize by mutableStateOf(IntSize.Zero)
    val rowBoundsInRoot = HashMap<String, Rect>()

    val isDragging: Boolean get() = draggedRowNoteId != null

    /** Starts dragging a row from where the pointer pressed it. */
    fun startDrag(rowNoteId: String, pointer: Offset, grabOffsetInRow: Offset, rowSize: IntSize) {
        draggedRowNoteId = rowNoteId
        pointerInRoot = pointer
        grabOffset = grabOffsetInRow
        draggedRowSize = rowSize
    }

    /** Returns the row nearest the pointer and which side of it the dragged row would land on, or null when no rows are shown. */
    fun dropSpot(): RowDropSpot? {
        val nearestRow = rowBoundsInRoot.entries.minByOrNull { (_, bounds) -> (bounds.center - pointerInRoot).getDistanceSquared() }
        if (nearestRow == null) return null
        val nearestCenter = nearestRow.value.center
        val isAfter = if (placesByHeight) pointerInRoot.y > nearestCenter.y else pointerInRoot.x > nearestCenter.x
        return RowDropSpot(nextToRowId = nearestRow.key, isAfter = isAfter)
    }

    /** Ends the drag without moving anything. */
    fun reset() {
        draggedRowNoteId = null
    }
}

/** Where a dragged row lands: before or after the row it is dropped next to. */
internal data class RowDropSpot(val nextToRowId: String, val isAfter: Boolean)
