// Splits text into the lines that fit a page, with the right font for every character.
package com.emberr.presentation.markdownfile.export.pdf.text

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import com.emberr.presentation.markdownfile.export.pdf.fonts.PdfFont
import com.emberr.presentation.markdownfile.export.pdf.fonts.PdfFonts
import java.text.Bidi
import java.text.BreakIterator

/** A piece of a line in one style and font. */
internal class PdfTextPiece(val text: String, val style: PdfTextStyle, val font: PdfFont, val width: Float)

/** One line of text, with its pieces in the order they are drawn from left to right. */
internal class PdfTextLine(val pieces: List<PdfTextPiece>) {
    val width: Float = pieces.sumOf { piece -> piece.width.toDouble() }.toFloat()
}

/** Splits text into lines with the fonts of one PDF. */
internal class PdfTextLayout(private val fonts: PdfFonts) {

    /** Returns the lines of a text without line breaks; an empty text still has one line. */
    fun linesOf(text: AnnotatedString, style: PdfTextStyle, maxWidth: Float): List<PdfTextLine> {
        val runs = runsOf(text, style)
        val lineStarts = LineBreaker(text.text, runs, maxWidth).lineStarts()
        return lineStarts.mapIndexed { index, start ->
            val end = lineStarts.getOrElse(index + 1) { text.length }
            PdfTextLine(piecesBetween(start, trimmedEnd(text.text, start, end), text.text, runs))
        }
    }

    /** Returns the text on one line, however wide it is. */
    fun singleLineOf(text: AnnotatedString, style: PdfTextStyle): PdfTextLine = linesOf(text, style, Float.POSITIVE_INFINITY).first()

    /** Splits a text wherever its style, font or reading direction changes. */
    private fun runsOf(text: AnnotatedString, lineStyle: PdfTextStyle): List<TextRun> {
        val runs = mutableListOf<TextRun>()
        val bidi = bidiOf(text.text)
        val characters = BreakIterator.getCharacterInstance()
        for (styleRange in styleRangesOf(text)) {
            val style = styleAt(styleRange.start, text, lineStyle)
            characters.setText(text.text.substring(styleRange.start, styleRange.end))
            for (range in characters.ranges()) {
                val start = styleRange.start + range.start
                val end = styleRange.start + range.end
                val font = fonts.fontFor(text.text.substring(start, end), style.isBold, style.isCode)
                val direction = bidi?.getLevelAt(start) ?: 0
                addToRuns(runs, TextRun(start, end, style, font, direction))
            }
        }
        return runs
    }

    /** Makes the last run longer when the next character looks the same, or starts a new one. */
    private fun addToRuns(runs: MutableList<TextRun>, next: TextRun) {
        val last = runs.lastOrNull()
        if (last != null && last.font === next.font && last.direction == next.direction && last.style == next.style) {
            runs[runs.lastIndex] = last.copy(end = next.end)
        } else {
            runs += next
        }
    }

    /** Returns the pieces of one line; text that is read from right to left is put in the order it is drawn. */
    private fun piecesBetween(start: Int, end: Int, text: String, runs: List<TextRun>): List<PdfTextPiece> {
        val runsOnLine = runs.filter { run -> run.start < end && run.end > start }
        if (runsOnLine.isEmpty()) return emptyList()
        val pieces = runsOnLine.map { run ->
            val pieceText = text.substring(maxOf(start, run.start), minOf(end, run.end))
            PdfTextPiece(pieceText, run.style, run.font, run.font.widthOf(pieceText, run.style.size))
        }.toTypedArray()
        val directions = runsOnLine.map { run -> run.direction.toByte() }.toByteArray()
        Bidi.reorderVisually(directions, 0, pieces, 0, pieces.size)
        return pieces.toList()
    }
}

/** A part of a text in one style and font; the direction is odd for text that is read from right to left. */
private data class TextRun(val start: Int, val end: Int, val style: PdfTextStyle, val font: PdfFont, val direction: Int)

/** Finds where the lines of one text start. */
private class LineBreaker(private val text: String, private val runs: List<TextRun>, private val maxWidth: Float) {

    private val lineStarts = mutableListOf(0)
    private var lineWidth = 0f

    /** Fills each line with as many words as fit. */
    fun lineStarts(): List<Int> {
        val words = BreakIterator.getLineInstance()
        words.setText(text)
        for (word in words.ranges()) addWord(word.start, word.end)
        return lineStarts
    }

    /** Adds a word with the spaces after it, which may stick out of the line; a word that is too long is split. */
    private fun addWord(start: Int, end: Int) {
        val width = widthBetween(start, trimmedEnd(text, start, end))
        startLineIfFull(start, width)
        if (width <= maxWidth) {
            lineWidth += widthBetween(start, end)
            return
        }
        val characters = BreakIterator.getCharacterInstance()
        characters.setText(text.substring(start, end))
        for (character in characters.ranges()) {
            val characterWidth = widthBetween(start + character.start, start + character.end)
            startLineIfFull(start + character.start, characterWidth)
            lineWidth += characterWidth
        }
    }

    /** Starts a new line when something doesn't fit on this one, unless the line is still empty. */
    private fun startLineIfFull(position: Int, width: Float) {
        if (lineWidth + width <= maxWidth || position == lineStarts.last()) return
        lineStarts += position
        lineWidth = 0f
    }

    /** Returns how wide a part of the text is. */
    private fun widthBetween(start: Int, end: Int): Float {
        var width = 0f
        var runIndex = firstRunEndingAfter(start)
        while (runIndex < runs.size && runs[runIndex].start < end) {
            val run = runs[runIndex]
            width += run.font.widthOf(text.substring(maxOf(start, run.start), minOf(end, run.end)), run.style.size)
            runIndex++
        }
        return width
    }

    /** Finds the run that a position is in, without going through all of them. */
    private fun firstRunEndingAfter(position: Int): Int {
        val index = runs.binarySearch { run -> if (run.end <= position) -1 else if (run.start > position) 1 else 0 }
        return if (index >= 0) index else runs.size
    }
}

/** Returns the parts of a text between the places where its formatting or links change. */
private fun styleRangesOf(text: AnnotatedString): List<TextRange> {
    val links = text.getStringAnnotations(0, text.length)
    val edges = (text.spanStyles + links).flatMap { range -> listOf(range.start, range.end) } + listOf(0, text.length)
    return edges.distinct().sorted().zipWithNext { start, end -> TextRange(start, end) }
}

/** Returns the reading directions of a text, or null when all of it is read from left to right. */
private fun bidiOf(text: String): Bidi? {
    val characters = text.toCharArray()
    if (!Bidi.requiresBidi(characters, 0, characters.size)) return null
    return Bidi(text, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT)
}

/** Returns where a part of the text ends without the spaces behind it. */
private fun trimmedEnd(text: String, start: Int, end: Int): Int {
    var trimmedEnd = end
    while (trimmedEnd > start && text[trimmedEnd - 1].isWhitespace()) trimmedEnd--
    return trimmedEnd
}

/** Lists the start and end of everything the iterator finds. */
private fun BreakIterator.ranges(): List<TextRange> {
    val ranges = mutableListOf<TextRange>()
    var start = first()
    var end = next()
    while (end != BreakIterator.DONE) {
        ranges += TextRange(start, end)
        start = end
        end = next()
    }
    return ranges
}
