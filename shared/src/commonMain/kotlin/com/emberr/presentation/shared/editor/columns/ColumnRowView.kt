// Draws a row of columns side by side on desktop, with draggable dividers to resize them.
package com.emberr.presentation.shared.editor.columns

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.layout.WidthResizeHandle
import com.emberr.presentation.shared.editor.ColumnRowItem
import com.emberr.presentation.shared.editor.ShownBlock
import com.emberr.presentation.shared.editor.SingleBlockItem
import com.emberr.presentation.shared.editor.move.BlockDragState
import com.emberr.presentation.shared.editor.move.VisibleGutterButtonsWidth
import com.emberr.presentation.shared.editor.move.dragHandleIconColor
import kotlin.math.roundToInt

private val GapBetweenColumns = 8.dp
private val DividerLineThickness = 2.dp
private val DividerHoverWidth = 16.dp
private val DividerCenterLeftOfGap = (VisibleGutterButtonsWidth - GapBetweenColumns) / 2
private const val DividerLineFadeMillis = 150

/** Draws the row's columns side by side; each column draws its blocks with shownBlockView and its inner rows with innerRowView. */
@Composable
fun ColumnRowView(
    item: ColumnRowItem,
    dragState: BlockDragState,
    onWidthSharesChosen: (widthSharesByColumnId: Map<String, Float>) -> Unit,
    modifier: Modifier = Modifier,
    innerRowView: @Composable (ColumnRowItem) -> Unit,
    shownBlockView: @Composable (ShownBlock) -> Unit
) {
    val savedColumns = item.row.columns
    val liveWidthShares = remember(savedColumns.map { it.widthShare }) { mutableStateMapOf<String, Float>() }
    val weights = if (liveWidthShares.isEmpty()) {
        item.columns.map { it.weight }
    } else {
        weightsOfWidthShares(savedColumns.map { liveWidthShares[it.id] ?: it.widthShare })
    }
    var rowWidthPx by remember { mutableIntStateOf(0) }
    val widthOfAllColumnsInDp = with(LocalDensity.current) {
        (rowWidthPx.toDp() - GapBetweenColumns * (savedColumns.size - 1)).value
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().onSizeChanged { rowWidthPx = it.width },
            horizontalArrangement = Arrangement.spacedBy(GapBetweenColumns)
        ) {
            item.columns.forEachIndexed { columnIndex, column ->
                key(column.id) {
                    Column(modifier = Modifier.weight(weights[columnIndex])) {
                        column.items.forEach { columnItem ->
                            key(columnItem.key) {
                                when (columnItem) {
                                    is SingleBlockItem -> shownBlockView(columnItem.shownBlock)
                                    is ColumnRowItem -> innerRowView(columnItem)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (widthOfAllColumnsInDp > 0f) {
            val leftEdgesOfGaps = leftEdgesOfGapsInDp(weights, widthOfAllColumnsInDp)
            Box(modifier = Modifier.matchParentSize()) {
                leftEdgesOfGaps.forEachIndexed { columnIndex, leftEdgeOfGap ->
                    val leftColumnId = savedColumns[columnIndex].id
                    key(leftColumnId) {
                        ColumnResizeDivider(
                            leftColumnId = leftColumnId,
                            dragState = dragState,
                            leftColumnWidthInDp = (weights[columnIndex] * widthOfAllColumnsInDp).roundToInt(),
                            leftColumnWidthRangeInDp = 0..widthOfAllColumnsInDp.roundToInt(),
                            onWidthDragged = { leftColumnWidth ->
                                val leftWeightWanted = leftColumnWidth / widthOfAllColumnsInDp
                                val resized = widthSharesAfterResize(savedColumns.map { it.widthShare }, columnIndex, leftWeightWanted)
                                liveWidthShares.clear()
                                liveWidthShares[leftColumnId] = resized.leftShare
                                liveWidthShares[savedColumns[columnIndex + 1].id] = resized.rightShare
                            },
                            onWidthChosen = {
                                if (liveWidthShares.isNotEmpty()) onWidthSharesChosen(liveWidthShares.toMap())
                            },
                            modifier = Modifier.offset(x = leftEdgeOfGap.dp - DividerCenterLeftOfGap - DividerHoverWidth / 2)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnResizeDivider(
    leftColumnId: String,
    dragState: BlockDragState,
    leftColumnWidthInDp: Int,
    leftColumnWidthRangeInDp: IntRange,
    onWidthDragged: (Int) -> Unit,
    onWidthChosen: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()
    val lineAlpha by animateFloatAsState(
        targetValue = if (isHovered || isDragged) 1f else 0f,
        animationSpec = tween(DividerLineFadeMillis)
    )
    val lineColor = dragHandleIconColor()
    DisposableEffect(dragState, leftColumnId) {
        onDispose { dragState.layoutRegistry.forgetHandle(leftColumnId) }
    }
    WidthResizeHandle(
        widthInDp = leftColumnWidthInDp,
        widthRangeInDp = leftColumnWidthRangeInDp,
        onWidthDragged = onWidthDragged,
        onWidthChosen = onWidthChosen,
        interactionSource = interactionSource,
        modifier = modifier
            .width(DividerHoverWidth)
            .hoverable(interactionSource)
            .onGloballyPositioned { dragState.layoutRegistry.rememberHandle(leftColumnId, it) }
            .drawBehind {
                if (lineAlpha == 0f) return@drawBehind
                val lineX = size.width / 2
                drawLine(
                    color = lineColor,
                    start = Offset(lineX, 0f),
                    end = Offset(lineX, size.height),
                    strokeWidth = DividerLineThickness.toPx(),
                    alpha = lineAlpha
                )
            }
    )
}

private fun leftEdgesOfGapsInDp(weights: List<Float>, widthOfAllColumnsInDp: Float): List<Float> =
    (0 until weights.lastIndex).map { gapIndex ->
        weights.take(gapIndex + 1).sum() * widthOfAllColumnsInDp + GapBetweenColumns.value * gapIndex
    }
