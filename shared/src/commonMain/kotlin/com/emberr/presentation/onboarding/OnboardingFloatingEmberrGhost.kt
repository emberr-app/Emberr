package com.emberr.presentation.onboarding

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
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.drawEmberrCat
import com.emberr.presentation.shared.components.emberrCatColors
import com.emberr.presentation.shared.components.traceEmberrCatCloak
import kotlin.math.cos
import kotlin.math.sin

private val FloatingEmberrGhostSize = 56.dp
private val FloatingSpot = Offset(0.15f, 0.12f)

@Composable
internal fun FloatingEmberrGhost(modifier: Modifier = Modifier) {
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
        val catSize = FloatingEmberrGhostSize.toPx()
        val catCenter = Offset(
            x = (FloatingSpot.x + sin(phase * 0.7f) * 0.015f) * size.width,
            y = (FloatingSpot.y + cos(phase * 0.9f) * 0.02f) * size.height + sin(phase * 1.8f) * catSize * 0.08f
        )
        val catTopLeft = Offset(catCenter.x - catSize / 2f, catCenter.y - catSize / 2f)
        val leanDegrees = sin(phase * 1.3f) * 2f

        rotate(degrees = leanDegrees, pivot = catCenter) {
            cloakPath.traceEmberrCatCloak(phase)
            drawEmberrCat(cloakPath, phase, catTopLeft, catSize, catColors)
        }
    }
}
