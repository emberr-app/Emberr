// Collects the rows of a PDF from top to bottom, and keeps track of the box they are in.
package com.emberr.presentation.markdownfile.export.pdf.page

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextLayout
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextStyle

internal const val BOX_SIDE_PADDING = 11f
private const val LINE_HEIGHT = 1.45f

/** Draws what stands before the first line of a text, such as a bullet, from the left edge of the text's room. */
internal typealias MarkerDrawing = (page: PdfPage, left: Float, top: Float, lineHeight: Float) -> Unit

/** Something in front of a text, and how far the text moves to the right for it. */
internal class PdfMarker(val textIndent: Float, val draw: MarkerDrawing)

/** The rows written so far. */
internal class PdfRowList(private val textLayout: PdfTextLayout) {

    private val writtenRows = mutableListOf<PdfRow>()
    private var boxes = emptyList<PdfBox>()
    private var nextLineStart: Int? = null

    val rows: List<PdfRow> get() = writtenRows

    /** Where the current box or page starts and how wide its text can be. */
    val left: Float get() = PAGE_MARGIN + boxes.size * BOX_SIDE_PADDING
    val width: Float get() = PAGE_TEXT_WIDTH - boxes.size * BOX_SIDE_PADDING * 2

    /** Makes the next row the place that links to a line of the file go to. */
    fun startLineOfFile(lineStart: Int) {
        nextLineStart = lineStart
    }

    /** Adds rows inside a box that is as wide as the text around it. */
    fun insideBox(background: Color?, barColor: Color? = null, addRows: () -> Unit) {
        val boxesOutside = boxes
        boxes = boxes + PdfBox(background, barColor, left, width)
        addRows()
        boxes = boxesOutside
    }

    /** Adds empty room, which is left out at the top of a page. */
    fun addGap(height: Float, staysWithNext: Boolean = false) {
        writtenRows += PdfRow(height, boxes, lineStart = null, staysWithNext, isGap = true, draw = { _, _ -> })
    }

    /** Adds a row that is drawn by the caller. */
    fun addRow(height: Float, staysWithNext: Boolean = false, draw: RowDrawing) {
        writtenRows += PdfRow(height, boxes, nextLineStart, staysWithNext, isGap = false, draw)
        nextLineStart = null
    }

    /** Adds text that wraps in the room beside its marker. */
    fun addText(text: AnnotatedString, style: PdfTextStyle, marker: PdfMarker? = null, staysWithNext: Boolean = false) {
        val markerLeft = left
        val textIndent = marker?.textIndent ?: 0f
        val lineHeight = lineHeightOf(style)
        for ((index, line) in textLayout.linesOf(text, style, width - textIndent).withIndex()) {
            addRow(lineHeight, staysWithNext) { page, top ->
                if (index == 0) marker?.draw?.invoke(page, markerLeft, top, lineHeight)
                page.drawText(line, markerLeft + textIndent, top, lineHeight, style.size)
            }
        }
    }
}

/** Returns the height of a line of text. */
internal fun lineHeightOf(style: PdfTextStyle): Float = style.size * LINE_HEIGHT
