// Draws the highlight behind selected text when the selection reaches over more than one section.
package com.emberr.presentation.markdownfile.sections

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.shared.editor.selection.CrossBlockSelectionState

private val emptySectionHighlightWidth = 6.dp

/** Draws the part of the selection that is in a section; an empty section gets a small mark while the selection goes on below it. */
fun DrawScope.drawSelectedText(
    sectionId: String,
    sectionText: String,
    preview: MarkdownPreview,
    textLayout: TextLayoutResult,
    selection: CrossBlockSelectionState,
    color: Color
) {
    val selectedRange = selection.selectedTextRangeIn(sectionId, sectionText.length) ?: return
    if (sectionText.isEmpty() && selection.continuesPastBlock(sectionId)) {
        drawRect(color, Offset.Zero, Size(emptySectionHighlightWidth.toPx(), textLayout.size.height.toFloat()))
        return
    }
    val shownLength = textLayout.layoutInput.text.length
    val start = preview.offsetMapping.originalToTransformed(selectedRange.start).coerceIn(0, shownLength)
    val end = preview.offsetMapping.originalToTransformed(selectedRange.end).coerceIn(start, shownLength)
    if (start < end) drawPath(textLayout.getPathForRange(start, end), color)
}
