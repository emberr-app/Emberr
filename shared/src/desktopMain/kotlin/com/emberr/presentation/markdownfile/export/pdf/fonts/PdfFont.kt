// The fonts a PDF writes its text with; the app's own fonts are stored inside the file.
package com.emberr.presentation.markdownfile.export.pdf.fonts

import org.apache.fontbox.ttf.TTFParser
import org.apache.pdfbox.io.RandomAccessReadBuffer
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.util.Matrix

private const val ITALIC_SLANT = 0.2f
private const val WIDTH_UNITS_PER_SIZE = 1000f

/** Where text starts on a page, measured from the bottom left corner, and how large it is, in points. */
internal data class TextPlace(val x: Float, val baseline: Float, val size: Float, val isItalic: Boolean) {

    /** Returns the position and slant of a letter that stands a bit to the right of the start; the fonts have no italic letters. */
    fun matrixAt(distance: Float): Matrix = Matrix(1f, 0f, if (isItalic) ITALIC_SLANT else 0f, 1f, x + distance, baseline)
}

/** A font that text in the PDF can use. */
internal interface PdfFont {

    /** Returns how wide text is in points. */
    fun widthOf(text: String, size: Float): Float

    /** Writes text on a page in the color that is set. */
    fun write(text: String, place: TextPlace, content: PDPageContentStream)
}

/** Stands for characters that show nothing, such as control characters. */
internal object InvisibleFont : PdfFont {

    /** Takes no room. */
    override fun widthOf(text: String, size: Float): Float = 0f

    /** Writes nothing. */
    override fun write(text: String, place: TextPlace, content: PDPageContentStream) = Unit
}

/** One of the app's own fonts, of which only the used letters are stored in the PDF. */
internal class EmbeddedFont(document: PDDocument, fontBytes: ByteArray) : PdfFont {

    private val font: PDType0Font = loadFont(document, fontBytes)
    private val widthByCodePoint = mutableMapOf<Int, Float>()

    /** Whether the font has every letter of the text. */
    fun canWrite(text: String): Boolean = text.codePoints().allMatch { codePoint -> font.cmapLookup.getGlyphId(codePoint) != 0 }

    /** Adds up the widths of the letters, which are always written side by side without adjusting them to each other. */
    override fun widthOf(text: String, size: Float): Float {
        var width = 0f
        text.codePoints().forEach { codePoint -> width += widthOfLetter(codePoint) }
        return width * size
    }

    /** Writes text as real letters that can be selected and searched. */
    override fun write(text: String, place: TextPlace, content: PDPageContentStream) {
        content.beginText()
        content.setFont(font, place.size)
        content.setTextMatrix(place.matrixAt(distance = 0f))
        content.showText(text)
        content.endText()
    }

    /** Returns a letter's width at size 1. */
    private fun widthOfLetter(codePoint: Int): Float =
        widthByCodePoint.getOrPut(codePoint) { font.getStringWidth(Character.toString(codePoint)) / WIDTH_UNITS_PER_SIZE }
}

/** Reads a font without its rules for swapping letters, which could change how wide a word is. */
private fun loadFont(document: PDDocument, fontBytes: ByteArray): PDType0Font {
    val trueTypeFont = TTFParser().parse(RandomAccessReadBuffer(fontBytes))
    trueTypeFont.isEnableGsub = false
    return PDType0Font.load(document, trueTypeFont, true)
}
