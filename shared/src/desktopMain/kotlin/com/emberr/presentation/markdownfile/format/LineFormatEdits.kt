// Makes the words of a whole line bold, colored and so on, or takes that formatting off again.
package com.emberr.presentation.markdownfile.format

import com.emberr.domain.model.defaultHighlightColorName
import com.emberr.domain.util.export.markdownHighlightBackgroundFor
import com.emberr.domain.util.export.markdownTextColorHexFor
import com.emberr.presentation.markdownfile.editing.EditedText
import com.emberr.presentation.markdownfile.editing.markedLineAt
import com.emberr.presentation.markdownfile.editing.textWithoutRanges
import com.emberr.presentation.markdownfile.preview.InlineFormatRange
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.SourceRange
import com.emberr.presentation.shared.editor.formatting.BackgroundFormatName
import com.emberr.presentation.shared.editor.formatting.HighlightFormatName
import com.emberr.presentation.shared.editor.formatting.RemoveColorKeyword
import com.emberr.presentation.shared.editor.formatting.TextColorFormatName

private const val TEXT_COLOR_OPENING_START = "<span style=\"color:"
private const val HIGHLIGHT_OPENING_START = "<mark"
private const val HIGHLIGHT_MARKER = "=="

/** The marker of words that are both bold and italic. */
internal const val BOLD_ITALIC_MARKER = "***"

/** The markers to write on both sides of formatted words. */
data class MarkerPair(val opening: String, val closing: String)

/** One kind of formatting: the ways to write it, best first, and how the openings start that it replaces. */
class LineFormat(val markerChoices: List<MarkerPair>, val replacedOpeningStarts: List<String> = emptyList()) {
    /** Whether this is bold or italic, whose markers can melt together into "***". */
    val isBoldOrItalic: Boolean get() = isWrittenAs("**") || isWrittenAs("*")

    /** Whether the opening marker is one this format would write. */
    fun isWrittenAs(opening: String): Boolean = markerChoices.any { it.opening == opening }

    /** Whether this format takes the place of the one with the opening marker. */
    fun replaces(opening: String): Boolean = isWrittenAs(opening) || replacedOpeningStarts.any { opening.startsWith(it) }
}

/** Finds how Markdown writes a menu format such as "bold" or "textcolor:red", or returns null when it can't; the color "none" only removes. */
fun lineFormatFor(menuFormat: String): LineFormat? {
    val colorName = menuFormat.substringAfter(':', missingDelimiterValue = "")
    return when (menuFormat.substringBefore(':')) {
        "bold" -> LineFormat(listOf(MarkerPair("**", "**"), MarkerPair("__", "__")))
        "italic" -> LineFormat(listOf(MarkerPair("*", "*"), MarkerPair("_", "_")))
        "underline" -> LineFormat(listOf(MarkerPair("<u>", "</u>")))
        "strike" -> LineFormat(listOf(MarkerPair("~~", "~~")))
        HighlightFormatName -> LineFormat(highlightMarkersFor(colorName), listOf(HIGHLIGHT_OPENING_START, HIGHLIGHT_MARKER))
        TextColorFormatName -> {
            if (colorName == RemoveColorKeyword) return LineFormat(emptyList(), listOf(TEXT_COLOR_OPENING_START))
            val colorHex = markdownTextColorHexFor(colorName) ?: return null
            LineFormat(listOf(MarkerPair("$TEXT_COLOR_OPENING_START $colorHex\">", "</span>")), listOf(TEXT_COLOR_OPENING_START))
        }
        BackgroundFormatName ->
            LineFormat(listOf(MarkerPair("<mark class=\"$colorName\">", "</mark>")), listOf(HIGHLIGHT_OPENING_START, HIGHLIGHT_MARKER))
        else -> null
    }
}

/** Gives the markers of a highlight: "==" for the usual color, the exporter's tag for others, and none to remove it. */
private fun highlightMarkersFor(colorName: String): List<MarkerPair> {
    if (colorName == RemoveColorKeyword) return emptyList()
    val background = markdownHighlightBackgroundFor(colorName)
    val isUsualColor = colorName.isEmpty() || colorName == defaultHighlightColorName
    if (isUsualColor || background == null) return listOf(MarkerPair(HIGHLIGHT_MARKER, HIGHLIGHT_MARKER))
    return listOf(MarkerPair("<mark class=\"$colorName\" style=\"background: $background\">", "</mark>"))
}

/** Whether the line at the cursor has no words yet. */
fun isLineEmptyAt(text: String, cursor: Int, preview: MarkdownPreview): Boolean = markedLineAt(text, cursor, preview).isEmpty

