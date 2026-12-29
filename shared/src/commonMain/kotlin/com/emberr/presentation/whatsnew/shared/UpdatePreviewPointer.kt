// The pointer or finger that the What's New previews move around.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private const val POINTER_FADE_MILLIS = 200
internal val UpdatePreviewTouchDotSize = 36.dp
private val PointerCanvasSize = 26.dp
private val PointerOutlineWidth = 2.dp
private const val POINTER_EDGE_ROOM = 1.5f
private val ArrowPointerHotspot = Offset(POINTER_EDGE_ROOM, POINTER_EDGE_ROOM)
private val PointerFillColor = Color.White
private val PointerOutlineColor = Color(0xFF1A1A1A)

/** Where the preview pointer or finger is, in dp from the top-left of the box it moves in. */
internal class UpdatePreviewPointerPosition {
    val x = Animatable(0f)
    val y = Animatable(0f)

    /** Jumps to the point at once. */
    suspend fun snapTo(newX: Dp, newY: Dp) {
        x.snapTo(newX.value)
        y.snapTo(newY.value)
    }

    /** Glides to the point over durationMillis. */
    suspend fun moveTo(newX: Dp, newY: Dp, durationMillis: Int) {
        coroutineScope {
            // Moves across while the next launch moves down, so the pointer travels in a straight line.
            launch { x.animateTo(newX.value, tween(durationMillis, easing = FastOutSlowInEasing)) }
            // Moves down at the same time as the move across.
            launch { y.animateTo(newY.value, tween(durationMillis, easing = FastOutSlowInEasing)) }
        }
    }
}

/** The arrow pointer at the position, fading with isShown. */
@Composable
internal fun UpdatePreviewDesktopPointer(position: UpdatePreviewPointerPosition, isShown: Boolean) {
    val pointerAlpha by animateFloatAsState(if (isShown) 1f else 0f, tween(POINTER_FADE_MILLIS))

    UpdatePreviewPointer(
        modifier = Modifier
            .offset(
                x = position.x.value.dp - ArrowPointerHotspot.x.dp,
                y = position.y.value.dp - ArrowPointerHotspot.y.dp
            )
            .graphicsLayer { alpha = pointerAlpha }
    )
}

/** Draws the white arrow pointer with its dark outline. */
@Composable
private fun UpdatePreviewPointer(modifier: Modifier = Modifier) {
    Canvas(modifier.size(PointerCanvasSize)) {
        val pointerShape = arrowPointerPath(unit = 1.dp.toPx())
        drawPath(pointerShape, PointerOutlineColor, style = Stroke(width = PointerOutlineWidth.toPx(), join = StrokeJoin.Round))
        drawPath(pointerShape, PointerFillColor)
    }
}

/** The soft circle that stands for a finger on phones. */
@Composable
internal fun UpdatePreviewTouchDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(UpdatePreviewTouchDotSize)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f), CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), CircleShape)
    )
}

/** The outline of the arrow pointer. */
private fun arrowPointerPath(unit: Float): Path {
    val corners = listOf(
        Offset(0f, 0f),
        Offset(0f, 17f),
        Offset(4.2f, 13.2f),
        Offset(7f, 19.5f),
        Offset(9.6f, 18.4f),
        Offset(6.9f, 12.3f),
        Offset(12.2f, 12.3f)
    ).map { corner -> (corner + ArrowPointerHotspot) * unit }
    return Path().apply {
        moveTo(corners.first().x, corners.first().y)
        corners.drop(1).forEach { corner -> lineTo(corner.x, corner.y) }
        close()
    }
}
