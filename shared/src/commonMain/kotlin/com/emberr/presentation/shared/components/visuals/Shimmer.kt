package com.emberr.presentation.shared.components.visuals

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

private const val SHIMMER_WAVE_MILLIS = 1300
private const val SHIMMER_DELAY_PER_ITEM = 0.08f

internal class ShimmerColors(val base: Color, val highlight: Color)

internal fun shimmerColorsOf(background: Color, textColor: Color): ShimmerColors =
    ShimmerColors(base = background, highlight = lerp(background, textColor, 0.14f))

@Composable
internal fun rememberShimmerProgress(): State<Float> =
    rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = SHIMMER_WAVE_MILLIS, easing = LinearEasing))
    )

internal fun Modifier.shimmer(progress: State<Float>, colors: ShimmerColors, itemIndex: Int = 0): Modifier =
    drawBehind {
        val bandWidth = size.width.coerceAtLeast(size.height)
        val itemProgress = (progress.value - itemIndex * SHIMMER_DELAY_PER_ITEM).mod(1f)
        val bandCenter = -bandWidth + itemProgress * (size.width + bandWidth * 2)
        drawRect(
            Brush.linearGradient(
                colors = listOf(colors.base, colors.highlight, colors.base),
                start = Offset(bandCenter - bandWidth / 2, 0f),
                end = Offset(bandCenter + bandWidth / 2, size.height / 3)
            )
        )
    }
