package com.emberr.presentation.shared.components.menus

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

val EmberrMenuIconSize = 20.dp
val SquareFrameMenuIconSize = 18.dp

@Composable
fun EmberrMenuIcon(icon: Painter, tint: Color = MaterialTheme.colorScheme.onSurface, iconSize: Dp = EmberrMenuIconSize) {
    Icon(
        painter = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(EmberrMenuIconSize).padding((EmberrMenuIconSize - iconSize) / 2)
    )
}

@Composable
fun EmberrMenuIcon(icon: DrawableResource, tint: Color = MaterialTheme.colorScheme.onSurface, iconSize: Dp = EmberrMenuIconSize) {
    EmberrMenuIcon(icon = painterResource(icon), tint = tint, iconSize = iconSize)
}
