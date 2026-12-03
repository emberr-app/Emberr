package com.emberr.presentation.shared.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val MenuIconSize = 20.dp

@Composable
fun EmberrMenuIcon(icon: Painter, tint: Color = MaterialTheme.colorScheme.onSurface) {
    Icon(painter = icon, contentDescription = null, tint = tint, modifier = Modifier.size(MenuIconSize))
}

@Composable
fun EmberrMenuIcon(icon: DrawableResource, tint: Color = MaterialTheme.colorScheme.onSurface) {
    EmberrMenuIcon(icon = painterResource(icon), tint = tint)
}
