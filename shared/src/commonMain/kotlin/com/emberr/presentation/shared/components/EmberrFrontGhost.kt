package com.emberr.presentation.shared.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

private const val FRONT_GHOST_FILL_FRACTION = 0.85f
private val FrontGhostTopMargin = 2.dp

@Composable
fun EmberrFrontGhost(modifier: Modifier = Modifier) {
    val logoColor = MaterialTheme.colorScheme.onBackground

    Canvas(modifier = modifier) {
        val logoSize = size.minDimension * FRONT_GHOST_FILL_FRACTION
        val logoTopLeft = Offset(
            x = (size.width - logoSize) / 2f,
            y = FrontGhostTopMargin.toPx() - LOGO_TOP_INSET_FRACTION * logoSize
        )
        drawEmberrLogo(logoTopLeft, logoSize, logoColor)
    }
}
