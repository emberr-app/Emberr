package com.emberr.presentation.shared.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset

private const val FRONT_GHOST_FILL_FRACTION = 0.85f

@Composable
fun EmberrFrontGhost(modifier: Modifier = Modifier) {
    val catColors = emberrCatColors()

    Canvas(modifier = modifier) {
        val catSize = size.minDimension * FRONT_GHOST_FILL_FRACTION
        val catTopLeft = Offset(
            x = (size.width - catSize) / 2f,
            y = (size.height - catSize) / 2f
        )
        drawEmberrLogo(catTopLeft, catSize, catColors.face)
    }
}
