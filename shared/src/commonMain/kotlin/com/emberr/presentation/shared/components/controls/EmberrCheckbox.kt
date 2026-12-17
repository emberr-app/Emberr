// The app's rounded checkbox, with a half-filled look for to-dos in progress.
package com.emberr.presentation.shared.components.controls

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The checkbox's size when the caller doesn't pick one. */
val EmberrCheckboxDefaultSize = 24.dp

private val CheckboxCornerRadius = 5.dp
private val CheckboxBorderWidth = 1.25.dp
private val TickStrokeWidth = 1.8.dp
private val CheckedBoxInset = 3.dp
private val UncheckedBoxInset = 5.dp
private const val CheckAnimationMillis = 120
private const val InProgressFillShare = 0.5f

/** Draws the app's checkbox: a rounded outline when unchecked, its left half filled when in progress, a filled box with a tick when checked; contentDescription adds words for screen readers. */
@Composable
fun EmberrCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    tickColor: Color = MaterialTheme.colorScheme.primary,
    checkboxSize: Dp = EmberrCheckboxDefaultSize,
    uncheckedBorderColor: Color = MaterialTheme.colorScheme.outline,
    isInProgress: Boolean = false,
    contentDescription: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val fillColor by animateColorAsState(if (checked) MaterialTheme.colorScheme.surface else Color.Transparent, tween(CheckAnimationMillis))
    val borderColor by animateColorAsState(if (checked) MaterialTheme.colorScheme.surface else uncheckedBorderColor, tween(CheckAnimationMillis))
    val tickAlpha by animateFloatAsState(if (checked) 1f else 0f, tween(CheckAnimationMillis))
    val inProgressFillAlpha by animateFloatAsState(if (isInProgress && !checked) 1f else 0f, tween(CheckAnimationMillis))
    val boxSize by animateDpAsState(if (checked) checkboxSize - CheckedBoxInset else checkboxSize - UncheckedBoxInset, tween(CheckAnimationMillis))

    Box(
        modifier = modifier
            .requiredSize(checkboxSize)
            .then(if (contentDescription == null) Modifier else Modifier.semantics { this.contentDescription = contentDescription })
            .then(
                if (onCheckedChange == null) Modifier else Modifier.toggleable(
                    value = checked,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Checkbox,
                    onValueChange = onCheckedChange
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(boxSize)) {
            val borderWidth = CheckboxBorderWidth.toPx()
            val cornerRadiusPx = CheckboxCornerRadius.toPx()
            drawRoundRect(color = fillColor, cornerRadius = CornerRadius(cornerRadiusPx))
            clipRect(right = size.width * InProgressFillShare) {
                drawRoundRect(color = borderColor.copy(alpha = borderColor.alpha * inProgressFillAlpha), cornerRadius = CornerRadius(cornerRadiusPx))
            }
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(borderWidth / 2, borderWidth / 2),
                size = Size(size.width - borderWidth, size.height - borderWidth),
                cornerRadius = CornerRadius(cornerRadiusPx - borderWidth / 2),
                style = Stroke(width = borderWidth)
            )
            val tickPath = Path().apply {
                moveTo(size.width * 0.31f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.65f)
                lineTo(size.width * 0.70f, size.height * 0.37f)
            }
            drawPath(
                path = tickPath,
                color = tickColor.copy(alpha = tickAlpha),
                style = Stroke(width = TickStrokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
