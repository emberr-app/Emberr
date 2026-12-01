package com.emberr.presentation.shared.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser

private const val LOGO_BOX_LEFT = 12f
private const val LOGO_BOX_TOP = 12f
private const val LOGO_BOX_SIZE = 216f
private const val LOGO_OUTLINE_WIDTH = 6f
private const val LOGO_CIRCLE_CENTER = 120f
private const val LOGO_CIRCLE_RADIUS = 100f
private const val LOGO_SHAPE_TOP = LOGO_CIRCLE_CENTER - LOGO_CIRCLE_RADIUS - LOGO_OUTLINE_WIDTH / 2f
private const val LOGO_TOP_INSET_FRACTION = (LOGO_SHAPE_TOP - LOGO_BOX_TOP) / LOGO_BOX_SIZE

private val LogoTopHalfPath: Path = PathParser()
    .parsePathString("M20.72,132A100,100 0 1,1 219.28,132Z M64,105C76,52 164,52 176,105Z")
    .toPath()
    .apply { fillType = PathFillType.EvenOdd }

private val LogoBottomHalfPath: Path = PathParser()
    .parsePathString("M24,148L88,148Q160,148 190.7,190.7A100,100 0 0,1 24,148Z")
    .toPath()

private val LogoPaths = listOf(LogoTopHalfPath, LogoBottomHalfPath)

private val LogoOutlineStyle = Stroke(width = LOGO_OUTLINE_WIDTH, join = StrokeJoin.Round)

internal fun DrawScope.drawEmberrLogoCentered(center: Offset, logoSize: Float, color: Color) {
    drawEmberrLogo(Offset(center.x - logoSize / 2f, center.y - logoSize / 2f), logoSize, color)
}

internal fun DrawScope.drawEmberrLogoWithTopAt(top: Float, logoSize: Float, color: Color) {
    drawEmberrLogo(Offset((size.width - logoSize) / 2f, top - LOGO_TOP_INSET_FRACTION * logoSize), logoSize, color)
}

private fun DrawScope.drawEmberrLogo(
    topLeft: Offset,
    logoSize: Float,
    color: Color
) {
    val unitScale = logoSize / LOGO_BOX_SIZE
    withTransform({
        translate(left = topLeft.x, top = topLeft.y)
        scale(scaleX = unitScale, scaleY = unitScale, pivot = Offset.Zero)
        translate(left = -LOGO_BOX_LEFT, top = -LOGO_BOX_TOP)
    }) {
        for (logoPath in LogoPaths) {
            drawPath(path = logoPath, color = color)
            drawPath(path = logoPath, color = color, style = LogoOutlineStyle)
        }
    }
}
