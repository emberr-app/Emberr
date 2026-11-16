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
import androidx.compose.ui.unit.dp

private const val FRONT_GHOST_FILL_FRACTION = 0.85f
private const val CAT_EAR_TIP_INSET_FRACTION = 0.05f
private val FrontGhostTopMargin = 2.dp

@Composable
fun EmberrFrontGhost(modifier: Modifier = Modifier) {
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
        val catSize = size.minDimension * FRONT_GHOST_FILL_FRACTION
        val catTopLeft = Offset(
            x = (size.width - catSize) / 2f,
            y = FrontGhostTopMargin.toPx() - CAT_EAR_TIP_INSET_FRACTION * catSize
        )
        cloakPath.traceEmberrCatCloak(phase)
        drawEmberrCat(cloakPath, phase, catTopLeft, catSize, catColors)
    }
}
