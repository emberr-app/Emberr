// Watches the mouse over a row of columns: which divider it hovers and how far it drags one.
package com.emberr.presentation.shared.editor.columns

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates

/** What the mouse is doing over a row's dividers, and where the row sits on screen for button checks. */
internal class ColumnDividerPointer {
    var hoveredDividerIndex by mutableStateOf<Int?>(null)
    var isOnAddOrMoveButton by mutableStateOf(false)
    var draggedDividerIndex by mutableStateOf<Int?>(null)
    var rowCoordinates: LayoutCoordinates? = null
}

/** Sees the pointer before the blocks do: hovering a divider shows its line, and pressing one drags it. */
@Composable
internal fun Modifier.watchesColumnDividers(
    pointer: ColumnDividerPointer,
    onPointerMoved: (pointInRow: Offset?) -> Unit,
    dividerToDrag: () -> Int?,
    onDividerDragged: (dividerIndex: Int, dragDistancePx: Float) -> Unit,
    onDividerReleased: () -> Unit
): Modifier {
    val latestOnPointerMoved by rememberUpdatedState(onPointerMoved)
    val latestDividerToDrag by rememberUpdatedState(dividerToDrag)
    val latestOnDividerDragged by rememberUpdatedState(onDividerDragged)
    val latestOnDividerReleased by rememberUpdatedState(onDividerReleased)
    return pointerInput(pointer) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull() ?: continue
                val isHeldFromElsewhere = change.pressed && event.type != PointerEventType.Press
                val isPointerAway = event.type == PointerEventType.Exit || isHeldFromElsewhere
                latestOnPointerMoved(if (isPointerAway) null else change.position)
                val dividerIndex = latestDividerToDrag()
                val isPrimaryPress = event.type == PointerEventType.Press && event.buttons.isPrimaryPressed
                if (dividerIndex == null || !isPrimaryPress) continue
                change.consume()
                pointer.draggedDividerIndex = dividerIndex
                followDrag(press = change) { dragDistancePx -> latestOnDividerDragged(dividerIndex, dragDistancePx) }
                pointer.draggedDividerIndex = null
                latestOnDividerReleased()
            }
        }
    }
}

/** Reports how far the pointer moved sideways from the press, taking every move from the blocks, until it is released. */
private suspend fun AwaitPointerEventScope.followDrag(press: PointerInputChange, onDragged: (dragDistancePx: Float) -> Unit) {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == press.id } ?: return
        change.consume()
        if (!change.pressed) return
        onDragged(change.position.x - press.position.x)
    }
}
