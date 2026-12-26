// Writes letters with a font of the computer: joined letters as drawn shapes, and emoji as small pictures.
package com.emberr.presentation.markdownfile.export.pdf.fonts

import com.emberr.presentation.markdownfile.export.pdf.pictures.pngBytesOf
import kotlin.math.ceil
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontHinting
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Surface
import org.jetbrains.skia.TextLine
import org.jetbrains.skia.Typeface
import org.jetbrains.skia.impl.use

private const val EMOJI_PICTURE_SIZE = 96f
private const val EMOJI_PICTURE_NAME = "emoji"

/** Stands for the other glyphs of joined letters, whose text belongs to the first one. */
private const val ZERO_WIDTH_SPACE = "\u200B"
private val colorFontTables = setOf("CBDT", "COLR", "sbix", "SVG ")
private val emojiStyleMarks = Regex("[\uFE0E\uFE0F]")

/** One font of the computer; letters are stored as shapes, because not every font file can be put in a PDF. */
internal class SystemFont(
    private val document: PDDocument,
    private val typeface: Typeface,
    private val outlines: OutlineFonts
) : PdfFont {

    /** The letters of a text and where each one starts, in shape units. */
    private class ShapedText(val letters: List<StoredOutline>, val starts: List<Float>, val width: Float)

    /** A picture of emoji with its size and how far it reaches below the baseline, for a text size of 1. */
    private class EmojiPicture(val image: PDImageXObject, val width: Float, val height: Float, val depth: Float)

    private val font = unhintedFont(OUTLINE_UNITS)
    private val hasColors = typeface.tableTags.any { tag -> tag in colorFontTables }
    private val shapedTexts = mutableMapOf<String, ShapedText>()
    private val emojiPictures = mutableMapOf<String, EmojiPicture>()

    /** Returns the width of the text with its letters joined. */
    override fun widthOf(text: String, size: Float): Float =
        if (hasColors) emojiPictureOf(text).width * size else shapedTextOf(text).width / OUTLINE_UNITS * size

    /** Writes the text as emoji or as letters. */
    override fun write(text: String, place: TextPlace, content: PDPageContentStream) {
        if (hasColors) writeEmoji(text, place, content) else writeLetters(text, place, content)
    }

    /** Draws a picture of the emoji. */
    private fun writeEmoji(text: String, place: TextPlace, content: PDPageContentStream) {
        val picture = emojiPictureOf(text)
        val bottom = place.baseline - picture.depth * place.size
        content.drawImage(picture.image, place.x, bottom, picture.width * place.size, picture.height * place.size)
    }

    /** Writes each letter at its own place. */
    private fun writeLetters(text: String, place: TextPlace, content: PDPageContentStream) {
        val shapedText = shapedTextOf(text)
        content.beginText()
        for ((letter, start) in shapedText.letters.zip(shapedText.starts)) {
            content.setFont(letter.font, place.size)
            content.setTextMatrix(place.matrixAt(distance = start / OUTLINE_UNITS * place.size))
            content.showText(letter.code)
        }
        content.endText()
    }

    /** Joins the letters of a text the way its language needs and stores their shapes. */
    private fun shapedTextOf(text: String): ShapedText = shapedTexts.getOrPut(text) {
        val writtenText = text.replace(emojiStyleMarks, "")
        TextLine.make(writtenText, font).use { line ->
            val glyphs = line.glyphs
            val positions = line.positions
            val starts = glyphs.indices.map { index -> positions[index * 2] }
            val textsOfGlyphs = textsOfGlyphs(writtenText, glyphs.size)
            val letters = glyphs.indices.map { index ->
                val end = starts.getOrElse(index + 1) { line.width }
                outlines.store(outlineOf(glyphs[index], width = end - starts[index], textsOfGlyphs[index]))
            }
            ShapedText(letters, starts, line.width)
        }
    }

    /** Returns the shape of one glyph; spaces have none, but still count as text. */
    private fun outlineOf(glyph: Short, width: Float, text: String): Outline {
        val path = font.getPath(glyph)
        val commands = if (path == null || path.isEmpty) "$width 0 d0" else outlineCommandsFor(path, width, OutlineScale(scale = 1f, baseline = 0f))
        return Outline(commands, width, text)
    }

    /** Tells which text each glyph stands for; when letters were joined, the first glyph stands for all of them. */
    private fun textsOfGlyphs(text: String, glyphCount: Int): List<String> {
        val characters = text.codePoints().toArray().map { codePoint -> Character.toString(codePoint) }
        val isRightToLeft = text.isNotEmpty() && isRightToLeft(text.codePointAt(0))
        return when {
            characters.size == glyphCount && isRightToLeft -> characters.reversed()
            characters.size == glyphCount -> characters
            else -> List(glyphCount) { index -> if (index == 0) text else ZERO_WIDTH_SPACE }
        }
    }

    /** Whether a letter belongs to a language that is read from right to left. */
    private fun isRightToLeft(codePoint: Int): Boolean {
        val direction = Character.getDirectionality(codePoint)
        return direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT || direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
    }

    /** Paints emoji in their colors, large enough to look sharp on paper. */
    private fun emojiPictureOf(text: String): EmojiPicture = emojiPictures.getOrPut(text) {
        TextLine.make(text, unhintedFont(EMOJI_PICTURE_SIZE)).use { line ->
            val pixelWidth = ceil(line.width).toInt().coerceAtLeast(1)
            val pixelHeight = ceil(line.descent - line.ascent).toInt().coerceAtLeast(1)
            val pictureBytes = Surface.makeRasterN32Premul(pixelWidth, pixelHeight).use { surface ->
                surface.canvas.drawTextLine(line, 0f, -line.ascent, Paint())
                pngBytesOf(surface)
            }
            EmojiPicture(
                image = PDImageXObject.createFromByteArray(document, pictureBytes, EMOJI_PICTURE_NAME),
                width = pixelWidth / EMOJI_PICTURE_SIZE,
                height = pixelHeight / EMOJI_PICTURE_SIZE,
                depth = line.descent / EMOJI_PICTURE_SIZE
            )
        }
    }

    /** Returns the font in a size, with letters that keep their exact shape and place. */
    private fun unhintedFont(size: Float): Font {
        val font = Font(typeface, size)
        font.hinting = FontHinting.NONE
        font.isSubpixel = true
        return font
    }
}
