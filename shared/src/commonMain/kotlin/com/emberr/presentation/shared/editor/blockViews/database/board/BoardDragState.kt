// What a Board view remembers while a card or group column is dragged, and the card drop it shows before the save comes back.
package com.emberr.presentation.shared.editor.blockViews.database.board

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.rowWithId
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.presentation.shared.editor.blockViews.database.DropGlide

/** Holds the card or group column being dragged, where the pointer is, where each column and card sits, and the glide of a dropped card into place. */
@Stable
internal class BoardDragState {
    var draggedRowNoteId by mutableStateOf<String?>(null)
    var draggedFromGroupKey by mutableStateOf<String?>(null)
    var draggedColumnKey by mutableStateOf<String?>(null)
    var pointerInRoot by mutableStateOf(Offset.Zero)
    var grabOffset by mutableStateOf(Offset.Zero)
    var draggedItemSize by mutableStateOf(IntSize.Zero)
    val columnBoundsInRoot = mutableStateMapOf<String, Rect>()
    val cardBoundsInRoot = HashMap<String, Rect>()
    val glide = DropGlide()
    var landingCardKey by mutableStateOf<String?>(null)
        private set

    val isDraggingCard: Boolean get() = draggedRowNoteId != null
    val isDraggingColumn: Boolean get() = draggedColumnKey != null
    val isDragging: Boolean get() = isDraggingCard || isDraggingColumn

    /** Returns the key of the group column under the pointer, or null when it is between columns. */
    fun columnUnderPointer(): String? =
        columnBoundsInRoot.entries.firstOrNull { (_, bounds) -> pointerInRoot.x in bounds.left..bounds.right }?.key

    /** Starts dragging a card out of the group with [groupKey], remembering where it was grabbed. */
    fun startCardDrag(rowNoteId: String, groupKey: String, pointer: Offset, grabOffsetInCard: Offset, cardSize: IntSize) {
        draggedRowNoteId = rowNoteId
        draggedFromGroupKey = groupKey
        pointerInRoot = pointer
        grabOffset = grabOffsetInCard
        draggedItemSize = cardSize
    }

    /** Starts dragging the group column with [groupKey] by its header, remembering where it was grabbed. */
    fun startColumnDrag(groupKey: String, pointer: Offset, grabOffsetInHeader: Offset, headerSize: IntSize) {
        draggedColumnKey = groupKey
        pointerInRoot = pointer
        grabOffset = grabOffsetInHeader
        draggedItemSize = headerSize
    }

    /** Returns where the lifted card is drawn while it follows the pointer. */
    fun liftedBoundsInRoot(): Rect = Rect(pointerInRoot - grabOffset, draggedItemSize.toSize())

    /** Glides the dropped [rowNoteId] from [startBounds] onto its card in group [groupKey], or fades it into the column when the card isn't shown. */
    suspend fun settle(rowNoteId: String, groupKey: String, startBounds: Rect, collapsedColumnBounds: Rect?) {
        landingCardKey = cardBoundsKey(groupKey, rowNoteId)
        glide.glide(
            rowNoteId = rowNoteId,
            fromBounds = startBounds,
            knownLandingBounds = collapsedColumnBounds,
            fadesOut = collapsedColumnBounds != null,
            fallbackBounds = columnBoundsInRoot[groupKey]
        )
        landingCardKey = null
    }

    /** Ends any drag without moving anything. */
    fun reset() {
        draggedRowNoteId = null
        draggedFromGroupKey = null
        draggedColumnKey = null
    }

    /** Returns where the card of [rowNoteId] in the group with [groupKey] sits on screen, or null when there is none. */
    fun cardBoundsOf(groupKey: String, rowNoteId: String?): Rect? {
        if (rowNoteId == null) return null
        return cardBoundsInRoot[cardBoundsKey(groupKey, rowNoteId)]
    }
}

/** Returns the key a card's bounds are saved under, unique even when a row sits in two groups. */
internal fun cardBoundsKey(groupKey: String, rowNoteId: String): String = "$groupKey/$rowNoteId"

/** A card drop shown before its save comes back: the row with its new group, when it changed group, and the new manual order, when it changed. */
internal data class PendingBoardDrop(val movedRow: DatabaseRow?, val manualRowOrder: List<String>?)

/** Returns whether the saved rows and [savedManualRowOrder] already show [drop]. */
internal fun savedBoardShows(
    drop: PendingBoardDrop,
    savedRows: List<DatabaseRow>,
    savedManualRowOrder: List<String>,
    groupColumn: DatabaseColumnTarget
): Boolean {
    val movedRow = drop.movedRow
    val savedRow = if (movedRow == null) null else savedRows.rowWithId(movedRow.noteId)
    val showsMovedRow = movedRow == null || savedRow == null || savedRow.cellText(groupColumn) == movedRow.cellText(groupColumn)
    val showsOrder = drop.manualRowOrder == null || drop.manualRowOrder == savedManualRowOrder
    return showsMovedRow && showsOrder
}
