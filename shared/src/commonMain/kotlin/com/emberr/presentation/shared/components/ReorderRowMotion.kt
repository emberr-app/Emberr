package com.emberr.presentation.shared.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex

const val ReorderRowMoveMillis = 150

@Composable
fun Modifier.reorderRowMotion(
    index: Int,
    rowHeightPx: Float,
    isDragged: Boolean,
    draggedOffsetPx: () -> Float
): Modifier {
    val shownIndex = remember { intArrayOf(index) }
    val slideOffsetPx = remember { mutableFloatStateOf(0f) }
    if (shownIndex[0] != index) {
        slideOffsetPx.floatValue += (shownIndex[0] - index) * rowHeightPx
        shownIndex[0] = index
    }
    LaunchedEffect(index) {
        animate(slideOffsetPx.floatValue, 0f, animationSpec = tween(ReorderRowMoveMillis)) { value, _ ->
            slideOffsetPx.floatValue = value
        }
    }
    return zIndex(if (isDragged) 1f else 0f).graphicsLayer {
        translationY = if (isDragged) draggedOffsetPx() else slideOffsetPx.floatValue
    }
}
