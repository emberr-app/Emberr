// Follows a Timeline bar, or one of its ends, while it is dragged across days and lines, and glides it into place after the drop.
package com.emberr.presentation.shared.editor.blockViews.database.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.TimelineBarPart
import com.emberr.presentation.shared.editor.blockViews.database.DropSettleMillis
import kotlin.math.roundToInt

/** Follows a timeline bar, or one of its ends, being dragged sideways to other days or up and down to another line, counting how far [scroll] moved the days meanwhile. */
@Stable
internal class TimelineDragState(private val scroll: TimelineScroll) {
    var draggedRowNoteId by mutableStateOf<String?>(null)
    var draggedPart by mutableStateOf(TimelineBarPart.WHOLE)
    var pointerInRoot by mutableStateOf(Offset.Zero)
    private var startPointer = Offset.Zero
    private var startMiddleDayPosition = 0f
    private var dayWidthPixels = 1f
    private var lineHeightPixels = 1f

    var settlingRowNoteId by mutableStateOf<String?>(null)
        private set
    private val settleAnimation = Animatable(Offset.Zero, Offset.VectorConverter)

    val isDragging: Boolean get() = draggedRowNoteId != null

    /** How far the bar that was just dropped still is from its spot, shrinking to zero as it glides in. */
    val settleOffset: Offset get() = settleAnimation.value

    /** Starts dragging [part] of a row's bar, with the pointer at [pointer], each day [dayWidth] pixels wide and each line [lineHeight] pixels tall. */
    fun startDrag(rowNoteId: String, part: TimelineBarPart, pointer: Offset, dayWidth: Float, lineHeight: Float) {
        draggedRowNoteId = rowNoteId
        draggedPart = part
        startPointer = pointer
        startMiddleDayPosition = scroll.middleDayPosition
        pointerInRoot = pointer
        dayWidthPixels = dayWidth
        lineHeightPixels = lineHeight
    }

    /** Returns how far the pointer has moved over the days since the drag started, in pixels, counting sideways scrolling. */
    fun pointerMovement(): Offset {
        val scrolledPixels = (scroll.middleDayPosition - startMiddleDayPosition) * dayWidthPixels
        return pointerInRoot - startPointer + Offset(scrolledPixels, 0f)
    }

    /** Returns how many whole days the pointer has moved sideways over the days since the drag started. */
    fun dayShift(): Int = (pointerMovement().x / dayWidthPixels).roundToInt()

    /** Returns how many whole lines the pointer has moved down since the drag started, negative when it moved up. */
    fun lineShift(): Int = ((pointerInRoot.y - startPointer.y) / lineHeightPixels).roundToInt()

    /** Returns how far the dragged bar is from the spot [dayShift] days from where it started, on its own line; up and down only when [followsUpAndDown]. */
    fun offsetFromLandingDay(dayShift: Int, followsUpAndDown: Boolean): Offset {
        val movement = pointerMovement()
        val upAndDown = if (followsUpAndDown) movement.y else 0f
        return Offset(movement.x - dayShift * dayWidthPixels, upAndDown)
    }

    /** Glides the dropped bar of [rowNoteId] from [startOffset] away into its spot. */
    suspend fun settle(rowNoteId: String, startOffset: Offset) {
        settlingRowNoteId = rowNoteId
        settleAnimation.snapTo(startOffset)
        settleAnimation.animateTo(Offset.Zero, tween(DropSettleMillis))
        settlingRowNoteId = null
    }

    /** Ends the drag without changing anything. */
    fun reset() {
        draggedRowNoteId = null
    }
}

/** Returns the line a whole bar is dragged to among [rows] when rows can be reordered, else null. */
internal fun targetLineIndexOf(dragState: TimelineDragState, rows: List<DatabaseRow>, canReorder: Boolean): Int? {
    if (!canReorder || dragState.draggedPart != TimelineBarPart.WHOLE) return null
    val fromLineIndex = rows.indexOfFirst { row -> row.noteId == dragState.draggedRowNoteId }
    if (fromLineIndex < 0) return null
    return (fromLineIndex + dragState.lineShift()).coerceIn(0, rows.lastIndex)
}
