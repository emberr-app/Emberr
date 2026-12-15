package com.emberr.presentation.shared.components.visuals

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

private const val LOGO_FILL_FRACTION = 0.8f

@Composable
fun EmberrLogo(modifier: Modifier = Modifier) {
    val logoColor = MaterialTheme.colorScheme.onBackground

    Canvas(modifier = modifier) {
        drawEmberrLogoCentered(center, size.minDimension * LOGO_FILL_FRACTION, logoColor)
    }
}
