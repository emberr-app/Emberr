// Lines up the wrapped rows of a list item with its words. Only a paragraph of its own can do that, so each list item is one.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private const val LETTER_BEHIND_MARKER = "x"

/** Stands in for the line break beside a paragraph, which ends the line by itself; a real one would add an empty row. */
internal const val PARAGRAPH_BREAK_CHARACTER = ' '

/** Makes the stand-in for a line break too narrow to see or click. */
internal val paragraphBreakStyle = SpanStyle(fontSize = 1.sp, letterSpacing = 0.sp)

/** Indents every row of a paragraph except the first. */
internal fun hangingIndentStyle(indent: TextUnit): ParagraphStyle =
    ParagraphStyle(textIndent = TextIndent(firstLine = 0.sp, restLine = indent))

/** Measures how wide list markers are on screen and remembers the widths. */
class ListMarkerWidths(
    private val textMeasurer: TextMeasurer,
    private val textStyle: TextStyle,
    private val density: Density
) {
    private val widthByMarker = mutableMapOf<String, TextUnit>()

    /** Returns the distance from the start of the line to the words behind the marker. */
    fun widthOf(marker: String): TextUnit = widthByMarker.getOrPut(marker) {
        val textLayout = textMeasurer.measure(marker + LETTER_BEHIND_MARKER, textStyle)
        with(density) { textLayout.getHorizontalPosition(marker.length, usePrimaryDirection = true).toSp() }
    }
}

/** Remembers the marker widths for the current font and text size. */
@Composable
fun rememberListMarkerWidths(): ListMarkerWidths {
    val textMeasurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.bodyLarge
    val density = LocalDensity.current
    return remember(textMeasurer, textStyle, density) { ListMarkerWidths(textMeasurer, textStyle, density) }
}
