package com.emberr.presentation.shared.components.visuals

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

val LocalEmberrBlurSource = staticCompositionLocalOf<HazeState?> { null }

val isBlurFallbackForced = mutableStateOf(false)

object EmberrBlur {

    const val ChromeTintAlpha = 0.6f

    /** Chrome floating over content — icon buttons, pills, top bars. */
    val Regular: HazeStyle
        @Composable
        @ReadOnlyComposable
        get() = HazeStyle(
            backgroundColor = MaterialTheme.colorScheme.background,
            tints = listOf(
                HazeTint(MaterialTheme.colorScheme.background.copy(alpha = ChromeTintAlpha))
            ),
            blurRadius = 40.dp,
            noiseFactor = 0f,
            fallbackTint = HazeTint(MaterialTheme.colorScheme.background)
        )

    @Composable
    @ReadOnlyComposable
    fun headerFadeTint(fadeProgress: Float, fullTintAlpha: Float): HazeStyle = HazeStyle(
        backgroundColor = MaterialTheme.colorScheme.background,
        tints = listOf(
            HazeTint(MaterialTheme.colorScheme.background.copy(alpha = lerp(ChromeTintAlpha, maxOf(ChromeTintAlpha, fullTintAlpha), fadeProgress)))
        ),
        blurRadius = 40.dp,
        noiseFactor = 0f,
        fallbackTint = HazeTint(MaterialTheme.colorScheme.background)
    )

    val MobileMenu: HazeStyle
        @Composable
        @ReadOnlyComposable
        get() = HazeStyle(
            backgroundColor = MaterialTheme.colorScheme.background,
            tints = listOf(
                HazeTint(MaterialTheme.colorScheme.background.copy(alpha = ChromeTintAlpha + 0.05f))
            ),
            blurRadius = 40.dp,
            noiseFactor = 0f,
            fallbackTint = HazeTint(MaterialTheme.colorScheme.background)
        )

    val DesktopMenu: HazeStyle
        @Composable
        @ReadOnlyComposable
        get() = HazeStyle(
            backgroundColor = MaterialTheme.colorScheme.surface,
            tints = listOf(
                HazeTint(MaterialTheme.colorScheme.surface.copy(alpha = ChromeTintAlpha))
            ),
            blurRadius = 40.dp,
            noiseFactor = 0f,
            fallbackTint = HazeTint(MaterialTheme.colorScheme.surface)
        )

    /** Heavier separation — sheets, dialogs, anything that must hold long-form text. */
    val Thick: HazeStyle
        @Composable
        @ReadOnlyComposable
        get() = HazeStyle(
            backgroundColor = MaterialTheme.colorScheme.surface,
            tints = listOf(
                HazeTint(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
            ),
            blurRadius = 40.dp,
            noiseFactor = 0f,
            fallbackTint = HazeTint(MaterialTheme.colorScheme.surface)
        )

    /** Glass over a dark photo, where a surface-coloured tint would fight the image. */
    val OnImage: HazeStyle
        @Composable
        @ReadOnlyComposable
        get() = HazeStyle(
            backgroundColor = Color.Black,
            tints = listOf(
                HazeTint(Color.White.copy(alpha = 0.10f)),
                HazeTint(Color.Black.copy(alpha = 0.18f))
            ),
            blurRadius = 36.dp,
            noiseFactor = 0f,
            fallbackTint = HazeTint(Color.Black)
        )
}

/**
 * No-op when [hazeState] is null, so callers can pass it through unconditionally.
 */
fun Modifier.emberrBlur(
    hazeState: HazeState?,
    style: HazeStyle
): Modifier = if (hazeState == null) this else hazeEffect(hazeState, style) {
    blurEnabled = HazeDefaults.blurEnabled() && !isBlurFallbackForced.value
}