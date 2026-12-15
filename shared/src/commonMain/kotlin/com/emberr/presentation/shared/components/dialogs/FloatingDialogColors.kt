// Colors for desktop dialogs and panels: the dim behind them, and lifted dialog colors in dark themes.
package com.emberr.presentation.shared.components.dialogs

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.emberr.ui.theme.LocalAppIsDark

/** Black dim strength behind desktop dialogs and slide-in panels. */
const val OverlayDimAlpha = 0.45f

/** The page's own colors, set by a dialog that changes them, so content like the canvas can look as it does on the page. */
val LocalPageColorScheme = staticCompositionLocalOf<ColorScheme?> { null }

/** App colors with the surface color as the page background in dark themes, so a floating dialog stands out from the dimmed page. */
@Composable
fun rememberFloatingDialogColorScheme(): ColorScheme {
    val baseColorScheme = MaterialTheme.colorScheme
    val usesSurfaceBackground = LocalAppIsDark.current
    return remember(baseColorScheme, usesSurfaceBackground) {
        if (usesSurfaceBackground) baseColorScheme.copy(background = baseColorScheme.surface) else baseColorScheme
    }
}

/** App colors with surfaceVariant as the surface color in dark themes, so cards inside a surface-colored dialog stay visible. */
@Composable
fun rememberLiftedSurfaceColorScheme(): ColorScheme {
    val baseColorScheme = MaterialTheme.colorScheme
    val liftsSurface = LocalAppIsDark.current
    return remember(baseColorScheme, liftsSurface) {
        if (liftsSurface) baseColorScheme.copy(surface = baseColorScheme.surfaceVariant) else baseColorScheme
    }
}
