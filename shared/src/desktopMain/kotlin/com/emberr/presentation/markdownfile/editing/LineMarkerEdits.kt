// Edits the markers at the start of lines: Enter continues lists and callouts, and Backspace or Tab changes them.
package com.emberr.presentation.markdownfile.editing

import com.emberr.presentation.markdownfile.preview.MarkdownLines
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.numberedMarker
import com.emberr.presentation.markdownfile.preview.quoteMarksOf

internal const val CHECKBOX_MARKER = "- [ ] "
internal const val CODE_FENCE = "```"
internal const val DIVIDER = "---"
internal const val QUOTE_START = ">"
internal const val QUOTE_MARKER = "> "
private val checkedBox = Regex("""\[[xX]]""")
private val typedCheckbox = Regex("""^((?:>[ \t]?)*)\[ ?] $""")

/** One line split into its "> ", its heading or list marker, and its text. */
internal class MarkedLine(val start: Int, val end: Int, val quoteEnd: Int, val textStart: Int, private val text: String) {
    val quote: String get() = text.substring(start, quoteEnd)
    val marker: String get() = text.substring(quoteEnd, textStart)
    val isEmpty: Boolean get() = text.substring(textStart, end).isBlank()
    val isCalloutTitle: Boolean get() = '[' in quote
    val isHeading: Boolean get() = marker.startsWith('#')
}

/** Splits the line at a position into its parts. */
internal fun markedLineAt(text: String, position: Int, preview: MarkdownPreview): MarkedLine {
    val start = lineStartFrom(text, position)
    val end = lineEndFrom(text, position)
    val prefixes = preview.linePrefixes.filter { it.start >= start && it.end <= end }
    val quoteEnd = prefixes.firstOrNull { it.end > it.start && text[it.start] == '>' }?.end ?: start
    val prefixEnd = prefixes.maxOfOrNull { it.end } ?: start
    val numberLength = numberedMarker.find(text.substring(quoteEnd, end))?.value?.length ?: 0
    return MarkedLine(start, end, quoteEnd, maxOf(prefixEnd, quoteEnd + numberLength), text)
}

/** Handles Enter: lists and callouts go on, and an empty line ends its list, callout or plain box. */
fun textWithNewLine(text: String, cursor: Int, preview: MarkdownPreview): EditedText {
    val line = markedLineAt(text, cursor, preview)
    if (cursor < line.textStart) return textWithPlainEdit(text, TextEdit(cursor, cursor, "\n"))
    val heading = preview.underlinedHeadingAt(cursor)
    if (heading != null && cursor > heading.title.start && cursor <= heading.title.end) {
        return textWithUnderlinedHeadingSplit(text, cursor, line, heading, preview)
    }
    if (line.isHeading && cursor == line.textStart && !line.isEmpty) {
        val lineAbove = "\n" + line.quote
        return EditedText(text.replaceRange(line.quoteEnd, line.quoteEnd, lineAbove), cursor + lineAbove.length)
    }
    if (line.isEmpty && !line.isCalloutTitle && line.textStart > line.start) return textWithMarkerEnded(text, line)
    val splitPosition = if (isInsideCaption(cursor, preview)) line.end else cursor
    return textLeavingPlainBox(text, line, preview) ?: textWithLineSplit(text, splitPosition, line, preview)
}

/** Whether the cursor is between the words under a picture, which can't be split without showing the picture twice. */
private fun isInsideCaption(cursor: Int, preview: MarkdownPreview): Boolean {
    val isOnPictureLine = preview.pictures.any { picture -> cursor in picture.sourceRange.start..picture.sourceRange.end }
    return isOnPictureLine && preview.inlineFormats.any { format -> cursor > format.opening.end && cursor < format.closing.start }
}

