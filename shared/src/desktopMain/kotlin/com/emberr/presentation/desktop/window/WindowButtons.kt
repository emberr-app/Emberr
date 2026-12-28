// The minimize, maximize and close buttons that Emberr draws itself.
package com.emberr.presentation.desktop.window

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val CloseHoverColor = Color(0xFFE04B4B)
private const val ButtonHoverAlpha = 0.12f
private val GlyphSize = 10.dp
private val GlyphStrokeWidth = 1.4.dp

/** How far apart the two squares of the restore icon are, as a part of its size. */
private const val RestoreGlyphOffsetFraction = 0.25f

internal val WindowButtonSpacing = 4.dp

internal val WindowFrameSize.windowButtonSize: Dp
    get() = if (this == WindowFrameSize.Compact) 22.dp else 26.dp

/** The minimize, maximize and close buttons that belong on one side of the window, in the system's order. */
@Composable
internal fun WindowButtonGroup(
    buttons: List<WindowButtonKind>,
    frameSize: WindowFrameSize,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit
) {
    if (buttons.isEmpty()) return

    Row(horizontalArrangement = Arrangement.spacedBy(WindowButtonSpacing)) {
        buttons.forEach { button ->
            when (button) {
                WindowButtonKind.Minimize ->
                    WindowButton(frameSize = frameSize, onClick = onMinimize) { color -> drawMinimizeGlyph(color) }

                WindowButtonKind.Maximize ->
                    WindowButton(frameSize = frameSize, onClick = onToggleMaximize) { color ->
                        if (isMaximized) drawRestoreGlyph(color) else drawMaximizeGlyph(color)
                    }

                WindowButtonKind.Close ->
                    WindowButton(frameSize = frameSize, onClick = onClose, hoverColor = CloseHoverColor) { color ->
                        drawCloseGlyph(color)
                    }
            }
        }
    }
}

/** One round window button, which is colored while the mouse is over it. */
@Composable
private fun WindowButton(
    frameSize: WindowFrameSize,
    onClick: () -> Unit,
    hoverColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = ButtonHoverAlpha),
    drawGlyph: DrawScope.(Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isCloseButton = hoverColor == CloseHoverColor

    val backgroundColor = when {
        isHovered -> hoverColor
        else -> Color.Transparent
    }
    val glyphColor = when {
        isHovered && isCloseButton -> Color.White
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .size(frameSize.windowButtonSize)
            .clip(RoundedCornerShape(percent = 50))
            .background(backgroundColor)
            .hoverable(interactionSource)
            .pointerInput(onClick) { detectTapGestures(onTap = { onClick() }) },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(GlyphSize)) { drawGlyph(glyphColor) }
    }
}

/** A line across the middle. */
private fun DrawScope.drawMinimizeGlyph(color: Color) {
    drawLine(
        color = color,
        start = Offset(0f, size.height / 2f),
        end = Offset(size.width, size.height / 2f),
        strokeWidth = GlyphStrokeWidth.toPx(),
        cap = StrokeCap.Round
    )
}

/** One empty square, for a window that can grow. */
private fun DrawScope.drawMaximizeGlyph(color: Color) {
    drawRect(color = color, style = Stroke(width = GlyphStrokeWidth.toPx()))
}

/** Two overlapping squares, for a maximized window. */
private fun DrawScope.drawRestoreGlyph(color: Color) {
    val inset = size.width * RestoreGlyphOffsetFraction
    val stroke = Stroke(width = GlyphStrokeWidth.toPx())
    drawRect(
        color = color,
        topLeft = Offset(inset, 0f),
        size = Size(size.width - inset, size.height - inset),
        style = stroke
    )
    drawRect(
        color = color,
        topLeft = Offset(0f, inset),
        size = Size(size.width - inset, size.height - inset),
        style = stroke
    )
}

/** A cross from corner to corner. */
private fun DrawScope.drawCloseGlyph(color: Color) {
    val stroke = GlyphStrokeWidth.toPx()
    drawLine(color, Offset(0f, 0f), Offset(size.width, size.height), stroke, StrokeCap.Round)
    drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), stroke, StrokeCap.Round)
}
