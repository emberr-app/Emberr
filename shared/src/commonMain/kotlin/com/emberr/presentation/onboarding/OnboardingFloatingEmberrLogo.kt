package com.emberr.presentation.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.drawEmberrLogoCentered

private val FloatingEmberrLogoSize = 44.dp
private const val FLOATING_LOGO_HEIGHT_SHARE = 0.12f

@Composable
internal fun FloatingEmberrLogo(textStartX: () -> Float, modifier: Modifier = Modifier) {
    val logoColor = MaterialTheme.colorScheme.onBackground

    Canvas(modifier = modifier) {
        val logoSize = FloatingEmberrLogoSize.toPx()
        val logoCenter = Offset(textStartX() + logoSize / 2f, FLOATING_LOGO_HEIGHT_SHARE * size.height)
        drawEmberrLogoCentered(logoCenter, logoSize, logoColor)
    }
}
