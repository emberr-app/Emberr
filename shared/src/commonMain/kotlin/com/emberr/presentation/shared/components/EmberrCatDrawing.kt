package com.emberr.presentation.shared.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.emberr.ui.theme.LocalAppIsDark
import kotlin.math.abs
import kotlin.math.sin

private const val BLINK_INTERVAL_SECONDS = 3.7f
private const val BLINK_DURATION_SECONDS = 0.16f
private const val CAT_BOX_SIZE = 100f
private const val CAT_OUTLINE_WIDTH = 6f
private const val CLOAK_RISE_STRENGTH = 1.8f
private const val CLOAK_SWAY_STRENGTH = 1.0f
private const val CLOAK_SPEED = 2.4f
private const val CLOAK_TOP_Y = 68f
private const val CLOAK_HEIGHT = 22f
private const val EYE_RADIUS_X = 6.2f
private const val EYE_RADIUS_Y = 9f

private val LeftEarPivot = Offset(33f, 40f)
private val RightEarPivot = Offset(67f, 40f)
private val LeftEyeCenter = Offset(38f, 53f)
private val RightEyeCenter = Offset(62f, 53f)

private val CloakPoints = listOf(
    Offset(33f, 68f), Offset(28f, 78f), Offset(22f, 90f), Offset(32f, 85f),
    Offset(40f, 95f), Offset(50f, 87f), Offset(58f, 96f), Offset(66f, 86f),
    Offset(78f, 91f), Offset(72f, 78f), Offset(67f, 68f)
)

private val CatHeadPath: Path = PathParser()
    .parsePathString("M17,52C17,36 30,28 50,28C70,28 83,36 83,52C83,66 70,74 50,74C30,74 17,66 17,52Z")
    .toPath()

private val CatLeftEarPath: Path = PathParser()
    .parsePathString("M21,48L20,14Q21,8 27,11L47,30Z")
    .toPath()

private val CatRightEarPath: Path = PathParser()
    .parsePathString("M79,48L80,14Q79,8 73,11L53,30Z")
    .toPath()

internal class EmberrCatColors(
    val face: Color,
    val outline: Color,
    val eyes: Color,
    val cloak: Color
)

@Composable
internal fun emberrCatColors(
    background: Color = MaterialTheme.colorScheme.background,
    foreground: Color = MaterialTheme.colorScheme.onBackground
): EmberrCatColors {
    val cloak = MaterialTheme.colorScheme.outline
    return if (LocalAppIsDark.current) {
        EmberrCatColors(face = foreground, outline = foreground, eyes = background, cloak = cloak)
    } else {
        EmberrCatColors(face = background, outline = foreground, eyes = foreground, cloak = cloak)
    }
}

internal fun Path.traceEmberrCatCloak(phase: Float) {
    reset()
    val points = CloakPoints.map { point ->
        val weight = ((point.y - CLOAK_TOP_Y) / CLOAK_HEIGHT).coerceIn(0f, 1f)
        val rise = CLOAK_RISE_STRENGTH * weight * sin(phase * CLOAK_SPEED + point.x * 0.16f)
        val sway = CLOAK_SWAY_STRENGTH * weight * sin(phase * CLOAK_SPEED * 0.8f + point.x * 0.16f + 1.3f)
        Offset(point.x + sway, point.y + rise)
    }
    moveTo(points.first().x, points.first().y)
    for (index in 0 until points.lastIndex) {
        val before = points[(index - 1).coerceAtLeast(0)]
        val start = points[index]
        val end = points[index + 1]
        val after = points[(index + 2).coerceAtMost(points.lastIndex)]
        val firstControl = start + (end - before) / 6f
        val secondControl = end - (after - start) / 6f
        cubicTo(firstControl.x, firstControl.y, secondControl.x, secondControl.y, end.x, end.y)
    }
    close()
}

internal fun DrawScope.drawEmberrCat(
    cloakPath: Path,
    phase: Float,
    topLeft: Offset,
    catSize: Float,
    colors: EmberrCatColors,
    leftEarDegrees: Float = 0f,
    rightEarDegrees: Float = 0f,
    eyeScale: Float = 1f,
    drawExtras: DrawScope.() -> Unit = {}
) {
    val unitScale = catSize / CAT_BOX_SIZE
    withTransform({
        translate(left = topLeft.x, top = topLeft.y)
        scale(scaleX = unitScale, scaleY = unitScale, pivot = Offset.Zero)
    }) {
        drawPath(path = cloakPath, color = colors.cloak)

        val outlineStyle = Stroke(width = CAT_OUTLINE_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(path = CatHeadPath, color = colors.outline, style = outlineStyle)
        rotate(degrees = leftEarDegrees, pivot = LeftEarPivot) {
            drawPath(path = CatLeftEarPath, color = colors.outline, style = outlineStyle)
        }
        rotate(degrees = rightEarDegrees, pivot = RightEarPivot) {
            drawPath(path = CatRightEarPath, color = colors.outline, style = outlineStyle)
        }

        drawPath(path = CatHeadPath, color = colors.face)
        rotate(degrees = leftEarDegrees, pivot = LeftEarPivot) {
            drawPath(path = CatLeftEarPath, color = colors.face)
        }
        rotate(degrees = rightEarDegrees, pivot = RightEarPivot) {
            drawPath(path = CatRightEarPath, color = colors.face)
        }

        val eyeWidth = EYE_RADIUS_X * 2f * eyeScale
        val eyeHeight = EYE_RADIUS_Y * 2f * eyeScale * blinkOpenness(phase)
        for (eyeCenter in listOf(LeftEyeCenter, RightEyeCenter)) {
            drawOval(
                color = colors.eyes,
                topLeft = Offset(eyeCenter.x - eyeWidth / 2f, eyeCenter.y - eyeHeight / 2f),
                size = Size(eyeWidth, eyeHeight)
            )
        }

        drawExtras()
    }
}

internal fun blinkOpenness(phase: Float): Float {
    val timeInBlinkCycle = phase % BLINK_INTERVAL_SECONDS
    if (timeInBlinkCycle > BLINK_DURATION_SECONDS) return 1f
    val halfBlink = BLINK_DURATION_SECONDS / 2f
    return (abs(timeInBlinkCycle - halfBlink) / halfBlink).coerceAtLeast(0.12f)
}
