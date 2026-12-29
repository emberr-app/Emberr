// The frame around a movie or book block, which fades between its search, loading card and ticket card.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform

private const val PART_FADE_IN_MILLIS = 220
private const val PART_FADE_OUT_MILLIS = 120
private const val PART_RESIZE_MILLIS = 260
private val TitleBlockVerticalPadding = 4.dp

/** What a movie or book block is showing at the moment. */
internal enum class TitleBlockPart { SEARCH, LOADING, CARD, NOTHING }

/** Holds a movie or book block: fades between its search, loading and card parts, and selects the block on a long press. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TitleBlockFrame(
    shownPart: TitleBlockPart,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    content: @Composable (TitleBlockPart) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = TitleBlockVerticalPadding)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (inSelectionMode) onToggleSelection() },
                onLongClick = if (isDesktopPlatform) null else onToggleSelection
            )
    ) {
        AnimatedContent(
            targetState = shownPart,
            transitionSpec = {
                fadeIn(tween(PART_FADE_IN_MILLIS, delayMillis = PART_FADE_OUT_MILLIS)) togetherWith
                    fadeOut(tween(PART_FADE_OUT_MILLIS)) using
                    SizeTransform(clip = false) { _, _ -> tween(PART_RESIZE_MILLIS) }
            }
        ) { part -> content(part) }
    }
}
