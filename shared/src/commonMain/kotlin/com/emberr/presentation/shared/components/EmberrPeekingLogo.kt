package com.emberr.presentation.shared.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val PEEKING_LOGO_FILL_FRACTION = 0.85f
private val PeekingLogoTopMargin = 2.dp

@Composable
fun EmberrPeekingLogo(modifier: Modifier = Modifier) {
    val logoColor = MaterialTheme.colorScheme.onBackground

    Canvas(modifier = modifier) {
        drawEmberrLogoWithTopAt(PeekingLogoTopMargin.toPx(), size.minDimension * PEEKING_LOGO_FILL_FRACTION, logoColor)
    }
}
