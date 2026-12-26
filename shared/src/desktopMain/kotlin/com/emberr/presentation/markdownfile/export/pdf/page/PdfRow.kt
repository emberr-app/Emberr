// The parts a PDF page is made of: rows that never split across pages, and boxes behind them.
package com.emberr.presentation.markdownfile.export.pdf.page

import androidx.compose.ui.graphics.Color

/** A box or bar beside or behind rows; each object is one box, even when two look the same. */
internal class PdfBox(val background: Color?, val barColor: Color? = null, val left: Float, val width: Float)

/** Draws a row whose top is the given distance from the top of the page. */
internal typealias RowDrawing = (page: PdfPage, top: Float) -> Unit

/** A strip of the page, such as one line of text; boxes go from the outer to the inner one, and lineStart is the file's line it begins. */
internal class PdfRow(
    val height: Float,
    val boxes: List<PdfBox>,
    val lineStart: Int?,
    val staysWithNext: Boolean,
    val isGap: Boolean,
    val draw: RowDrawing
)
