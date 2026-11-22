package com.emberr.presentation.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.drawEmberrLogoCentered

private val FloatingEmberrLogoSize = 44.dp
private val FloatingSpot = Offset(0.15f, 0.12f)

@Composable
internal fun FloatingEmberrLogo(modifier: Modifier = Modifier) {
    val logoColor = MaterialTheme.colorScheme.onBackground

    Canvas(modifier = modifier) {
        val logoCenter = Offset(FloatingSpot.x * size.width, FloatingSpot.y * size.height)
        drawEmberrLogoCentered(logoCenter, FloatingEmberrLogoSize.toPx(), logoColor)
    }
}
