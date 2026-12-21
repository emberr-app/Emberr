// The pointer or touch dot the What's New previews move around, and the pauses their steps share.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import kotlin.time.Duration.Companion.milliseconds

internal const val UPDATE_PREVIEW_POINTER_MOVE_MILLIS = 700
internal val UpdatePreviewShortPause = 350.milliseconds
internal val UpdatePreviewStepPause = 700.milliseconds
internal val UpdatePreviewLongPause = 1200.milliseconds
private const val TOUCH_DOT_FADE_MILLIS = 200

/** Shows the arrow pointer on desktop or a touch dot on phones at the position, fading with isShown. */
@Composable
internal fun UpdatePreviewTapPoint(position: UpdatePreviewPointerPosition, isShown: Boolean) {
    if (isDesktopPlatform) {
        UpdatePreviewDesktopPointer(position = position, isShown = isShown)
        return
    }
    val dotAlpha by animateFloatAsState(if (isShown) 1f else 0f, tween(TOUCH_DOT_FADE_MILLIS))
    UpdatePreviewTouchDot(
        modifier = Modifier
            .offset(
                x = position.x.value.dp - UpdatePreviewTouchDotSize / 2,
                y = position.y.value.dp - UpdatePreviewTouchDotSize / 2
            )
            .graphicsLayer { alpha = dotAlpha }
    )
}
