// Draws text, boxes, lines and pictures on one page of a PDF; distances are measured from the top left corner, in points.
package com.emberr.presentation.markdownfile.export.pdf.page

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import com.emberr.presentation.markdownfile.export.pdf.fonts.TextPlace
import com.emberr.presentation.markdownfile.export.pdf.pictures.PdfIcon
import com.emberr.presentation.markdownfile.export.pdf.pictures.PdfPicture
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextLine
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextPiece
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle

internal const val PAGE_MARGIN = 56f
private val pageSize = PDRectangle.A4
internal val PAGE_TEXT_WIDTH = pageSize.width - PAGE_MARGIN * 2
internal val PAGE_TEXT_HEIGHT = pageSize.height - PAGE_MARGIN * 2

/** Where the middle of letters is above the baseline, for a text size of 1. */
private const val LETTER_MIDDLE = 0.36f
private const val BACKGROUND_TOP = 0.95f
private const val BACKGROUND_BOTTOM = 0.27f
private const val UNDERLINE_BELOW = 0.12f
private const val STRIKE_LINE_ABOVE = 0.3f
private const val TEXT_LINE_THICKNESS = 0.06f
private const val BAR_WIDTH = 1.5f
private const val BOX_CORNER_RADIUS = 6f

/** How far the control points of a round corner are from its ends, for a radius of 1. */
private const val ROUND_CORNER_CONTROL = 0.5523f

/** A part of a page that opens an address. */
internal class PdfLink(val area: PDRectangle, val address: String)

/** One page that is being drawn. */
internal class PdfPage(document: PDDocument) {

    val page = PDPage(pageSize)
    val links = mutableListOf<PdfLink>()
    private val content: PDPageContentStream

    init {
        document.addPage(page)
        content = PDPageContentStream(document, page)
    }

    /** Ends the page, after which nothing can be drawn on it. */
    fun close() = content.close()

    /** Turns a distance from the top into the one from the bottom that PDF uses. */
    fun fromBottom(top: Float): Float = pageSize.height - top

    /** Draws a line of text in the middle of its height; lineSize is the size of its normal letters. */
    fun drawText(line: PdfTextLine, left: Float, top: Float, lineHeight: Float, lineSize: Float) {
        val baselineTop = top + lineHeight / 2 + LETTER_MIDDLE * lineSize
        var pieceLeft = left
        for (piece in line.pieces) {
            drawPiece(piece, pieceLeft, baselineTop)
            val address = piece.style.address
            if (address != null) links += PdfLink(PDRectangle(pieceLeft, fromBottom(top + lineHeight), piece.width, lineHeight), address)
            pieceLeft += piece.width
        }
    }

    /** Draws an icon in the middle of a line's height. */
    fun drawIcon(icon: PdfIcon, left: Float, top: Float, lineHeight: Float, size: Float, color: Color) {
        val bottom = fromBottom(top + (lineHeight + size) / 2)
        content.setNonStrokingColor(color.onPaper())
        content.beginText()
        for (part in icon.parts) {
            content.setFont(part.font, size)
            content.setTextMatrix(TextPlace(left, bottom, size, isItalic = false).matrixAt(distance = 0f))
            content.showText(part.code)
        }
        content.endText()
    }

    /** Draws a picture in the given size. */
    fun drawPicture(picture: PdfPicture, left: Float, top: Float, width: Float, height: Float) {
        content.drawImage(picture.image, left, fromBottom(top + height), width, height)
    }

    /** Fills a rectangle, which also draws straight lines. */
    fun fillArea(left: Float, top: Float, width: Float, height: Float, color: Color) {
        content.setNonStrokingColor(color.onPaper())
        content.addRect(left, fromBottom(top + height), width, height)
        content.fill()
    }

    /** Draws a box with round corners and the bar at its left side, if it has them. */
    fun drawBox(box: PdfBox, top: Float, height: Float) {
        if (box.background != null) fillRoundBox(box, top, height, box.background)
        if (box.barColor != null) fillArea(box.left, top, BAR_WIDTH, height, box.barColor)
    }

    /** Draws one piece of text with its background and lines. */
    private fun drawPiece(piece: PdfTextPiece, left: Float, baselineTop: Float) {
        val style = piece.style
        if (style.background != Color.Unspecified) {
            val height = (BACKGROUND_TOP + BACKGROUND_BOTTOM) * style.size
            fillArea(left, baselineTop - BACKGROUND_TOP * style.size, piece.width, height, style.background)
        }
        val place = TextPlace(left, fromBottom(baselineTop) + style.raisedBy, style.size, style.isItalic)
        content.setNonStrokingColor(style.color.onPaper())
        piece.font.write(piece.text, place, content)
        val lineThickness = TEXT_LINE_THICKNESS * style.size
        if (style.isUnderlined) fillArea(left, baselineTop + UNDERLINE_BELOW * style.size, piece.width, lineThickness, style.color)
        if (style.isStruckThrough) fillArea(left, baselineTop - STRIKE_LINE_ABOVE * style.size, piece.width, lineThickness, style.color)
    }

    /** Fills a box with round corners, going around it from the left end of its top side. */
    private fun fillRoundBox(box: PdfBox, top: Float, height: Float, color: Color) {
        val radius = minOf(BOX_CORNER_RADIUS, height / 2)
        val control = radius * (1 - ROUND_CORNER_CONTROL)
        val left = box.left
        val right = box.left + box.width
        val upper = fromBottom(top)
        val lower = fromBottom(top + height)
        content.setNonStrokingColor(color.onPaper())
        content.moveTo(left + radius, upper)
        content.lineTo(right - radius, upper)
        content.curveTo(right - control, upper, right, upper - control, right, upper - radius)
        content.lineTo(right, lower + radius)
        content.curveTo(right, lower + control, right - control, lower, right - radius, lower)
        content.lineTo(left + radius, lower)
        content.curveTo(left + control, lower, left, lower + control, left, lower + radius)
        content.lineTo(left, upper - radius)
        content.curveTo(left, upper - control, left + control, upper, left + radius, upper)
        content.fill()
    }
}

/** Returns how a color looks on white paper, because the PDF's colors can't be see-through. */
private fun Color.onPaper(): java.awt.Color = java.awt.Color(compositeOver(Color.White).toArgb())
