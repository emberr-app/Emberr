// Finds where the words of a line are drawn, without the empty room above and below them.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextLayoutResult

private const val LETTER_MIDDLE_ABOVE_BASELINE = 0.35f
private const val CURSOR_TOP_ABOVE_BASELINE = 0.95f
private const val CURSOR_BOTTOM_BELOW_BASELINE = 0.3f

/** The top and bottom of the cursor on the page. */
data class CursorEdges(val top: Float, val bottom: Float)

/** Whether the text laid out is the preview's; right after an edit it can still be the text from before. */
fun TextLayoutResult.isUpToDateWith(preview: MarkdownPreview): Boolean =
    layoutInput.text.length == preview.shownText.length

/** Finds the middle of a line's letters, for things drawn beside them. */
fun TextLayoutResult.letterMiddleOf(line: Int): Float =
    getLineBaseline(line) - fontSizePxOf(line) * LETTER_MIDDLE_ABOVE_BASELINE

/** Finds where the cursor starts and ends, so it is as tall as the letters instead of the whole line. */
fun TextLayoutResult.cursorEdgesAt(shownOffset: Int): CursorEdges {
    val line = lineAt(shownOffset)
    val baseline = getLineBaseline(line)
    val fontSize = fontSizePxOf(line)
    return CursorEdges(
        top = baseline - fontSize * CURSOR_TOP_ABOVE_BASELINE,
        bottom = baseline + fontSize * CURSOR_BOTTOM_BELOW_BASELINE
    )
}

/** Remembers the edges of the letters beside the cursor, or null before the text is laid out. */
@Composable
internal fun rememberCursorEdges(textLayout: State<TextLayoutResult?>, cursor: Int, preview: MarkdownPreview): CursorEdges? {
    val cursorEdges by remember(textLayout, preview, cursor) {
        derivedStateOf { textLayout.value?.cursorEdgesAt(preview.offsetMapping.originalToTransformed(cursor)) }
    }
    return cursorEdges
}

/** Gives the size of a line's largest letters: the heading's size, or the normal one. */
private fun TextLayoutResult.fontSizePxOf(line: Int): Float {
    val lineStart = getLineStart(line)
    val lineEnd = getLineEnd(line)
    val text = layoutInput.text
    var largestFontSize = 0f
    for (style in text.spanStyles) {
        val isOnLine = style.start < lineEnd && style.end > lineStart
        if (!isOnLine || !style.item.fontSize.isSp) continue
        val isInvisible = text[style.start] == LINE_ROOM_CHARACTER || style.item == paragraphBreakStyle
        if (isInvisible) continue
        largestFontSize = maxOf(largestFontSize, with(layoutInput.density) { style.item.fontSize.toPx() })
    }
    if (largestFontSize > 0f) return largestFontSize
    return with(layoutInput.density) { layoutInput.style.fontSize.toPx() }
}