/** Takes an empty list item one level out, removes its marker, or leaves the quote with an empty line that ends it in other apps too. */
private fun textWithMarkerEnded(text: String, line: MarkedLine): EditedText {
    val marker = line.marker
    val shorterStart = if (marker.isEmpty()) {
        gapUnderQuoteAbove(text, line)
    } else {
        line.quote + (outdentedMarker(marker) ?: "")
    }
    return EditedText(text.replaceRange(line.start, line.end, shorterStart), line.start + shorterStart.length)
}

/** Splits a line in two, repeating its list or quote marker and any formatting the cursor is inside of. */
internal fun textWithLineSplit(text: String, cursor: Int, line: MarkedLine, preview: MarkdownPreview): EditedText {
    val splitPosition = positionOutsideTouchingFormats(cursor, preview.inlineFormats)
    val surroundingFormats = preview.inlineFormats
        .filter { format -> splitPosition > format.opening.end && splitPosition < format.closing.start }
        .sortedBy { format -> format.opening.start }
    val closings = surroundingFormats.asReversed().joinToString("") { text.substring(it.closing.start, it.closing.end) }
    val openings = surroundingFormats.joinToString("") { text.substring(it.opening.start, it.opening.end) }

    var firstLineEnd = splitPosition
    if (surroundingFormats.isNotEmpty() && text[firstLineEnd - 1] == ' ') firstLineEnd--
    var secondLineStart = splitPosition
    if (surroundingFormats.isNotEmpty() && text[secondLineStart] == ' ') secondLineStart++

    val quote = if (line.isCalloutTitle) QUOTE_MARKER else line.quote
    val marker = if (line.isHeading) "" else nextMarkerAfter(line.marker)
    val inserted = closings + "\n" + quote + marker + openings
    val textBeforeCursor = text.substring(0, firstLineEnd) + inserted
    val textAfterCursor = text.substring(secondLineStart)
    return EditedText(textBeforeCursor + withNextNumbersRaised(textAfterCursor, marker, quote), textBeforeCursor.length)
}

/** Gives the marker of the next item: the next number, or an empty checkbox. */
internal fun nextMarkerAfter(marker: String): String {
    val numberMatch = numberedMarker.find(marker) ?: return marker.replace(checkedBox, "[ ]")
    val (spaces, number, ending) = numberMatch.destructured
    return "$spaces${number.toLong() + 1}$ending"
}

/** Raises the numbers right below a new numbered item by one, as long as they count up from it. */
private fun withNextNumbersRaised(textAfterCursor: String, newMarker: String, quote: String): String {
    val newMarkerMatch = numberedMarker.find(newMarker) ?: return textAfterCursor
    val spaces = newMarkerMatch.groupValues[1]
    var expectedNumber = newMarkerMatch.groupValues[2].toLong()
    val lines = textAfterCursor.split('\n').toMutableList()
    for (index in 1..lines.lastIndex) {
        val line = lines[index]
        if (!line.startsWith(quote)) break
        val match = numberedMarker.find(line.substring(quote.length)) ?: break
        val isNextNumber = match.groupValues[1] == spaces && match.groupValues[2].toLong() == expectedNumber
        if (!isNextNumber) break
        expectedNumber++
        val textOfItem = line.substring(quote.length + match.value.length)
        lines[index] = "$quote$spaces$expectedNumber${match.groupValues[3]}$textOfItem"
    }
    return lines.joinToString("\n")
}

/** Extends a deletion that touches the markers at the start of a line, so a marker is removed whole. */
fun TextEdit.withWholeLinePrefixes(text: String, preview: MarkdownPreview): TextEdit {
    if (end != start + 1 || inserted.isNotEmpty()) return this
    if (text[start] == '\n') {
        val nextLineTextStart = preview.linePrefixes.fold(start + 1) { position, prefix ->
            if (prefix.start == position) prefix.end else position
        }
        return copy(end = nextLineTextStart)
    }
    val prefix = preview.linePrefixes.firstOrNull { it.containsCharacter(start) } ?: return this
    return copy(start = prefix.start, end = prefix.end)
}

