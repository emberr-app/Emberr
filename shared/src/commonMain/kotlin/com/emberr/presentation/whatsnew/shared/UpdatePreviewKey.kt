// A keyboard key for the What's New previews, shown while a step uses the keyboard.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBorder

private const val KEY_FADE_MILLIS = 180
private const val KEY_PRESS_MILLIS = 110
private const val PRESSED_KEY_SCALE = 0.9f
private val KeyShape = RoundedCornerShape(12.dp)
private val KeyBottomGap = 56.dp
private val KeyHorizontalPadding = 28.dp
private val KeyVerticalPadding = 14.dp

/** Shows the key near the bottom of the preview, a little smaller while it is pressed. */
@Composable
internal fun BoxScope.UpdatePreviewKey(label: String, isShown: Boolean, isPressed: Boolean) {
    val keyScale by animateFloatAsState(if (isPressed) PRESSED_KEY_SCALE else 1f, tween(KEY_PRESS_MILLIS))
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(KEY_FADE_MILLIS)),
        exit = fadeOut(tween(KEY_FADE_MILLIS)),
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = KeyBottomGap)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = keyScale
                    scaleY = keyScale
                }
                .customEmberrShadow(KeyShape)
                .clip(KeyShape)
                .background(MaterialTheme.colorScheme.surface)
                .emberrBorder(KeyShape)
                .padding(horizontal = KeyHorizontalPadding, vertical = KeyVerticalPadding)
        )
    }
}
