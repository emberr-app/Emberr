package com.emberr.presentation.whatsnew

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import kotlin.math.abs

private const val GHOST_SIDE_INSET = 0.1f
private const val GHOST_HEAD_TOP = 0.05f
private const val GHOST_HEM_TOP = 0.86f
private const val GHOST_HEM_BOTTOM = 0.98f
private const val GHOST_HEM_BUMP_COUNT = 3
private const val GHOST_EYE_HEIGHT = 0.42f
private const val GHOST_EYE_SPACING = 0.13f
private const val GHOST_EYE_RADIUS_X = 0.055f
private const val GHOST_EYE_RADIUS_Y = 0.075f
private const val GHOST_BLINK_INTERVAL_SECONDS = 3.7f
private const val GHOST_BLINK_DURATION_SECONDS = 0.16f
private const val GHOST_CLOSED_EYE_OPENNESS = 0.12f

@Composable
internal fun UpdatePeekGhost(modifier: Modifier = Modifier) {
    val bodyColor = MaterialTheme.colorScheme.onBackground
    val eyeColor = MaterialTheme.colorScheme.background
    val bodyPath = remember { Path() }
    var secondsShown by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var previousFrameNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                secondsShown += (frameNanos - previousFrameNanos) / 1_000_000_000f
                previousFrameNanos = frameNanos
            }
        }
    }

    Canvas(modifier = modifier) {
        val ghostSize = size.minDimension
        val ghostTopLeft = Offset(x = (size.width - ghostSize) / 2f, y = (size.height - ghostSize) / 2f)

        fun pointAt(x: Float, y: Float) = ghostTopLeft + Offset(x, y) * ghostSize

        bodyPath.reset()
        val headLeft = pointAt(GHOST_SIDE_INSET, 0f)
        val headRight = pointAt(1f - GHOST_SIDE_INSET, 0f)
        val headDiameter = headRight.x - headLeft.x
        val headTop = pointAt(0f, GHOST_HEAD_TOP).y
        bodyPath.arcTo(
            rect = Rect(offset = Offset(headLeft.x, headTop), size = Size(headDiameter, headDiameter)),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 180f,
            forceMoveTo = true
        )

        val hemTop = pointAt(0f, GHOST_HEM_TOP).y
        val hemBottom = pointAt(0f, GHOST_HEM_BOTTOM).y
        bodyPath.lineTo(headRight.x, hemTop)
        val bumpWidth = headDiameter / GHOST_HEM_BUMP_COUNT
        for (bumpIndex in 0 until GHOST_HEM_BUMP_COUNT) {
            val bumpStartX = headRight.x - bumpWidth * bumpIndex
            val bumpEndX = bumpStartX - bumpWidth
            bodyPath.cubicTo(bumpStartX, hemBottom, bumpEndX, hemBottom, bumpEndX, hemTop)
        }
        bodyPath.close()
        drawPath(path = bodyPath, color = bodyColor)

        val openness = ghostEyeOpenness(secondsShown)
        val eyeSize = Size(
            width = GHOST_EYE_RADIUS_X * 2f * ghostSize,
            height = GHOST_EYE_RADIUS_Y * 2f * ghostSize * openness
        )
        for (eyeCenterX in listOf(0.5f - GHOST_EYE_SPACING, 0.5f + GHOST_EYE_SPACING)) {
            val eyeCenter = pointAt(eyeCenterX, GHOST_EYE_HEIGHT)
            drawOval(
                color = eyeColor,
                topLeft = Offset(eyeCenter.x - eyeSize.width / 2f, eyeCenter.y - eyeSize.height / 2f),
                size = eyeSize
            )
        }
    }
}

private fun ghostEyeOpenness(secondsShown: Float): Float {
    val timeInBlinkCycle = secondsShown % GHOST_BLINK_INTERVAL_SECONDS
    if (timeInBlinkCycle > GHOST_BLINK_DURATION_SECONDS) return 1f
    val halfBlink = GHOST_BLINK_DURATION_SECONDS / 2f
    return (abs(timeInBlinkCycle - halfBlink) / halfBlink).coerceAtLeast(GHOST_CLOSED_EYE_OPENNESS)
}
