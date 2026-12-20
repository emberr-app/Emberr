// Which database rows are selected, shared by the Table, Gallery, Board and List views and their selection bar, and the tint that highlights a selected row or card.
package com.emberr.presentation.shared.editor.blockViews.database.rows

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import com.emberr.ui.theme.SELECTED_ROW_TINT_ALPHA

/** Holds which rows are selected and whether the Table, Gallery, Board or List view is in selection mode. */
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

/** Tints a selected row or card in [shape] over its content, with the same tint as a selected row in the desktop sidebar. */
@Composable
internal fun Modifier.selectedRowHighlight(isSelected: Boolean, shape: Shape = RectangleShape): Modifier {
    if (!isSelected) return this
    val highlightColor = MaterialTheme.colorScheme.onSurface.copy(alpha = SELECTED_ROW_TINT_ALPHA)
    return drawWithContent {
        drawContent()
        drawOutline(shape.createOutline(size, layoutDirection, this), highlightColor)
    }
}
