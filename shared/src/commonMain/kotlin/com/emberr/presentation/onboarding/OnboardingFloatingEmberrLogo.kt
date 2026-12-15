package com.emberr.presentation.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.visuals.drawEmberrLogoCentered

private val FloatingEmberrLogoSize = 44.dp
private const val MOBILE_LOGO_HEIGHT_SHARE = 0.12f
private const val DESKTOP_LOGO_HEIGHT_SHARE = 0.08f

@Composable
internal fun FloatingEmberrLogo(textStartX: () -> Float, modifier: Modifier = Modifier) {
    val logoColor = MaterialTheme.colorScheme.onBackground
    val logoHeightShare = if (isDesktopPlatform) DESKTOP_LOGO_HEIGHT_SHARE else MOBILE_LOGO_HEIGHT_SHARE

    Canvas(modifier = modifier) {
        val logoSize = FloatingEmberrLogoSize.toPx()
        val logoCenter = Offset(textStartX() + logoSize / 2f, logoHeightShare * size.height)
        drawEmberrLogoCentered(logoCenter, logoSize, logoColor)
    }
}
