// Adds a format to the selected words of one line, or takes it off them, and leaves the other words as they were.
package com.emberr.presentation.markdownfile.format

import com.emberr.presentation.markdownfile.editing.textWithoutRanges
import com.emberr.presentation.markdownfile.preview.InlineFormatRange
import com.emberr.presentation.markdownfile.preview.MarkdownPreview

private const val SPLIT_BOLD_ITALIC_OPENING = "**_"
private const val SPLIT_BOLD_ITALIC_CLOSING = "_**"

/** A line after formatting, with the same words selected as before. */
internal data class FormattedLine(val text: String, val selectionStart: Int, val selectionEnd: Int)

/** Formats the selected part of a line, given without its list or quote marker. */
internal class LineSelectionFormat(
    writtenLine: String,
    private val selectionStart: Int,
    private val selectionEnd: Int,
    private val format: LineFormat,
    private val inlinePreviewOf: (String) -> MarkdownPreview
) {
    private val line = if (format.isBoldOrItalic) withBoldItalicSplit(writtenLine) else writtenLine
    private val preview = inlinePreviewOf(line)
    private val isHidden = hiddenCharactersOf(preview, line.length)
    private val replacedFormats = preview.inlineFormats.filter { format.replaces(openingOf(it)) }
    private val selectedCharacters = (selectionStart until selectionEnd).filter { index -> !isHidden[index] }
    private val selectedWords = selectedCharacters.filter { index -> !line[index].isWhitespace() }

    val hasSelectedWords: Boolean get() = selectedWords.isNotEmpty()

    /** Whether every selected word has the format already. */
    fun hasFormatOnSelectedWords(): Boolean = selectedWords.all { index ->
        replacedFormats.any { replaced -> index in replaced.opening.end until replaced.closing.start }
    }

    /** Returns the line with the format on the selection or without it, or null when Markdown can't write that. */
    fun formattedLine(isRemoving: Boolean): FormattedLine? {
        val replacedMarkers = replacedFormats.flatMap { listOf(it.opening, it.closing) }
        val lineWithoutFormat = textWithoutRanges(line, 0, line.length, replacedMarkers)
        val showsSameWords = inlinePreviewOf(lineWithoutFormat).shownText.text == preview.shownText.text
        if (!showsSameWords) return null

        val keptCharacters = line.indices.filter { index -> replacedMarkers.none { marker -> marker.containsCharacter(index) } }
        val markerChoices = markerChoicesByCharacter(isRemoving)
        val placedLine = FormatPlacement(lineWithoutFormat, inlinePreviewOf)
            .lineWithFormats(keptCharacters.map { index -> markerChoices[index] })
        val newStart = placedLine.positions[keptCharacters.indexOf(selectedCharacters.first())]
        val newLastCharacter = placedLine.positions[keptCharacters.indexOf(selectedCharacters.last())]
        return FormattedLine(placedLine.text, newStart, newLastCharacter + 1)
    }

    /** Lists the markers each character should end up with: new ones in the selection and the old ones elsewhere. */
    private fun markerChoicesByCharacter(isRemoving: Boolean): List<List<MarkerPair>?> {
        val markerChoices = arrayOfNulls<List<MarkerPair>>(line.length)
        for (replaced in replacedFormats.sortedBy { it.opening.start }) {
            val opening = openingOf(replaced)
            val oldMarkers = MarkerPair(opening, line.substring(replaced.closing.start, replaced.closing.end))
            val oldChoices = if (format.isWrittenAs(opening)) format.markerChoices else listOf(oldMarkers)
            markerChoices.fill(oldChoices, replaced.opening.end, replaced.closing.start)
        }
        val newChoices = if (isRemoving || format.markerChoices.isEmpty()) null else format.markerChoices
        markerChoices.fill(newChoices, selectionStart, selectionEnd)
        if (format.isBoldOrItalic) joinNeighboringWords(markerChoices)
        return markerChoices.asList()
    }

    /** Gives the spaces between two words with the same markers those markers too, so one pair goes around both words. */
    private fun joinNeighboringWords(markerChoices: Array<List<MarkerPair>?>) {
        val wordPositions = line.indices.filter { index -> !isHidden[index] && !line[index].isWhitespace() }
        for ((position, nextPosition) in wordPositions.zipWithNext()) {
            val choices = markerChoices[position]
            if (choices != null && choices == markerChoices[nextPosition]) {
                markerChoices.fill(choices, position, nextPosition)
            }
        }
    }

    /** Writes "***" as "**_", which is just as long, so bold and italic can be taken off one by one. */
    private fun withBoldItalicSplit(writtenLine: String): String {
        val writtenPreview = inlinePreviewOf(writtenLine)
        var splitLine = writtenLine
        for ((opening, closing) in writtenPreview.inlineFormats) {
            if (writtenLine.substring(opening.start, opening.end) != BOLD_ITALIC_MARKER) continue
            splitLine = splitLine
                .replaceRange(opening.start, opening.end, SPLIT_BOLD_ITALIC_OPENING)
                .replaceRange(closing.start, closing.end, SPLIT_BOLD_ITALIC_CLOSING)
        }
        val showsSameWords = inlinePreviewOf(splitLine).shownText.text == writtenPreview.shownText.text
        return if (showsSameWords) splitLine else writtenLine
    }

    /** Returns how a format's opening marker is written. */
    private fun openingOf(range: InlineFormatRange): String = line.substring(range.opening.start, range.opening.end)
}
