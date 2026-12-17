// Draws a row of columns side by side on desktop, with resize dividers that sit behind the blocks' + and drag buttons.
package com.emberr.presentation.shared.editor.columns

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.editor.ColumnRowItem
import com.emberr.presentation.shared.editor.DrawnColumn
import com.emberr.presentation.shared.editor.ShownBlock
import com.emberr.presentation.shared.editor.SingleBlockItem
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import com.emberr.presentation.shared.editor.move.BlockDragState
import com.emberr.presentation.shared.editor.move.dragHandleIconColor
import kotlin.math.roundToInt

private val ColumnOverlap = 16.dp
private val DividerLineThickness = 2.dp
private val DividerStripStartBeforeRightColumn = 12.dp
private val DividerStripEndInsideRightColumn = 28.dp
private val DividerStripWidth = DividerStripStartBeforeRightColumn + DividerStripEndInsideRightColumn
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
    val density = LocalDensity.current
    val savedColumns = item.row.columns
    val liveWidthShares = remember(savedColumns.map { it.widthShare }) { mutableStateMapOf<String, Float>() }
    val weights = if (liveWidthShares.isEmpty()) {
        item.columns.map { it.weight }
    } else {
        weightsOfWidthShares(savedColumns.map { liveWidthShares[it.id] ?: it.widthShare })
    }
    var rowWidthPx by remember { mutableIntStateOf(0) }
    val dividerPointer = remember { ColumnDividerPointer() }
    val rowWidthInDp = with(density) { rowWidthPx.toDp() }
    val widthOfAllColumnsInDp = widthOfAllColumns(rowWidthInDp.value, ColumnOverlap.value, savedColumns.size)
    val columnEdgesInDp = columnEdges(weights, rowWidthInDp.value, ColumnOverlap.value)
    val stripLeftEdgesInDp = columnEdgesInDp.drop(1).map { it.start.dp - DividerStripStartBeforeRightColumn }

    /** Finds the divider strip under a point in the row, even where a shown + or drag button covers it. */
    fun stripIndexAt(pointInRow: Offset): Int? {
        val xInDp = with(density) { pointInRow.x.toDp() }
        val stripIndex = stripLeftEdgesInDp.indexOfFirst { stripLeft -> xInDp in stripLeft..(stripLeft + DividerStripWidth) }
        return if (stripIndex == -1) null else stripIndex
    }

    /** Tells whether a point in the row is on a shown + or drag button, which sits in front of the strips. */
    fun isAddOrMoveButtonAt(pointInRow: Offset): Boolean {
        val coordinates = dividerPointer.rowCoordinates
        if (coordinates == null || !coordinates.isAttached) return false
        return dragState.layoutRegistry.isOnAddOrMoveButton(coordinates.localToWindow(pointInRow))
    }

    /** Records which divider's strip is under the pointer, null once it leaves, and whether a + or drag button covers that spot. */
    fun updateHoveredDivider(pointInRow: Offset?) {
        val dividerIndex = if (pointInRow == null) null else stripIndexAt(pointInRow)
        dividerPointer.hoveredDividerIndex = dividerIndex
        dividerPointer.isOnAddOrMoveButton = pointInRow != null && dividerIndex != null && isAddOrMoveButtonAt(pointInRow)
    }

    /** Gives the divider a press would drag: the hovered one, unless a + or drag button covers it. */
    fun dividerToDrag(): Int? = if (dividerPointer.isOnAddOrMoveButton) null else dividerPointer.hoveredDividerIndex

    /** Resizes the two columns beside a divider to follow the pointer's drag distance. */
    fun resizeColumnsBeside(dividerIndex: Int, dragDistancePx: Float) {
        if (dividerIndex >= savedColumns.lastIndex) return
        val savedShares = savedColumns.map { it.widthShare }
        val savedWeights = weightsOfWidthShares(savedShares)
        val dragDistanceInDp = with(density) { dragDistancePx.toDp().value }
        val leftWeightWanted = (savedWeights[dividerIndex] * widthOfAllColumnsInDp + dragDistanceInDp) / widthOfAllColumnsInDp
        val resized = widthSharesAfterResize(savedShares, dividerIndex, leftWeightWanted)
        liveWidthShares.clear()
        liveWidthShares[savedColumns[dividerIndex].id] = resized.leftShare
        liveWidthShares[savedColumns[dividerIndex + 1].id] = resized.rightShare
    }

    val showsResizeCursor = dividerToDrag() != null || dividerPointer.draggedDividerIndex != null
    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidthPx = it.width }
            .onGloballyPositioned { dividerPointer.rowCoordinates = it }
            .watchesColumnDividers(
                pointer = dividerPointer,
                onPointerMoved = { pointInRow -> updateHoveredDivider(pointInRow) },
                dividerToDrag = { dividerToDrag() },
                onDividerDragged = { dividerIndex, dragDistancePx -> resizeColumnsBeside(dividerIndex, dragDistancePx) },
                onDividerReleased = { if (liveWidthShares.isNotEmpty()) onWidthSharesChosen(liveWidthShares.toMap()) }
            )
            .desktopPointerCursor(
                cursor = if (showsResizeCursor) DesktopCursor.RESIZE_HORIZONTAL else DesktopCursor.DEFAULT,
                overrideDescendants = showsResizeCursor
            )
    ) {
        if (rowWidthPx > 0) {
            Box(modifier = Modifier.matchParentSize()) {
                stripLeftEdgesInDp.forEachIndexed { dividerIndex, stripLeftEdge ->
                    val leftColumnId = savedColumns[dividerIndex].id
                    key(leftColumnId) {
                        ColumnDividerStrip(
                            leftColumnId = leftColumnId,
                            dragState = dragState,
                            isLineShown = dividerPointer.hoveredDividerIndex == dividerIndex || dividerPointer.draggedDividerIndex == dividerIndex,
                            modifier = Modifier.offset(x = stripLeftEdge)
                        )
                    }
                }
            }
        }
        OverlappingColumns(weights = weights, modifier = Modifier.fillMaxWidth()) {
            item.columns.forEach { column ->
                key(column.id) {
                    DrawnColumnContent(column = column, innerRowView = innerRowView, shownBlockView = shownBlockView)
                }
            }
        }
    }
}