/** Formats all words of the line at the cursor, or removes the format when all of them have it. */
fun textWithLineFormat(text: String, cursor: Int, format: LineFormat, previewOf: (String) -> MarkdownPreview): EditedText {
    val preview = previewOf(text)
    val lineWords = lineWordsAt(text, cursor, format, preview)
    if (hasFormatOnAllWords(lineWords, format, preview)) return textWithoutReplacedFormats(lineWords, cursor)

    for (markers in format.markerChoices) {
        val formattedText = textWithMarkersAround(lineWords, cursor, markers, previewOf)
        if (formattedText != null) return formattedText
    }
    return EditedText(text, cursor)
}

/** The words of one line, from the first to the last letter, and the formats in it that a chosen format replaces. */
private class LineWords(val text: String, val start: Int, val end: Int, val replacedFormats: List<InlineFormatRange>) {
    private val replacedMarkers = replacedFormats.flatMap { listOf(it.opening, it.closing) }

    val textBefore: String get() = text.substring(0, start)
    val textAfter: String get() = text.substring(end)
    val withoutReplacedMarkers: String get() = textWithoutRanges(text, start, end, replacedMarkers)

    /** Counts the characters before the cursor that stay when the replaced markers are gone. */
    fun cursorInWords(cursor: Int): Int = (start until cursor.coerceIn(start, end)).count { index ->
        replacedMarkers.none { it.containsCharacter(index) }
    }

    /** Counts how far the cursor is behind the last word. */
    fun cursorPastWords(cursor: Int): Int = maxOf(cursor - end, 0)
}

/** Finds the words of the line at the cursor. */
private fun lineWordsAt(text: String, cursor: Int, format: LineFormat, preview: MarkdownPreview): LineWords {
    val line = markedLineAt(text, cursor, preview)
    val lineText = text.substring(line.textStart, line.end)
    val start = line.textStart + lineText.indexOfFirst { !it.isWhitespace() }
    val end = line.textStart + lineText.indexOfLast { !it.isWhitespace() } + 1
    val formatsInLine = preview.inlineFormats.filter { it.opening.start >= start && it.closing.end <= end }
    val replacedFormats = formatsInLine.filter { format.replaces(text.substring(it.opening.start, it.opening.end)) }
    return LineWords(text, start, end, replacedFormats)
}

/** Whether one pair of the format's markers is around every word of the line. */
private fun hasFormatOnAllWords(lineWords: LineWords, format: LineFormat, preview: MarkdownPreview): Boolean =
    lineWords.replacedFormats.any { inlineFormat ->
        val opening = lineWords.text.substring(inlineFormat.opening.start, inlineFormat.opening.end)
        val formattedRange = inlineFormat.opening.start until inlineFormat.closing.end
        format.isWrittenAs(opening) && (lineWords.start until lineWords.end).all { index ->
            index in formattedRange || preview.inlineMarkers.any { it.containsCharacter(index) }
        }
    }

/** Takes the replaced markers out of the line and keeps the cursor at its letter. */
private fun textWithoutReplacedFormats(lineWords: LineWords, cursor: Int): EditedText {
    val newText = lineWords.textBefore + lineWords.withoutReplacedMarkers + lineWords.textAfter
    return EditedText(newText, lineWords.start + lineWords.cursorInWords(cursor) + lineWords.cursorPastWords(cursor))
}

/** Puts markers around the words, or returns null when Markdown doesn't read them as formatting there. */
private fun textWithMarkersAround(
    lineWords: LineWords,
    cursor: Int,
    markers: MarkerPair,
    previewOf: (String) -> MarkdownPreview
): EditedText? {
    val words = lineWords.withoutReplacedMarkers
    val newText = lineWords.textBefore + markers.opening + words + markers.closing + lineWords.textAfter
    val expectedOpening = SourceRange(lineWords.start, lineWords.start + markers.opening.length)
    val closingStart = expectedOpening.end + words.length
    val expectedClosing = SourceRange(closingStart, closingStart + markers.closing.length)
    val isReadAsFormat = InlineFormatRange(expectedOpening, expectedClosing) in previewOf(newText).inlineFormats
    if (!isReadAsFormat) return null

    val closingBeforeCursor = if (cursor >= lineWords.end) markers.closing.length else 0
    val newCursor = expectedOpening.end + lineWords.cursorInWords(cursor) + closingBeforeCursor + lineWords.cursorPastWords(cursor)
    return EditedText(newText, newCursor)
}
