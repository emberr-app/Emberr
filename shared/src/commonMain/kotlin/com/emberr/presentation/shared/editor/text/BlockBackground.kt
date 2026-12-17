// Works out and draws the colored background behind a block's row.
package com.emberr.presentation.shared.editor.text

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CalloutBoxBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NumberedListBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.backgroundColorNameOrNull
import com.emberr.ui.theme.isShownNoteColorName
import com.emberr.ui.theme.noteHighlightColorFor

data class BlockBackground(
    val colorName: String,
    val joinsBlockAbove: Boolean,
    val joinsBlockBelow: Boolean
)

private val BlockTextSidePadding = 4.dp
private val ListBlockExtraStartPadding = 2.dp
private val BlockBackgroundEndGap = 2.dp
private val BlockBackgroundSideRoom = 2.dp
private val BlockBackgroundEdgeRoom = 4.dp

/** Lists the background behind each row, joining it with the rows above and below when they share the color. */
fun blockBackgroundsByRow(blocks: List<NoteBlock>): List<BlockBackground?> =
    blocks.mapIndexed { index, block ->
        val colorName = block.rowBackgroundColorName()
        if (colorName == null || !isShownNoteColorName(colorName)) return@mapIndexed null
        BlockBackground(
            colorName = colorName,
            joinsBlockAbove = blocks.getOrNull(index - 1)?.rowBackgroundColorName() == colorName,
            joinsBlockBelow = blocks.getOrNull(index + 1)?.rowBackgroundColorName() == colorName
        )
    }

/** Gives the color painted behind a block's own row; a Callout 2 paints its color as its box instead. */
private fun NoteBlock.rowBackgroundColorName(): String? =
    if (this is CalloutBoxBlock) null else backgroundColorNameOrNull()

fun Modifier.drawBlockBackground(background: BlockBackground?, isDarkTheme: Boolean, startInset: Dp, endInset: Dp): Modifier {
    if (background == null) return this
    val color = noteHighlightColorFor(background.colorName, isDarkTheme)
    return drawBehind {
        val left = startInset.toPx()
        val right = size.width - endInset.toPx()
        val top = if (background.joinsBlockAbove) 0f else BlockBackgroundEndGap.toPx()
        val bottom = if (background.joinsBlockBelow) size.height else size.height - BlockBackgroundEndGap.toPx()
        if (right <= left || bottom <= top) return@drawBehind
        drawRect(color = color, topLeft = Offset(left, top), size = Size(right - left, bottom - top))
    }
}

fun blockBackgroundStartInset(block: NoteBlock, blockStartPadding: Dp): Dp =
    if (block.hasLeadingMarker()) blockStartPadding - ListBlockExtraStartPadding + BlockTextSidePadding
    else blockStartPadding + BlockTextSidePadding

fun blockBackgroundEndInset(blockEndPadding: Dp): Dp = blockEndPadding + BlockTextSidePadding

fun blockBackgroundSideRoom(background: BlockBackground?): Dp =
    if (background == null) 0.dp else BlockBackgroundSideRoom

fun blockBackgroundTopRoom(background: BlockBackground?): Dp =
    if (background == null || background.joinsBlockAbove) 0.dp else BlockBackgroundEdgeRoom

fun blockBackgroundBottomRoom(background: BlockBackground?): Dp =
    if (background == null || background.joinsBlockBelow) 0.dp else BlockBackgroundEdgeRoom

private fun NoteBlock.hasLeadingMarker(): Boolean =
    this is CheckboxBlock || this is BulletedListBlock || this is NumberedListBlock || this is ToggleBlock
