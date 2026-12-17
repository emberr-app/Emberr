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
import com.emberr.domain.model.CalloutBoxBlock
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.NoteBlock
import com.emberr.presentation.shared.editor.DesktopExtraBlockPadding
import com.emberr.ui.theme.isShownNoteColorName
import com.emberr.ui.theme.noteHighlightColorFor

/** What fills a callout box and whether it shows an icon. */
sealed interface CalloutFrameStyle {
    /** The box of a typed callout, colored by its type. */
    data class Typed(val calloutType: CalloutType) : CalloutFrameStyle

    /** The box of a Callout 2, with its own color and icon. */
    data class Box(val icon: String?, val backgroundColorName: String?) : CalloutFrameStyle
}

/** One callout box drawn behind a row; isOnCalloutRow marks the callout block's own row. */
data class CalloutFrame(
    val calloutBlockId: String,
    val style: CalloutFrameStyle,
    val displayedIndentationLevel: Int,
    val nestingDepth: Int,
    val isFirstRow: Boolean,
    val isLastRow: Boolean,
    val isOnCalloutRow: Boolean
)

/** Which Callout 2 icon a row shows and how far from the row's left edge it sits. */
data class CalloutBoxIconPlace(val boxId: String, val icon: String, val start: Dp)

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
val CalloutBoxIconSize = 20.dp
private val CalloutBoxIconGap = 10.dp

/** How far below the top of a box's first row the drop line for "new first block inside" sits, between the box edge and the first line. */
val CalloutBoxInsideDropLineOffset = CalloutFrameEndGap + (CalloutContentEdgePadding - CalloutFrameEndGap) / 2

/** Lists the callout boxes behind each row, outermost first. */
fun calloutFramesByRow(blocks: List<NoteBlock>): List<List<CalloutFrame>> {
    val framesByRow = List(blocks.size) { mutableListOf<CalloutFrame>() }
    blocks.forEachIndexed { calloutRow, block ->
        val style = calloutFrameStyleOf(block) ?: return@forEachIndexed
        val lastRow = lastRowInside(blocks, calloutRow)
        val startRow = if (block is CalloutBoxBlock && lastRow > calloutRow) calloutRow + 1 else calloutRow
        val firstShownRow = (startRow..lastRow).first { row -> !isHiddenCalloutBoxRow(blocks, row) }
        val enclosingCalloutCount = framesByRow[calloutRow].size
        for (row in startRow..lastRow) {
            framesByRow[row] += CalloutFrame(
                calloutBlockId = block.id,
                style = style,
                displayedIndentationLevel = block.indentationLevel - enclosingCalloutCount,
                nestingDepth = enclosingCalloutCount,
                isFirstRow = row == firstShownRow,
                isLastRow = row == lastRow,
                isOnCalloutRow = row == calloutRow
            )
        }
    }
    return framesByRow
}

/** Gives the outermost Callout 2 whose top row is this row, which selecting or dragging the row stands for, or null. */
fun idOfCalloutBoxWithTopRowIn(frames: List<CalloutFrame>): String? {
    val boxWithTopRowHere = frames.firstOrNull { it.isFirstRow && !it.isOnCalloutRow && it.style is CalloutFrameStyle.Box }
    return boxWithTopRowHere?.calloutBlockId
}

/** Whether the row is a Callout 2 with blocks inside, which is not drawn because its first block sits beside its icon. */
fun isHiddenCalloutBoxRow(blocks: List<NoteBlock>, row: Int): Boolean =
    blocks[row] is CalloutBoxBlock && lastRowInside(blocks, row) > row

/** Finds the last row indented under the block at the given row, or the row itself when nothing is. */
private fun lastRowInside(blocks: List<NoteBlock>, row: Int): Int {
    val level = blocks[row].indentationLevel
    var lastRow = row
    while (lastRow + 1 < blocks.size && blocks[lastRow + 1].indentationLevel > level) lastRow++
    return lastRow
}

/** Gives the box style of a callout block, or null for blocks that draw no box. */
private fun calloutFrameStyleOf(block: NoteBlock): CalloutFrameStyle? = when (block) {
    is CalloutBlock -> CalloutFrameStyle.Typed(block.calloutType)
    is CalloutBoxBlock -> CalloutFrameStyle.Box(block.icon, block.backgroundColorName)
    else -> null
}

/** Gives the icon of a Callout 2 box, or null for typed callouts and boxes without one. */
private fun CalloutFrameStyle.boxIcon(): String? = when (this) {
    is CalloutFrameStyle.Box -> icon
    is CalloutFrameStyle.Typed -> null
}

/** Gives the room a Callout 2 icon and its gap take up at the start of every row in its box. */
private fun CalloutFrame.iconRoom(): Dp =
    if (style.boxIcon() == null) 0.dp else CalloutBoxIconSize + CalloutBoxIconGap

/** Adds up the icon room of the given boxes. */
private fun List<CalloutFrame>.totalIconRoom(): Dp = fold(0.dp) { total, frame -> total + frame.iconRoom() }

