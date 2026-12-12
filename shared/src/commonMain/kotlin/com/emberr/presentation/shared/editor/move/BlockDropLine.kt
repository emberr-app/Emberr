package com.emberr.presentation.shared.editor.move

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.emberr.presentation.shared.editor.DesktopExtraBlockPadding

internal val BlockIndentStep = 28.dp
internal val BlockTextInsetAtNoIndent = 16.dp + DesktopExtraBlockPadding
private val DropLineThickness = 2.dp

sealed interface BlockDropLinePlace {
    data class AcrossNote(val y: Float) : BlockDropLinePlace
    data class AcrossColumn(val y: Float, val columnLeft: Float, val columnRight: Float) : BlockDropLinePlace
    data class AlongBlockSide(val x: Float, val top: Float, val bottom: Float) : BlockDropLinePlace
}

@Composable
fun BlockDropLine(state: BlockDragState, contentMaxWidth: Dp, extraBlockSidePadding: Dp) {
    val lineColor = MaterialTheme.colorScheme.primary
    Canvas(modifier = Modifier.fillMaxSize()) {
        val spot = state.dropSpot ?: return@Canvas
        val indentWidth = BlockTextInsetAtNoIndent.toPx() + spot.indentationLevel * BlockIndentStep.toPx()
        when (val line = spot.line) {
            null -> Unit
            is BlockDropLinePlace.AcrossNote -> {
                val contentWidth = if (contentMaxWidth.isSpecified) minOf(size.width, contentMaxWidth.toPx()) else size.width
                val contentStart = (size.width - contentWidth) / 2 + extraBlockSidePadding.toPx()
                val contentEnd = (size.width + contentWidth) / 2 - extraBlockSidePadding.toPx()
                drawHorizontalDropLine(lineColor, line.y, start = contentStart + indentWidth, end = contentEnd - BlockTextInsetAtNoIndent.toPx())
            }
            is BlockDropLinePlace.AcrossColumn -> drawHorizontalDropLine(
                lineColor,
                line.y,
                start = line.columnLeft + indentWidth,
                end = line.columnRight - BlockTextInsetAtNoIndent.toPx()
            )
            is BlockDropLinePlace.AlongBlockSide -> drawDropLine(lineColor, Offset(line.x, line.top), Offset(line.x, line.bottom))
        }
    }
}

private fun DrawScope.drawHorizontalDropLine(color: Color, y: Float, start: Float, end: Float) {
    if (end <= start) return
    drawDropLine(color, Offset(start, y), Offset(end, y))
}

private fun DrawScope.drawDropLine(color: Color, start: Offset, end: Offset) {
    drawLine(color = color, start = start, end = end, strokeWidth = DropLineThickness.toPx(), cap = StrokeCap.Round)
}
