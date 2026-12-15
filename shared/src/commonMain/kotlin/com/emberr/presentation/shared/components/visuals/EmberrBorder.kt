package com.emberr.presentation.shared.components.visuals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.ui.theme.ColorThemePreference
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.LocalColorThemePreference

private val NormalBorderWidth = 0.5.dp
private val HighContrastBorderWidth = 1.dp

private val isHighContrastTheme: Boolean
    @Composable get() = LocalColorThemePreference.current == ColorThemePreference.HIGH_CONTRAST

val emberrBorderWidth: Dp
    @Composable get() = if (isHighContrastTheme) HighContrastBorderWidth else NormalBorderWidth

val emberrBorderColor: Color
    @Composable get() =
        when {
            isHighContrastTheme -> MaterialTheme.colorScheme.outlineVariant
            !LocalAppIsDark.current -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
            isDesktopPlatform -> Color.White.copy(alpha = 0.15f)
            else -> Color.White.copy(alpha = 0.12f)
        }

val emberrSoftBorderColor: Color
    @Composable get() = emberrBorderColor.copy(alpha = emberrBorderColor.alpha * 0.6f)

@Composable
fun Modifier.emberrBorder(shape: Shape, color: Color = emberrBorderColor): Modifier =
    border(width = emberrBorderWidth, color = color, shape = shape)

val SelectedCellOutlineWidth = 1.5.dp
val SelectedCellShape = RoundedCornerShape(4.dp)

@Composable
fun wholePixelWidth(width: Dp): Dp = with(LocalDensity.current) { width.roundToPx().coerceAtLeast(1).toDp() }

fun DrawScope.wholePixelLineWidth(width: Dp): Float = width.toPx().roundToInt().coerceAtLeast(1).toFloat()

fun DrawScope.drawEdgesInside(
    color: Color,
    lineWidth: Float,
    left: Boolean = false,
    right: Boolean = false,
    bottom: Boolean = false
) {
    if (left) drawRect(color, Offset.Zero, Size(lineWidth, size.height))
    if (right) drawRect(color, Offset(size.width - lineWidth, 0f), Size(lineWidth, size.height))
    if (bottom) drawRect(color, Offset(0f, size.height - lineWidth), Size(size.width, lineWidth))
}

fun DrawScope.drawTopAndSidesOutside(color: Color, lineWidth: Float) {
    drawRect(color, Offset(-lineWidth, -lineWidth), Size(size.width + lineWidth * 2, lineWidth))
    drawRect(color, Offset(-lineWidth, 0f), Size(lineWidth, size.height))
    drawRect(color, Offset(size.width, 0f), Size(lineWidth, size.height))
}

@Composable
fun Color.orHighContrastLine(): Color =
    if (isHighContrastTheme) MaterialTheme.colorScheme.outlineVariant else this

val highContrastBorderStroke: BorderStroke?
    @Composable get() = if (isHighContrastTheme) BorderStroke(emberrBorderWidth, emberrBorderColor) else null

@Composable
fun Modifier.highContrastBorder(shape: Shape): Modifier =
    if (isHighContrastTheme) emberrBorder(shape) else this

@Composable
fun Modifier.highContrastSegmentBorder(cornerRadius: Dp, isFirst: Boolean, isLast: Boolean): Modifier {
    if (!isHighContrastTheme) return this
    val borderColor = emberrBorderColor
    val borderWidth = emberrBorderWidth
    return drawWithContent {
        drawContent()
        val strokePx = borderWidth.toPx()
        val outlineRadiusPx = (cornerRadius.toPx() - strokePx / 2).coerceAtLeast(0f)
        val overhangPx = cornerRadius.toPx() + strokePx
        val outlineTop = if (isFirst) strokePx / 2 else -overhangPx
        val outlineBottom = if (isLast) size.height - strokePx / 2 else size.height + overhangPx
        clipRect {
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(strokePx / 2, outlineTop),
                size = Size(size.width - strokePx, outlineBottom - outlineTop),
                cornerRadius = CornerRadius(outlineRadiusPx),
                style = Stroke(width = strokePx)
            )
        }
    }
}
