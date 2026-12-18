// What a Calendar view remembers while a row is dragged to another day and glides into place after the drop.
package com.emberr.presentation.shared.editor.blockViews.database.calendar

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.emberr.domain.database.DatabaseRow
import com.emberr.presentation.shared.editor.blockViews.database.DropGlide
import kotlinx.datetime.LocalDate

/** Follows a row being dragged onto another day of the calendar, and its lifted copy gliding into place after the drop. */
@Stable
internal class CalendarDragState {
    var draggedRowNoteId by mutableStateOf<String?>(null)
    var grabbedDay by mutableStateOf<LocalDate?>(null)
    var pointerInRoot by mutableStateOf(Offset.Zero)
    var grabOffset by mutableStateOf(Offset.Zero)
    var draggedItemSize by mutableStateOf(IntSize.Zero)
    val dayBoundsInRoot = HashMap<LocalDate, Rect>()
    var landingDay by mutableStateOf<LocalDate?>(null)
        private set
    val glide = DropGlide()

    val isDragging: Boolean get() = draggedRowNoteId != null

    /** The row whose lifted copy is gliding into place after a drop. */
    val settlingRowNoteId: String? get() = glide.rowNoteId

    /** Starts dragging a row that was picked up on [dayItWasOn]. */
    fun startDrag(rowNoteId: String, dayItWasOn: LocalDate?, pointer: Offset, grabOffsetInItem: Offset, itemSize: IntSize) {
        draggedRowNoteId = rowNoteId
        grabbedDay = dayItWasOn
        pointerInRoot = pointer
        grabOffset = grabOffsetInItem
        draggedItemSize = itemSize
    }

    /** Returns the day whose cell is under [point], or null when the point is outside the month grid. */
    fun dayAt(point: Offset): LocalDate? =
        dayBoundsInRoot.entries.firstOrNull { (_, bounds) -> bounds.contains(point) }?.key

    /** Returns where the lifted copy is drawn while it follows the pointer. */
    fun liftedBoundsInRoot(): Rect = Rect(pointerInRoot - grabOffset, draggedItemSize.toSize())

    /** Glides the dropped [rowNoteId] from [startBounds] onto [droppedDay], or fades it into that day's cell when [fadesIntoDay]. */
    suspend fun settle(rowNoteId: String, droppedDay: LocalDate, startBounds: Rect, fadesIntoDay: Boolean) {
        landingDay = droppedDay
        val dayBounds = if (fadesIntoDay) dayBoundsInRoot[droppedDay] else null
        glide.glide(rowNoteId, startBounds, knownLandingBounds = dayBounds, fadesOut = fadesIntoDay)
        landingDay = null
    }

    /** Ends the drag without moving anything. */
    fun reset() {
        draggedRowNoteId = null
        grabbedDay = null
    }
}

/** A row that was dropped on another day and folds out of the phone's day list, kept at [listIndex] while it does. */
internal data class LeavingRow(val row: DatabaseRow, val listIndex: Int)
