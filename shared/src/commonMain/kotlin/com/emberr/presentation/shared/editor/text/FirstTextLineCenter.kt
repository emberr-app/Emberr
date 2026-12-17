// Lets a block tell the layouts around it where the middle of its first text line is.
package com.emberr.presentation.shared.editor.text

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import kotlin.math.min
import kotlin.math.roundToInt

/** The middle of a block's first text line; when a row holds several, the topmost one wins. */
val FirstTextLineCenter = HorizontalAlignmentLine(::min)

/** Reports where the middle of the first text line is, once the text has been laid out. */
fun Modifier.reportsFirstTextLineCenter(textLayout: () -> TextLayoutResult?): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val layoutResult = textLayout()
    val alignmentLines: Map<AlignmentLine, Int> = if (layoutResult != null && layoutResult.lineCount > 0) {
        val firstLineCenter = (layoutResult.getLineTop(0) + layoutResult.getLineBottom(0)) / 2
        mapOf(FirstTextLineCenter to firstLineCenter.roundToInt())
    } else {
        emptyMap()
    }
    layout(placeable.width, placeable.height, alignmentLines) { placeable.place(0, 0) }
}