/** Finishes "[] ", "```", "---" and "===" as they are typed, into a checkbox, a code block, a divider and a heading. */
fun withTypedShortcut(result: EditedText, typedText: String): EditedText {
    val finishedShortcut = when (typedText) {
        " " -> withTypedCheckbox(result)
        "`" -> withTypedCodeBlock(result)
        "-" -> withTypedDivider(result)
        "=" -> withTypedHeadingUnderline(result)
        else -> null
    }
    return finishedShortcut ?: result
}

/** Turns "[] " at the start of a line into an empty checkbox, or returns null when it isn't there. */
private fun withTypedCheckbox(result: EditedText): EditedText? {
    val lineStart = lineStartFrom(result.text, result.cursor)
    val match = typedCheckbox.find(result.text.substring(lineStart, result.cursor)) ?: return null
    val newLineStart = match.groupValues[1] + CHECKBOX_MARKER
    return EditedText(result.text.replaceRange(lineStart, result.cursor, newLineStart), lineStart + newLineStart.length)
}

/** Turns "```" at the start of a line into a code block around the rest of the line, or returns null when it isn't there or closes code. */
private fun withTypedCodeBlock(result: EditedText): EditedText? {
    val lineStart = lineStartFrom(result.text, result.cursor)
    val lineEnd = lineEndFrom(result.text, result.cursor)
    val lineUpToCursor = result.text.substring(lineStart, result.cursor)
    val textAfterCursor = result.text.substring(result.cursor, lineEnd)
    val quote = quoteMarksOf(lineUpToCursor)
    if (lineUpToCursor != quote + CODE_FENCE || '`' in textAfterCursor) return null
    if (quote.isNotEmpty() && closesQuotedCodeAt(result.text, lineStart)) return null
    val codeBlock = "$quote$CODE_FENCE\n$quote$textAfterCursor\n$quote$CODE_FENCE"
    return EditedText(result.text.replaceRange(lineStart, lineEnd, codeBlock), result.cursor + 1 + quote.length)
}

/** Whether the quoted line that starts at a position closes code opened above it. */
private fun closesQuotedCodeAt(text: String, lineStart: Int): Boolean {
    val lines = MarkdownLines(text)
    return lines.closesQuotedCode(lines.all.indexOfFirst { line -> line.start == lineStart })
}

/** Turns a line that is only "---" into a divider, or returns null when it holds something else. */
private fun withTypedDivider(result: EditedText): EditedText? {
    val lineStart = lineStartFrom(result.text, result.cursor)
    val lineEnd = lineEndFrom(result.text, result.cursor)
    if (result.text.substring(lineStart, lineEnd) != DIVIDER) return null
    return textWithBlockInPlaceOfLine(result.text, lineStart, lineEnd, DIVIDER)
}

/** Moves the list item at the cursor one level in or out, or returns null when the line isn't a list item. */
fun textWithItemMoved(text: String, cursor: Int, preview: MarkdownPreview, isMovingIn: Boolean): EditedText? {
    val line = markedLineAt(text, cursor, preview)
    val isInLiteralText = preview.literalRanges.any { cursor in it.start..it.end }
    if (isInLiteralText || line.marker.isEmpty() || line.isHeading) return null
    val newMarker = when {
        isMovingIn -> indentOf(line.marker) + line.marker
        else -> outdentedMarker(line.marker) ?: line.marker
    }
    val newText = text.replaceRange(line.quoteEnd, line.textStart, newMarker)
    val lengthChange = newMarker.length - line.marker.length
    return EditedText(newText, maxOf(cursor, line.textStart) + lengthChange)
}

/** Gives the spaces of one level: as wide as the marker, which is what Markdown needs to nest an item. */
private fun indentOf(marker: String): String = if (numberedMarker.containsMatchIn(marker)) "   " else "  "

/** Removes one level of spaces from a marker, or returns null when it has none. */
private fun outdentedMarker(marker: String): String? = when {
    marker.startsWith('\t') -> marker.drop(1)
    marker.startsWith(' ') -> marker.drop(minOf(indentOf(marker).length, marker.length - marker.trimStart().length))
    else -> null
}