/** Draws one column's blocks and inner rows, top to bottom. */
@Composable
private fun DrawnColumnContent(
    column: DrawnColumn,
    innerRowView: @Composable (ColumnRowItem) -> Unit,
    shownBlockView: @Composable (ShownBlock) -> Unit
) {
    Column {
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

/** Places the columns side by side, each later column reaching ColumnOverlap into the empty end room of the column on its left. */
@Composable
private fun OverlappingColumns(weights: List<Float>, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val edges = columnEdges(weights, constraints.maxWidth.toFloat(), ColumnOverlap.toPx())
        val placeables = measurables.mapIndexed { columnIndex, measurable ->
            val edge = edges[columnIndex]
            measurable.measure(Constraints.fixedWidth(edge.endInclusive.roundToInt() - edge.start.roundToInt()))
        }
        val tallestColumnHeight = placeables.maxOfOrNull { it.height } ?: 0
        layout(constraints.maxWidth, tallestColumnHeight.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            placeables.forEachIndexed { columnIndex, placeable ->
                placeable.place(x = edges[columnIndex].start.roundToInt(), y = 0)
            }
        }
    }
}

/** Draws a divider's line behind the blocks and remembers its strip so text selection doesn't start there. */
@Composable
private fun ColumnDividerStrip(
    leftColumnId: String,
    dragState: BlockDragState,
    isLineShown: Boolean,
    modifier: Modifier = Modifier
) {
    val lineAlpha by animateFloatAsState(
        targetValue = if (isLineShown) 1f else 0f,
        animationSpec = tween(DividerLineFadeMillis)
    )
    val lineColor = dragHandleIconColor()
    // Forgets the strip's place when the divider leaves the screen.
    DisposableEffect(dragState, leftColumnId) {
        onDispose { dragState.layoutRegistry.forgetColumnDivider(leftColumnId) }
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(DividerStripWidth)
            .onGloballyPositioned { dragState.layoutRegistry.rememberColumnDivider(leftColumnId, it) }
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

/** Gives the width the columns share once each later column reaches overlap into the one on its left. */
private fun widthOfAllColumns(rowWidth: Float, overlap: Float, columnCount: Int): Float =
    rowWidth + overlap * (columnCount - 1)

/** Gives each column's left and right edge, in whatever unit rowWidth and overlap use, every later column starting overlap before the previous one ends. */
private fun columnEdges(weights: List<Float>, rowWidth: Float, overlap: Float): List<ClosedFloatingPointRange<Float>> {
    val sharedWidth = widthOfAllColumns(rowWidth, overlap, weights.size)
    var weightBefore = 0f
    return weights.mapIndexed { columnIndex, weight ->
        val leftEdge = weightBefore * sharedWidth - overlap * columnIndex
        weightBefore += weight
        leftEdge..(weightBefore * sharedWidth - overlap * columnIndex)
    }
}
