package com.emberr.presentation.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.drawEmberrLogo

private val FloatingEmberrGhostSize = 44.dp
private val FloatingSpot = Offset(0.15f, 0.12f)

@Composable
internal fun FloatingEmberrGhost(modifier: Modifier = Modifier) {
    val logoColor = MaterialTheme.colorScheme.onBackground

    Canvas(modifier = modifier) {
        val logoSize = FloatingEmberrGhostSize.toPx()
        val logoCenter = Offset(FloatingSpot.x * size.width, FloatingSpot.y * size.height)
        val logoTopLeft = Offset(logoCenter.x - logoSize / 2f, logoCenter.y - logoSize / 2f)
        drawEmberrLogo(logoTopLeft, logoSize, logoColor)
    }
}
