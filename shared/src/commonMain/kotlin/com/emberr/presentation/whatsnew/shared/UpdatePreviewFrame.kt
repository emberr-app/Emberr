// The frame around a What's New preview: a phone on phones and an app window on desktop, drawn to scale.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBorder

private val PhoneFrameWidth = 364.dp
private val PhoneFrameHeight = 756.dp
private val PhoneSideGap = 20.dp
private const val PHONE_USUAL_SCALE = 330f / 364f
private const val PHONE_SHARE_OF_FREE_HEIGHT = 1.06f
private val WindowWidth = 760.dp
private val WindowHeight = 540.dp
private val WindowPartPastPageEdge = 96.dp
private val WindowShape = RoundedCornerShape(16.dp)

/** Draws the content inside a phone or a window as a still picture that ignores taps, clicks and the keyboard. */
@Composable
internal fun UpdatePreviewFrame(content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(
        contentAlignment = if (isDesktopPlatform) Alignment.Center else Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .clearAndSetSemantics {}
            .focusProperties { onEnter = { cancelFocusChange() } }
            .focusGroup()
    ) {
        if (isDesktopPlatform) {
            val scale = minOf((maxWidth + WindowPartPastPageEdge) / WindowWidth, maxHeight / WindowHeight)
            ScaledDrawing(width = WindowWidth, height = WindowHeight, scale = scale) { WindowFrame(content) }
        } else {
            val scaleForHeight = maxHeight * PHONE_SHARE_OF_FREE_HEIGHT / PhoneFrameHeight
            val scale = minOf((maxWidth - PhoneSideGap * 2) / PhoneFrameWidth, maxOf(PHONE_USUAL_SCALE, scaleForHeight))
            ScaledDrawing(width = PhoneFrameWidth, height = PhoneFrameHeight, scale = scale) { UpdatePreviewPhone(content) }
        }
        TouchBlocker()
    }
}

/** Draws content made for a fixed size smaller or larger; when it doesn't fit it runs off the right and bottom. */
@Composable
private fun ScaledDrawing(width: Dp, height: Dp, scale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current.density
    val scaledDensity = remember(density, scale) { Density(density = density * scale, fontScale = 1f) }
    Box(
        modifier = Modifier
            .wrapContentSize(align = Alignment.TopStart, unbounded = true)
            .size(width = width * scale, height = height * scale)
    ) {
        CompositionLocalProvider(LocalDensity provides scaledDensity, content = content)
    }
}

/** The app's window with its rounded corners. */
@Composable
private fun WindowFrame(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .customEmberrShadow(WindowShape)
            .clip(WindowShape)
            .background(MaterialTheme.colorScheme.background)
            .emberrBorder(WindowShape),
        content = content
    )
}

/** Covers the preview so taps and clicks do nothing. */
@Composable
private fun BoxScope.TouchBlocker() {
    Box(modifier = Modifier.matchParentSize().pointerInput(Unit) {})
}
