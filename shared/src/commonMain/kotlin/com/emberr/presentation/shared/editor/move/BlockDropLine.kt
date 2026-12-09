package com.emberr.presentation.shared.editor.move

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.emberr.domain.util.system.isDesktopPlatform

internal val BlockIndentStep = 28.dp
internal val BlockTextInsetAtNoIndent = 16.dp + if (isDesktopPlatform) 16.dp else 0.dp
private val DropLineThickness = 2.dp

@Composable
fun BlockDropLine(state: BlockDragState, contentMaxWidth: Dp, extraBlockSidePadding: Dp) {
    val lineColor = MaterialTheme.colorScheme.primary
    Canvas(modifier = Modifier.fillMaxSize()) {
        val spot = state.dropSpot ?: return@Canvas
        val lineY = spot.lineYInList ?: return@Canvas
        val contentWidth = if (contentMaxWidth.isSpecified) minOf(size.width, contentMaxWidth.toPx()) else size.width
        val contentStart = (size.width - contentWidth) / 2 + extraBlockSidePadding.toPx()
        val contentEnd = (size.width + contentWidth) / 2 - extraBlockSidePadding.toPx()
        val lineStart = contentStart + BlockTextInsetAtNoIndent.toPx() + spot.indentationLevel * BlockIndentStep.toPx()
        val lineEnd = contentEnd - BlockTextInsetAtNoIndent.toPx()
        if (lineEnd <= lineStart) return@Canvas
        drawLine(
            color = lineColor,
            start = Offset(lineStart, lineY),
            end = Offset(lineEnd, lineY),
            strokeWidth = DropLineThickness.toPx(),
            cap = StrokeCap.Round
        )
    }
}
