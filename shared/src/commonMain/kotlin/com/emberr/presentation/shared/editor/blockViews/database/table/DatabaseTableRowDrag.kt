// Moving database table rows: each row slides, reports where it sits and its hover, and the drop line and lifted copy show while a row is dragged.
package com.emberr.presentation.shared.editor.blockViews.database.table

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.rowWithId
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowDropLine
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemShadowElevation
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemZIndex
import com.emberr.presentation.shared.editor.blockViews.database.rows.RowGutterState
import com.emberr.presentation.shared.editor.blockViews.database.RowReorderDragState
import com.emberr.presentation.shared.editor.blockViews.database.draggedSourceAlpha
import com.emberr.presentation.shared.editor.blockViews.database.rows.reportsRowHover
import com.emberr.presentation.shared.editor.blockViews.database.rows.slidesToNewPlace
import kotlin.math.roundToInt

/** Lets a table row slide to its new place, report where it sits and when the mouse is over it, and hide while its dropped copy glides onto it. */
@Composable
internal fun Modifier.movableTableRow(rowNoteId: String, dragState: RowReorderDragState, gutterState: RowGutterState): Modifier {
    val isBeingDragged = dragState.draggedRowNoteId == rowNoteId
    val isSettling = dragState.isSettling(rowNoteId)

    // Forgets this row's place when it leaves the table, so a drop never lands next to a row that is gone.
    DisposableEffect(rowNoteId) {
        onDispose { dragState.rowBoundsInRoot.remove(rowNoteId) }
    }

    return this
        .slidesToNewPlace()
        .onGloballyPositioned { coordinates ->
            val bounds = Rect(coordinates.positionInRoot(), coordinates.size.toSize())
            dragState.rowBoundsInRoot[rowNoteId] = bounds
            gutterState.onRowMoved(rowNoteId, bounds.top)
            if (isSettling) dragState.glide.landingBoundsInRoot = bounds
        }
        .alpha(draggedSourceAlpha(isBeingDragged, isSettling))
        .reportsRowHover(rowNoteId, gutterState)
}

/** Shows, over the table's rows, the line where the dragged row would land and the lifted copy of a dragged or gliding row, drawn by [rowCopy]. */
@Composable
internal fun DatabaseTableRowDragOverlay(
    rows: List<DatabaseRow>,
    dragState: RowReorderDragState,
    rowsOriginInRoot: Offset,
    rowCopy: @Composable (row: DatabaseRow, modifier: Modifier) -> Unit
) {
    DatabaseRowDropLine(rows = rows, dragState = dragState, originInRoot = rowsOriginInRoot)

    val liftedRow = rows.rowWithId(dragState.liftedRowNoteId) ?: return
    val liftedTop = dragState.shownLiftedBoundsInRoot().top - rowsOriginInRoot.y
    rowCopy(
        liftedRow,
        Modifier
            .zIndex(DraggedItemZIndex)
            .offset { IntOffset(0, liftedTop.roundToInt()) }
            .alpha(dragState.liftedAlpha)
            .shadow(elevation = DraggedItemShadowElevation)
            .background(MaterialTheme.colorScheme.background)
    )
}
