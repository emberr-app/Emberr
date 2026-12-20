// Follows a gallery card or list row while it is dragged to a new place among the other rows, then glides it into that place.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.dropMovesRow
import com.emberr.domain.database.manualRowOrderWithRowPlaced

/** Follows a row being dragged and the glide of its dropped copy; [placesByHeight] picks before or after by height, as in a list, instead of by width, as in a gallery. */
@Stable
internal class RowReorderDragState(private val placesByHeight: Boolean = false) {
    var draggedRowNoteId by mutableStateOf<String?>(null)
    var pointerInRoot by mutableStateOf(Offset.Zero)
    var grabOffset by mutableStateOf(Offset.Zero)
    var draggedRowSize by mutableStateOf(IntSize.Zero)
    val rowBoundsInRoot = HashMap<String, Rect>()
    val glide = DropGlide()

    /** The order of the rows after a drop, shown until the saved rows come back in it. */
    var pendingRowOrder by mutableStateOf<List<String>?>(null)

    val isDragging: Boolean get() = draggedRowNoteId != null

    /** The row whose lifted copy is shown: the one being dragged, or the one gliding into place after a drop. */
    val liftedRowNoteId: String? get() = draggedRowNoteId ?: glide.rowNoteId

    /** How visible the lifted copy is: fully while dragged, fading only if its glide fades it. */
    val liftedAlpha: Float get() = if (isDragging) 1f else glide.alpha

    /** Starts dragging a row from where the pointer pressed it. */
    fun startDrag(rowNoteId: String, pointer: Offset, grabOffsetInRow: Offset, rowSize: IntSize) {
        draggedRowNoteId = rowNoteId
        pointerInRoot = pointer
        grabOffset = grabOffsetInRow
        draggedRowSize = rowSize
    }

    /** Returns where the lifted copy of the dragged row is on screen. */
    fun liftedBoundsInRoot(): Rect = Rect(pointerInRoot - grabOffset, draggedRowSize.toSize())

    /** Returns where the lifted copy is shown: under the pointer while dragged, on its way to its new place while gliding. */
    fun shownLiftedBoundsInRoot(): Rect = if (isDragging) liftedBoundsInRoot() else glide.boundsInRoot

    /** Returns whether [rowNoteId]'s own place is hidden while its dropped copy glides onto it. */
    fun isSettling(rowNoteId: String): Boolean = glide.rowNoteId == rowNoteId

    /** Returns the row nearest the pointer and which side of it the dragged row would land on, or null when no rows are shown. */
    fun dropSpot(): RowDropSpot? {
        val nearestRow = rowBoundsInRoot.entries.minByOrNull { (_, bounds) -> (bounds.center - pointerInRoot).getDistanceSquared() }
        if (nearestRow == null) return null
        val nearestCenter = nearestRow.value.center
        val isAfter = if (placesByHeight) pointerInRoot.y > nearestCenter.y else pointerInRoot.x > nearestCenter.x
        return RowDropSpot(nextToRowId = nearestRow.key, isAfter = isAfter)
    }

    /** Drops the dragged row next to the row under the pointer, showing the new order of [shownRowIds] at once and saving it with [onMoveRow] when its place changes, then glides its lifted copy into place. */
    suspend fun drop(shownRowIds: List<String>, onMoveRow: (rowNoteId: String, nextToRowId: String, isAfter: Boolean) -> Unit) {
        val draggedRowId = draggedRowNoteId ?: return
        val spot = dropSpot()
        val startBounds = liftedBoundsInRoot()
        reset()
        val movesRow = spot != null && dropMovesRow(shownRowIds, draggedRowId, spot.nextToRowId, spot.isAfter)
        val landingBounds = if (movesRow) null else rowBoundsInRoot[draggedRowId]
        if (spot != null && movesRow) {
            pendingRowOrder = manualRowOrderWithRowPlaced(shownRowIds, shownRowIds, draggedRowId, spot.nextToRowId, spot.isAfter)
            onMoveRow(draggedRowId, spot.nextToRowId, spot.isAfter)
        }
        glide.glide(rowNoteId = draggedRowId, fromBounds = startBounds, knownLandingBounds = landingBounds, fadesOut = false)
    }

    /** Ends the drag without moving anything. */
    fun reset() {
        draggedRowNoteId = null
    }
}

/** Where a dragged row lands: before or after the row it is dropped next to. */
internal data class RowDropSpot(val nextToRowId: String, val isAfter: Boolean)

/** Returns these rows in [rowOrder] when one is given, with any row it doesn't name kept at the end. */
internal fun List<DatabaseRow>.inOrderOf(rowOrder: List<String>?): List<DatabaseRow> {
    if (rowOrder == null) return this
    val positionById = rowOrder.withIndex().associate { (position, rowId) -> rowId to position }
    return sortedBy { row -> positionById[row.noteId] ?: Int.MAX_VALUE }
}
