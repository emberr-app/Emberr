// The scene box every What's New preview draws in, and the loop that replays its steps.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

private const val SCENE_FADE_MILLIS = 350
private val EndPause = 2400.milliseconds

/** Fills the preview frame, fades with contentAlpha, and is the box the pointer and its targets are measured in. */
@Composable
internal fun UpdatePreviewScene(
    contentAlpha: Animatable<Float, AnimationVector1D>,
    targets: UpdatePreviewTargets,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = contentAlpha.value }
            .then(targets.sceneModifier()),
        content = content
    )
}

/** Replays a preview forever: resets it, fades it in, runs its steps, holds the last step, then fades it out. */
internal suspend fun loopUpdatePreview(
    contentAlpha: Animatable<Float, AnimationVector1D>,
    reset: suspend () -> Unit,
    steps: suspend () -> Unit
) {
    while (true) {
        reset()
        contentAlpha.animateTo(1f, tween(SCENE_FADE_MILLIS))
        steps()
        delay(EndPause)
        contentAlpha.animateTo(0f, tween(SCENE_FADE_MILLIS))
    }
}
