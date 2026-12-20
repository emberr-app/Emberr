// Pieces shared by every cropped image the user can drag to a new position: its small buttons and its crop math.
package com.emberr.presentation.shared.cover

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.emberr.domain.cover.CoverPosition
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBlur
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.move
import emberr.shared.generated.resources.note_drag_image_to_reposition
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val LowestCoverPosition = 0f
private const val HighestCoverPosition = 1f
private const val SmallestHiddenPixelsToReposition = 1f
private val CoverButtonShape = RoundedCornerShape(7.dp)
private val CoverPillHorizontalPadding = 8.dp
private val CoverPillVerticalPadding = 3.dp
private val CoverDragHintIconSize = 16.dp
private val CoverDragHintShadowBlur = 2.dp
private val CoverDragHintShadowDrop = 1.dp
private const val CoverDragHintShadowAlpha = 0.5f

/** Gives a small button over an image the blurred rounded surface every such button shares, blurring what [hazeState] holds. */
@Composable
internal fun Modifier.coverButtonSurface(hazeState: HazeState): Modifier = this
    .clip(CoverButtonShape)
    .emberrBlur(hazeState, EmberrBlur.Regular)

/** Shows a small blurred text button over an image, clickable when [onClick] is given. */
@Composable
internal fun CoverPill(
    text: String,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall),
        modifier = modifier
            .coverButtonSurface(hazeState)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = CoverPillHorizontalPadding, vertical = CoverPillVerticalPadding)
    )
}

/** Shows a white move icon with a soft shadow over an image being repositioned, as a sign that the image can be dragged. */
@Composable
internal fun CoverDragHint(modifier: Modifier = Modifier) {
    val moveIcon = painterResource(Res.drawable.move)
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        Icon(
            painter = moveIcon,
            contentDescription = null,
            tint = Color.Black.copy(alpha = CoverDragHintShadowAlpha),
            modifier = Modifier
                .offset(y = CoverDragHintShadowDrop)
                .size(CoverDragHintIconSize)
                .blur(CoverDragHintShadowBlur, BlurredEdgeTreatment.Unbounded)
        )
        Icon(
            painter = moveIcon,
            contentDescription = stringResource(Res.string.note_drag_image_to_reposition),
            tint = Color.White,
            modifier = Modifier.size(CoverDragHintIconSize)
        )
    }
}

/** Returns how many pixels of the image's width and height the crop hides, or zero while either size is unknown. */
internal fun hiddenCoverSize(imageSize: IntSize, coverSize: IntSize): Size {
    if (imageSize.width <= 0 || imageSize.height <= 0 || coverSize.width <= 0 || coverSize.height <= 0) return Size.Zero
    val cropScale = maxOf(
        coverSize.width.toFloat() / imageSize.width,
        coverSize.height.toFloat() / imageSize.height
    )
    return Size(
        width = imageSize.width * cropScale - coverSize.width,
        height = imageSize.height * cropScale - coverSize.height
    )
}

/** Returns whether the crop hides enough of the image, on either side, for it to be moved. */
internal fun canRepositionCover(hiddenSize: Size): Boolean =
    hiddenSize.width > SmallestHiddenPixelsToReposition || hiddenSize.height > SmallestHiddenPixelsToReposition

/** Returns the position after a drag of [dragAmount] pixels, moving only along the sides the crop hides, so the image follows the finger. */
internal fun draggedCoverPosition(position: CoverPosition, dragAmount: Offset, hiddenSize: Size): CoverPosition =
    CoverPosition(
        horizontal = draggedAlong(position.horizontal, dragAmount.x, hiddenSize.width),
        vertical = draggedAlong(position.vertical, dragAmount.y, hiddenSize.height)
    )

/** Returns one side's position after a drag of [dragPixels], or the same position when the crop hides nothing on that side. */
private fun draggedAlong(position: Float, dragPixels: Float, hiddenPixels: Float): Float {
    if (hiddenPixels <= SmallestHiddenPixelsToReposition) return position
    return (position - dragPixels / hiddenPixels).coerceIn(LowestCoverPosition, HighestCoverPosition)
}
