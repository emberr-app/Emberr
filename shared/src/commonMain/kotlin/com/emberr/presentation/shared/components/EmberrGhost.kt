package com.emberr.presentation.shared.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.sin

private const val EMBERR_GHOST_FILL_FRACTION = 0.8f

@Composable
fun EmberrGhost(modifier: Modifier = Modifier) {
    val catColors = emberrCatColors()
    val cloakPath = remember { Path() }
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var previousFrameNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                phase += (frameNanos - previousFrameNanos) / 1_000_000_000f
                previousFrameNanos = frameNanos
            }
        }
    }

    Canvas(modifier = modifier) {
        val catSize = size.minDimension * EMBERR_GHOST_FILL_FRACTION
        val catCenter = Offset(center.x, center.y + sin(phase * 1.8f) * catSize * 0.08f)
        val catTopLeft = Offset(catCenter.x - catSize / 2f, catCenter.y - catSize / 2f)
        val leanDegrees = sin(phase * 1.3f) * 2f

        rotate(degrees = leanDegrees, pivot = catCenter) {
            cloakPath.traceEmberrCatCloak(phase)
            drawEmberrCat(cloakPath, phase, catTopLeft, catSize, catColors)
        }
    }
}
