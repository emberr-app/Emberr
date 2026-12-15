package com.emberr.presentation.shared.components.drag

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

const val ReorderRowMoveMillis = 150

@Stable
class RowReorderState(
    private val settleScope: CoroutineScope,
    estimatedRowHeightPx: Float
) {
    var rowHeightPx by mutableFloatStateOf(estimatedRowHeightPx)
    var draggedFromIndex by mutableIntStateOf(-1)
        private set
    var draggedToIndex by mutableIntStateOf(-1)
        private set
    var draggedKey by mutableStateOf<String?>(null)
        private set
    var dragRemainderPx by mutableFloatStateOf(0f)
        private set

    private var settleJob: Job? = null

    val isDragInProgress: Boolean get() = draggedFromIndex >= 0 && draggedToIndex >= 0

    fun <Item> displayedOrder(items: List<Item>): List<Item> {
        val dragIsInsideList = draggedFromIndex in items.indices && draggedToIndex in items.indices
        if (!isDragInProgress || !dragIsInsideList) return items
        return items.toMutableList().apply { add(draggedToIndex, removeAt(draggedFromIndex)) }
    }

    fun startDragging(startIndex: Int, key: String) {
        settleJob?.cancel()
        draggedFromIndex = startIndex
        draggedToIndex = startIndex
        draggedKey = key
        dragRemainderPx = 0f
    }

    fun moveDragging(startIndex: Int, travelledY: Float, lastIndex: Int) {
        val keptInsideList = travelledY.coerceIn(
            -startIndex * rowHeightPx,
            (lastIndex - startIndex) * rowHeightPx
        )
        val slotsMoved = (keptInsideList / rowHeightPx).roundToInt()
        draggedToIndex = startIndex + slotsMoved
        dragRemainderPx = keptInsideList - slotsMoved * rowHeightPx
    }

    fun stopDragging() {
        draggedFromIndex = -1
        draggedToIndex = -1
        settleJob = settleScope.launch {
            animate(dragRemainderPx, 0f, animationSpec = tween(ReorderRowMoveMillis)) { value, _ ->
                dragRemainderPx = value
            }
            draggedKey = null
        }
    }
}

@Composable
fun rememberRowReorderState(estimatedRowHeight: Dp): RowReorderState {
    val settleScope = rememberCoroutineScope()
    val estimatedRowHeightPx = with(LocalDensity.current) { estimatedRowHeight.toPx() }
    return remember { RowReorderState(settleScope, estimatedRowHeightPx) }
}

@Composable
fun Modifier.reorderGestures(
    state: RowReorderState,
    keys: List<String>,
    handleZoneWidth: Dp,
    isEnabled: Boolean = true,
    onTap: ((index: Int) -> Unit)? = null,
    onDropped: (reorderedKeys: List<String>) -> Unit
): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnDropped by rememberUpdatedState(onDropped)
    val handlesTaps = onTap != null
    val handleZoneWidthPx = with(LocalDensity.current) { handleZoneWidth.toPx() }

    return pointerInput(keys, isEnabled, handlesTaps, handleZoneWidthPx) {
        if (!isEnabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown()
            val startIndex = (down.position.y / state.rowHeightPx).toInt()
            if (startIndex !in keys.indices) return@awaitEachGesture

            val startedOnHandle = down.position.x <= handleZoneWidthPx
            if (!startedOnHandle && !handlesTaps) return@awaitEachGesture

            var travelledY = 0f
            var isReordering = false

            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull() ?: break

                    if (change.changedToUp()) {
                        if (!isReordering) {
                            currentOnTap?.invoke(startIndex)
                        } else if (state.draggedToIndex != startIndex) {
                            val reorderedKeys = keys.toMutableList()
                                .apply { add(state.draggedToIndex, removeAt(startIndex)) }
                            currentOnDropped(reorderedKeys)
                        }
                        break
                    }

                    travelledY += change.positionChange().y

                    if (!isReordering && abs(travelledY) > viewConfiguration.touchSlop) {
                        if (!startedOnHandle) break
                        isReordering = true
                        state.startDragging(startIndex, keys[startIndex])
                    }

                    if (isReordering) {
                        change.consume()
                        state.moveDragging(startIndex, travelledY, keys.lastIndex)
                    }
                }
            } finally {
                if (isReordering) state.stopDragging()
            }
        }
    }
}

@Composable
fun Modifier.reorderRowMotion(index: Int, key: String, state: RowReorderState): Modifier {
    val lastShownIndexHolder = remember { intArrayOf(index) }
    val slideOffsetPx = remember { mutableFloatStateOf(0f) }
    if (lastShownIndexHolder[0] != index) {
        slideOffsetPx.floatValue += (lastShownIndexHolder[0] - index) * state.rowHeightPx
        lastShownIndexHolder[0] = index
    }
    LaunchedEffect(index) {
        if (slideOffsetPx.floatValue != 0f) {
            animate(slideOffsetPx.floatValue, 0f, animationSpec = tween(ReorderRowMoveMillis)) { value, _ ->
                slideOffsetPx.floatValue = value
            }
        }
    }

    val isDragged = key == state.draggedKey
    return onSizeChanged { size -> if (size.height > 0) state.rowHeightPx = size.height.toFloat() }
        .zIndex(if (isDragged) 1f else 0f)
        .graphicsLayer {
            translationY = if (isDragged) state.dragRemainderPx else slideOffsetPx.floatValue
        }
}