/** Takes one indent step off the block for every callout it sits inside, except on the callout's own row. */
fun displayedIndentationLevelOf(block: NoteBlock, frames: List<CalloutFrame>): Int =
    block.indentationLevel - frames.count { !it.isOnCalloutRow }

/** Gives where a box's left edge starts, after the boxes around it and their icons. */
private fun frameStartOf(frames: List<CalloutFrame>, index: Int): Dp {
    val frame = frames[index]
    val indentInset = CalloutFrameIndentStep * frame.displayedIndentationLevel
    val nestingInset = CalloutContentSidePadding * frame.nestingDepth
    val outerIconsRoom = frames.take(index).totalIconRoom()
    return CalloutFrameSideInsetOnThisPlatform + indentInset + nestingInset + outerIconsRoom
}

/** Gives a box's fill: a typed callout's own color, or a Callout 2's chosen color over the surface color by default. */
private fun CalloutFrameStyle.fillColor(surfaceColor: Color, isDarkTheme: Boolean): Color = when (this) {
    is CalloutFrameStyle.Typed -> calloutType.backgroundColor(surfaceColor)
    is CalloutFrameStyle.Box -> {
        if (isShownNoteColorName(backgroundColorName)) noteHighlightColorFor(backgroundColorName, isDarkTheme) else surfaceColor
    }
}

/** Draws the rounded boxes behind a row, setting each inner box's edge in from outer boxes that start or end on the same row. */
fun Modifier.drawCalloutFrames(frames: List<CalloutFrame>, surfaceColor: Color, isDarkTheme: Boolean): Modifier {
    if (frames.isEmpty()) return this
    val sideInset = CalloutFrameSideInsetOnThisPlatform
    return drawBehind {
        frames.forEachIndexed { index, frame ->
            val outerFrames = frames.take(index)
            val nestingInset = CalloutContentSidePadding * frame.nestingDepth
            val left = frameStartOf(frames, index).toPx()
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
            drawPath(framePath, frame.style.fillColor(surfaceColor, isDarkTheme))
        }
    }
}

/** Places the drag handle and buttons just outside the outermost box. */
fun blockButtonsContentStartOutsideCallout(frames: List<CalloutFrame>): Dp? {
    val outermostFrame = frames.firstOrNull() ?: return null
    val outermostFrameStart = CalloutFrameSideInsetOnThisPlatform + CalloutFrameIndentStep * outermostFrame.displayedIndentationLevel
    return outermostFrameStart - BlockButtonsGapBeforeCalloutFrame - CalloutContentSidePadding * frames.size - frames.totalIconRoom()
}

/** Pads a row so its content sits inside its boxes and right of their icons, with a gap under a callout's header and between box edges on the same row. */
fun Modifier.calloutContentPadding(frames: List<CalloutFrame>): Modifier {
    if (frames.isEmpty()) return this
    return padding(
        start = CalloutContentSidePadding * frames.size + frames.totalIconRoom(),
        end = CalloutContentSidePadding * frames.size,
        top = calloutContentTopPaddingOf(frames),
        bottom = calloutContentBottomPaddingOf(frames)
    )
}

/** The space above a row's block: the inner edge padding of each box that starts on this row. */
fun calloutContentTopPaddingOf(frames: List<CalloutFrame>): Dp {
    val framesStartingHere = frames.count { it.isFirstRow }
    return if (framesStartingHere > 0) edgePaddingFor(framesStartingHere) else 0.dp
}

/** The space below a row's block: the inner edge padding of each box that ends here, or the gap under a callout header. */
fun calloutContentBottomPaddingOf(frames: List<CalloutFrame>): Dp {
    val isHeaderAboveABody = frames.any { it.isOnCalloutRow && !it.isLastRow }
    val framesEndingHere = frames.count { it.isLastRow }
    return when {
        framesEndingHere > 0 -> edgePaddingFor(framesEndingHere)
        isHeaderAboveABody -> CalloutHeaderToBodyGap
        else -> 0.dp
    }
}

/** Lists the Callout 2 icons drawn on a row: each box shows its icon on its first row, just inside its left edge. */
fun calloutBoxIconPlacesOf(frames: List<CalloutFrame>): List<CalloutBoxIconPlace> {
    return frames.mapIndexedNotNull { index, frame ->
        val icon = frame.style.boxIcon()
        if (!frame.isFirstRow || icon == null) return@mapIndexedNotNull null
        CalloutBoxIconPlace(boxId = frame.calloutBlockId, icon = icon, start = frameStartOf(frames, index) + CalloutContentSidePadding)
    }
}

/** Gives the room between a row's content and the edge of the outermost of the boxes that start or end on it. */
private fun edgePaddingFor(framesWithAnEdgeHere: Int): Dp =
    CalloutContentEdgePadding + NestedCalloutEdgeGap * (framesWithAnEdgeHere - 1)
