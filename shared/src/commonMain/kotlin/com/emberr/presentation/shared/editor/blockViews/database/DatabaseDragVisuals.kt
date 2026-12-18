// How database rows, cards and columns look while dragged: the faded source, the lifted copy, the drop line and the glide after a drop.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

internal const val DraggedItemSourceAlpha = 0.35f
internal val DraggedItemShadowElevation = 8.dp
internal const val DraggedItemZIndex = 1f
internal val DropIndicatorThickness = 2.dp
internal const val DropSettleMillis = 200
internal const val DropSaveWaitMillis = 3000L
private const val DraggedColumnTintAlpha = 0.06f
private const val DropIndicatorZIndex = 1f
private val DropIndicatorCornerRadius = 1.dp

/** Returns the light primary tint painted behind a table column or view tab while it is dragged. */
@Composable
internal fun draggedColumnBackground(): Color =
    MaterialTheme.colorScheme.primary.copy(alpha = DraggedColumnTintAlpha).compositeOver(MaterialTheme.colorScheme.background)

/** Returns how visible a dragged row's own place is: faded while it is dragged, hidden while its dropped copy glides onto it. */
internal fun draggedSourceAlpha(isBeingDragged: Boolean, isSettling: Boolean): Float = when {
    isSettling -> 0f
    isBeingDragged -> DraggedItemSourceAlpha
    else -> 1f
}

/** Draws the thin primary-colored line that shows where a dragged item will land. */
@Composable
internal fun DatabaseDropIndicator(offset: Offset, width: Dp, height: Dp) {
    Box(
        modifier = Modifier
            .zIndex(DropIndicatorZIndex)
            .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
            .size(width = width, height = height)
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(DropIndicatorCornerRadius))
    )
}
