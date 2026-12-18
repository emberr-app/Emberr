// Sizes and helpers shared by the database Table view: the selection column, frozen cells and row selection.
package com.emberr.presentation.shared.editor.blockViews.database.table

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseSidePadding

internal val DatabaseSelectionColumnWidth = 40.dp
private const val FrozenCellZIndex = 2f

/** Keeps a frozen cell at the left edge while the table scrolls sideways, painted over the cells passing under it. */
internal fun Modifier.staysInPlaceWhileScrolling(
    isFrozen: Boolean,
    scrollState: ScrollState,
    background: Color
): Modifier =
    if (!isFrozen) {
        this
    } else {
        this
            .zIndex(FrozenCellZIndex)
            .graphicsLayer { translationX = (scrollState.value - DatabaseSidePadding.toPx()).coerceAtLeast(0f) }
            .background(background)
    }

/** Holds which table rows are selected and whether the table is in selection mode. */
@Stable
internal class DatabaseRowSelection {
    var selectedRowIds by mutableStateOf(emptySet<String>())
        private set

    var isSelecting by mutableStateOf(false)
        private set

    /** Returns true when the row is selected. */
    fun isSelected(rowNoteId: String): Boolean = rowNoteId in selectedRowIds

    /** Selects one row and turns selection mode on. */
    fun select(rowNoteId: String) {
        selectedRowIds = selectedRowIds + rowNoteId
        isSelecting = true
    }

    /** Selects the row if it isn't selected, and unselects it if it is. */
    fun toggle(rowNoteId: String) {
        selectedRowIds = if (rowNoteId in selectedRowIds) selectedRowIds - rowNoteId else selectedRowIds + rowNoteId
    }

    /** Unselects rows that are no longer shown, such as after a filter or search. */
    fun keepOnly(rowNoteIds: List<String>) {
        val stillShown = selectedRowIds.intersect(rowNoteIds.toSet())
        if (stillShown.size != selectedRowIds.size) selectedRowIds = stillShown
    }

    /** Selects every shown row and turns selection mode on. */
    fun selectAll(rowNoteIds: List<String>) {
        selectedRowIds = rowNoteIds.toSet()
        isSelecting = true
    }

    /** Clears the selection but stays in selection mode. */
    fun unselectAll() {
        selectedRowIds = emptySet()
    }

    /** Clears the selection and leaves selection mode. */
    fun stopSelecting() {
        selectedRowIds = emptySet()
        isSelecting = false
    }
}
