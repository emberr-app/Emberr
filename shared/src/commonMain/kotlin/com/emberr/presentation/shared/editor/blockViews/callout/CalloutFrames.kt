// Works out and draws the rounded boxes behind callouts, and the padding inside them.
package com.emberr.presentation.shared.editor.blockViews.callout

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.NoteBlock
import com.emberr.presentation.shared.editor.DesktopExtraBlockPadding

/** One callout box drawn behind a row. */
data class CalloutFrame(
    val calloutBlockId: String,
    val calloutType: CalloutType,
    val displayedIndentationLevel: Int,
    val nestingDepth: Int,
    val isFirstRow: Boolean,
    val isLastRow: Boolean
)

private val CalloutFrameSideInset = 20.dp
private val CalloutFrameIndentStep = 28.dp
private val CalloutFrameCornerRadius = 12.dp
private val CalloutFrameEndGap = 4.dp
private val CalloutContentSidePadding = 16.dp
private val CalloutContentEdgePadding = 14.dp
private val CalloutHeaderToBodyGap = 10.dp
private val NestedCalloutEdgeGap = 14.dp
private val BlockButtonsGapBeforeCalloutFrame = 4.dp
private val CalloutFrameSideInsetOnThisPlatform = CalloutFrameSideInset + DesktopExtraBlockPadding

/** Lists the callout boxes behind each row, outermost first. */
fun calloutFramesByRow(blocks: List<NoteBlock>): List<List<CalloutFrame>> {
    val framesByRow = List(blocks.size) { mutableListOf<CalloutFrame>() }
    blocks.forEachIndexed { firstRow, block ->
        if (block !is CalloutBlock) return@forEachIndexed
        var lastRow = firstRow
        while (lastRow + 1 < blocks.size && blocks[lastRow + 1].indentationLevel > block.indentationLevel) lastRow++
        val enclosingCalloutCount = framesByRow[firstRow].size
        for (row in firstRow..lastRow) {
            framesByRow[row] += CalloutFrame(
                calloutBlockId = block.id,
                calloutType = block.calloutType,
                displayedIndentationLevel = block.indentationLevel - enclosingCalloutCount,
                nestingDepth = enclosingCalloutCount,
                isFirstRow = row == firstRow,
                isLastRow = row == lastRow
            )
        }
    }
    return framesByRow
}

/** Takes one indent step off the block for every callout it sits inside, except the callout's own header row. */
fun displayedIndentationLevelOf(block: NoteBlock, frames: List<CalloutFrame>): Int =
    block.indentationLevel - frames.count { !it.isFirstRow }

/** Draws the rounded boxes behind a row, setting each inner box's edge in from outer boxes that start or end on the same row. */
fun Modifier.drawCalloutFrames(frames: List<CalloutFrame>, surfaceColor: Color): Modifier {
    if (frames.isEmpty()) return this
    val sideInset = CalloutFrameSideInsetOnThisPlatform
    return drawBehind {
        frames.forEachIndexed { index, frame ->
            val outerFrames = frames.take(index)
            val nestingInset = CalloutContentSidePadding * frame.nestingDepth
            val left = (sideInset + CalloutFrameIndentStep * frame.displayedIndentationLevel + nestingInset).toPx()
            val right = size.width - (sideInset + nestingInset).toPx()
            val topInset = CalloutFrameEndGap + NestedCalloutEdgeGap * outerFrames.count { it.isFirstRow }
            val bottomInset = CalloutFrameEndGap + NestedCalloutEdgeGap * outerFrames.count { it.isLastRow }
            val top = if (frame.isFirstRow) topInset.toPx() else 0f
            val bottom = if (frame.isLastRow) size.height - bottomInset.toPx() else size.height
            if (right <= left || bottom <= top) return@forEachIndexed
            val topCorner = if (frame.isFirstRow) CornerRadius(CalloutFrameCornerRadius.toPx()) else CornerRadius.Zero
            val bottomCorner = if (frame.isLastRow) CornerRadius(CalloutFrameCornerRadius.toPx()) else CornerRadius.Zero
            val framePath = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = left,
                        top = top,
                        right = right,
                        bottom = bottom,
                        topLeftCornerRadius = topCorner,
                        topRightCornerRadius = topCorner,
                        bottomRightCornerRadius = bottomCorner,
                        bottomLeftCornerRadius = bottomCorner
                    )
                )
            }
            drawPath(framePath, frame.calloutType.backgroundColor(surfaceColor))
        }
    }
}

/** Places the drag handle and buttons just outside the outermost box. */
fun blockButtonsContentStartOutsideCallout(frames: List<CalloutFrame>): Dp? {
    val outermostFrame = frames.firstOrNull() ?: return null
    val outermostFrameStart = CalloutFrameSideInsetOnThisPlatform + CalloutFrameIndentStep * outermostFrame.displayedIndentationLevel
    return outermostFrameStart - BlockButtonsGapBeforeCalloutFrame - CalloutContentSidePadding * frames.size
}

/** Pads a row so its content sits inside its boxes, with a gap under a callout's header and between box edges on the same row. */
fun Modifier.calloutContentPadding(frames: List<CalloutFrame>): Modifier {
    if (frames.isEmpty()) return this
    val isHeaderAboveABody = frames.any { it.isFirstRow && !it.isLastRow }
    val framesStartingHere = frames.count { it.isFirstRow }
    val framesEndingHere = frames.count { it.isLastRow }
    return padding(
        start = CalloutContentSidePadding * frames.size,
        end = CalloutContentSidePadding * frames.size,
        top = if (framesStartingHere > 0) edgePaddingFor(framesStartingHere) else 0.dp,
        bottom = when {
            framesEndingHere > 0 -> edgePaddingFor(framesEndingHere)
            isHeaderAboveABody -> CalloutHeaderToBodyGap
            else -> 0.dp
        }
    )
}

/** Gives the room between a row's content and the edge of the outermost of the boxes that start or end on it. */
private fun edgePaddingFor(framesWithAnEdgeHere: Int): Dp =
    CalloutContentEdgePadding + NestedCalloutEdgeGap * (framesWithAnEdgeHere - 1)
