// The + in the left margin that adds an empty line below the line or box under the mouse.
package com.emberr.presentation.markdownfile.gutter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.emberr.presentation.markdownfile.editing.TextBlock
import com.emberr.presentation.markdownfile.editing.textBlockAt
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.boxSidePadding
import com.emberr.presentation.markdownfile.preview.isUpToDateWith
import com.emberr.presentation.markdownfile.preview.letterMiddleOf
import com.emberr.presentation.markdownfile.preview.lineAt
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import com.emberr.presentation.shared.editor.move.dragHandleIconColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.textfile_add_line_below
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val buttonSize = 24.dp
private val iconSize = 18.dp
private val gapBesideText = 8.dp

/** Shows the + beside the first line of the block under the mouse, always the same distance from the page's edge. */
@Composable
fun AddLineButton(
    pageMouse: PageMouse,
    sectionId: String,
    text: String,
    isInBox: Boolean,
    preview: MarkdownPreview,
    textLayout: State<TextLayoutResult?>,
    onAddLineBelow: (TextBlock) -> Unit
) {
    val hoveredBlock by remember(pageMouse, sectionId, text, preview) {
        derivedStateOf { hoveredBlockOf(pageMouse.topIn(sectionId), text, preview, textLayout.value) }
    }
    val block = hoveredBlock ?: return
    Box(
        Modifier.offset {
            val distanceToPageText = if (isInBox) boxSidePadding else 0.dp
            val left = -(buttonSize + gapBesideText + distanceToPageText).roundToPx()
            val firstLineCenter = textLayout.value?.let { layout -> firstLineCenterOf(block, preview, layout) } ?: 0f
            IntOffset(left, (firstLineCenter - buttonSize.toPx() / 2).roundToInt())
        }
    ) {
        val label = stringResource(Res.string.textfile_add_line_below)
        IconTooltip(text = label) {
            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .desktopPointerCursor(DesktopCursor.HAND)
                    .focusProperties { canFocus = false }
                    .clickable(interactionSource = null, indication = null, role = Role.Button) { onAddLineBelow(block) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(Res.drawable.plus),
                    contentDescription = label,
                    tint = dragHandleIconColor(),
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

/** Finds the block under the mouse, or returns null while typing, without a mouse, or before the text is laid out. */
private fun hoveredBlockOf(
    mouseTop: Float?,
    text: String,
    preview: MarkdownPreview,
    textLayout: TextLayoutResult?
): TextBlock? {
    if (mouseTop == null || textLayout == null || !textLayout.isUpToDateWith(preview)) return null

    val shownOffset = textLayout.getLineStart(textLayout.getLineForVerticalPosition(mouseTop))
    return textBlockAt(text, preview.offsetMapping.transformedToOriginal(shownOffset), preview)
}

/** Finds the middle of a block's first line with text on the page. */
private fun firstLineCenterOf(block: TextBlock, preview: MarkdownPreview, textLayout: TextLayoutResult): Float {
    val firstLine = textLayout.lineAt(preview.offsetMapping.originalToTransformed(block.start))
    val box = preview.decorations.firstOrNull { decoration -> textLayout.lineAt(decoration.shownRange.start) == firstLine }
    val firstTextLine = if (box == null) firstLine else textLayout.lineAt(box.firstTextOffset)
    return textLayout.letterMiddleOf(firstTextLine)
}
