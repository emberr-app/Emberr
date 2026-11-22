package com.emberr.presentation.shared.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset

private const val EMBERR_GHOST_FILL_FRACTION = 0.8f

@Composable
fun EmberrGhost(modifier: Modifier = Modifier) {
    val logoColor = MaterialTheme.colorScheme.onBackground

    Canvas(modifier = modifier) {
        val logoSize = size.minDimension * EMBERR_GHOST_FILL_FRACTION
        val logoTopLeft = Offset(center.x - logoSize / 2f, center.y - logoSize / 2f)
        drawEmberrLogo(logoTopLeft, logoSize, logoColor)
    }
}
