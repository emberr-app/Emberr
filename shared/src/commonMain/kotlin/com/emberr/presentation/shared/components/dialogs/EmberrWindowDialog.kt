// Shared desktop dialog: dims the window and shows content in a large centered rounded window that can grow to fill it.
package com.emberr.presentation.shared.components.dialogs

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.emberr.presentation.shared.components.layout.LocalIsPageWithoutTabs
import com.emberr.presentation.shared.components.layout.LocalWindowButtonsHeight
import com.emberr.presentation.shared.components.visuals.LocalEmberrBlurSource
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private const val WindowDialogWidthFraction = 0.8f
private const val WindowDialogHeightFraction = 0.88f
private val WindowDialogCornerRadius = 18.dp
private const val WindowDialogAnimationMillis = 200
private const val WindowDialogHiddenScale = 0.96f

/** Dims the window and shows content in a centered rounded window whose menus blur the dialog; expandProgress 1 grows it to fill the window, with its content below the window buttons. */
@Composable
fun EmberrWindowDialog(
    isOpen: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    expandProgress: Float = 0f,
    usesPageColors: Boolean = false,
    onClosed: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    val visibility = remember { Animatable(0f) }
    val currentOnClosed by rememberUpdatedState(onClosed)
    // Fades and scales the dialog in when it opens, and out before reporting that it closed.
    LaunchedEffect(isOpen) {
        val animationSpec = tween<Float>(WindowDialogAnimationMillis, easing = FastOutSlowInEasing)
        if (isOpen) {
            visibility.animateTo(1f, animationSpec)
        } else if (visibility.value > 0f) {
            visibility.animateTo(0f, animationSpec)
            currentOnClosed()
        }
    }
    val isOnScreen by remember { derivedStateOf { visibility.value > 0f } }
    if (!isOpen && !isOnScreen) return
    val dialogBlurSource = remember { HazeState() }

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = visibility.value * (1f - expandProgress) }
                .background(Color.Black.copy(alpha = OverlayDimAlpha))
                .pointerInput(isOpen) { if (isOpen) detectTapGestures { onDismissRequest() } }
        )
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth(lerp(WindowDialogWidthFraction, 1f, expandProgress))
                .fillMaxHeight(lerp(WindowDialogHeightFraction, 1f, expandProgress))
                .graphicsLayer {
                    val scale = lerp(WindowDialogHiddenScale, 1f, visibility.value)
                    scaleX = scale
                    scaleY = scale
                    alpha = visibility.value
                    shape = RoundedCornerShape(WindowDialogCornerRadius * (1f - expandProgress))
                    clip = true
                }
                .pointerInput(Unit) {}
        ) {
            val pageColorScheme = MaterialTheme.colorScheme
            val floatingColorScheme = rememberFloatingDialogColorScheme()
            MaterialTheme(colorScheme = if (usesPageColors) pageColorScheme else floatingColorScheme) {
                CompositionLocalProvider(
                    LocalPageColorScheme provides pageColorScheme,
                    LocalIsPageWithoutTabs provides false,
                    LocalEmberrBlurSource provides dialogBlurSource
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(dialogBlurSource)
                            .background(MaterialTheme.colorScheme.background)
                            .padding(top = LocalWindowButtonsHeight.current * expandProgress),
                        content = content
                    )
                }
            }
        }
    }
}
