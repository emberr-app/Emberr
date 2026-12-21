// Draws the notes tree's guide lines behind a row, shared by the phone home tree and the desktop sidebar.
package com.emberr.presentation.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val TREE_GUIDE_WIDTH   = 1.5.dp
private val TREE_GUIDE_END_GAP = 3.dp
private val TREE_GUIDE_CORNER  = 6.dp

/** Where one screen's tree rows put their guide lines: the indent per level, the first line's column, and where row content starts at level 0. */
class TreeGuideLineSizes(
    val indentStep: Dp,
    val guideColumnStart: Dp,
    val rowContentStart: Dp
)

/** Draws a tree row's lines: ancestor lines, the elbow into the row, and the stretch up across any gap to the row it hangs from. */
fun DrawScope.drawTreeGuideLines(
    level: Int,
    guideLines: TreeGuideLines,
    gapAbove: Float,
    sizes: TreeGuideLineSizes,
    color: Color
) {
    if (level == 0) return

    val indentStep = sizes.indentStep.toPx()
    val guideColumnStart = sizes.guideColumnStart.toPx()
    val lineWidth = TREE_GUIDE_WIDTH.toPx()

    /** Draws one vertical line in the given column between two heights of the row. */
    fun drawVerticalLine(depth: Int, startY: Float, endY: Float) {
        val x = depth * indentStep + guideColumnStart
        drawLine(
            color = color,
            start = Offset(x, startY),
            end = Offset(x, endY),
            strokeWidth = lineWidth,
            cap = StrokeCap.Round
        )
    }

    val elbowDepth = level - 1
    guideLines.ancestorVerticalLines.forEachIndexed { depth, isVisible ->
        if (isVisible) drawVerticalLine(depth, startY = -gapAbove, endY = size.height)
    }
    if (gapAbove > 0f) drawVerticalLine(elbowDepth, startY = -gapAbove, endY = 0f)
    if (!guideLines.isLastChildOfParent) drawVerticalLine(elbowDepth, startY = 0f, endY = size.height)

    val elbowX = elbowDepth * indentStep + guideColumnStart
    val middleY = size.height / 2f
    val rowBackgroundStartX = level * indentStep + sizes.rowContentStart.toPx() - TREE_GUIDE_END_GAP.toPx()
    val cornerRadius = minOf(TREE_GUIDE_CORNER.toPx(), middleY, rowBackgroundStartX - elbowX)

    val elbowStartY = if (guideLines.isLastChildOfParent) 0f else middleY - cornerRadius
    val elbow = Path().apply {
        moveTo(elbowX, elbowStartY)
        lineTo(elbowX, middleY - cornerRadius)
        quadraticTo(elbowX, middleY, elbowX + cornerRadius, middleY)
        lineTo(rowBackgroundStartX, middleY)
    }
    drawPath(path = elbow, color = color, style = Stroke(width = lineWidth, cap = StrokeCap.Round))
}
