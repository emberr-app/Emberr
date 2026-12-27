// Turns the line at the cursor into a heading, list item, box, table or divider for the "/" menu, and adds pictures.
package com.emberr.presentation.markdownfile.editing

import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.calloutPrefix
import com.emberr.presentation.markdownfile.preview.numberedMarker
import com.emberr.presentation.markdownfile.preview.quoteMarksOf

private const val BULLET_MARKER = "- "
private const val FIRST_NUMBER_MARKER = "1. "
private const val CALLOUT_MARKER = "> [!note] "
private const val BOX_OPENING = "<aside>"
private const val BOX_CLOSING = "</aside>"
private const val EMPTY_TABLE = "|   |   |\n| --- | --- |\n|   |   |"
private const val EMPTY_LINE_BETWEEN_PICTURES = "\n\n"
private val headingMarkerByType = mapOf("h1" to "# ", "h2" to "## ", "h3" to "### ", "h4" to "#### ")

/** Changes the line at the cursor to a block type of the "/" menu and keeps its words. */
fun textWithLineType(text: String, cursor: Int, blockType: String, preview: MarkdownPreview): EditedText {
    val line = markedLineAt(text, cursor, preview)
    if (blockType == "divider_solid") return textWithBlockAtLine(text, line, DIVIDER, preview)
    val plainText = textWithoutUnderlineAt(text, cursor, preview)
    val headingMarker = headingMarkerByType[blockType]
    if (headingMarker != null) return textWithLineStart(plainText, cursor, line, line.quote + headingMarker)
    return when (blockType) {
        "text" -> textWithLineStart(plainText, cursor, line, if (line.marker.isEmpty()) "" else line.quote)
        "checkbox" -> textWithLineStart(plainText, cursor, line, line.quote + listIndentOf(line) + CHECKBOX_MARKER)
        "bullet" -> textWithLineStart(plainText, cursor, line, line.quote + listIndentOf(line) + BULLET_MARKER)
        "number" -> textWithLineStart(plainText, cursor, line, line.quote + numberMarkerFor(plainText, line))
        "quote" -> {
            val quote = line.quote.ifEmpty { gapUnderQuoteAbove(plainText, line) + QUOTE_MARKER }
            textWithLineStart(plainText, cursor, line, quote)
        }
        "callout" -> textWithLineStart(plainText, cursor, line, gapUnderQuoteAbove(plainText, line) + CALLOUT_MARKER)
        "callout_box" -> textWithLineBetween(plainText, cursor, line, BOX_OPENING, BOX_CLOSING)
        "code" -> textWithLineBetween(plainText, cursor, line, CODE_FENCE, CODE_FENCE, lineStart = line.quote)
        else -> EditedText(plainText, cursor)
    }
}

/** Adds an empty table at the line of the cursor, inside its quote when it is in one. */
fun textWithTable(text: String, cursor: Int, preview: MarkdownPreview): EditedText {
    val line = markedLineAt(text, cursor, preview)
    if (line.quote.isEmpty()) return textWithBlockAtLine(text, line, EMPTY_TABLE, preview)
    return textWithTableInQuote(text, line)
}

/** Adds an empty table in place of an empty quoted line or under one with words, and puts the cursor on a quoted line below it. */
private fun textWithTableInQuote(text: String, line: MarkedLine): EditedText {
    val lineBreak = "\n" + line.quote
    val table = EMPTY_TABLE.replace("\n", lineBreak) + lineBreak
    if (!line.isEmpty) {
        val newLines = lineBreak + lineBreak + table
        return EditedText(text.replaceRange(line.end, line.end, newLines), line.end + newLines.length)
    }
    val gapAbove = if (hasQuotedWordsAbove(text, line)) lineBreak else ""
    val newLines = line.quote + gapAbove + table
    return EditedText(text.replaceRange(line.start, line.end, newLines), line.start + newLines.length)
}

/** Whether the line above is quoted and has words other than a callout's title, which other apps could read as part of a table. */
private fun hasQuotedWordsAbove(text: String, line: MarkedLine): Boolean {
    if (line.start == 0) return false
    val lineAbove = text.substring(lineStartFrom(text, line.start - 1), line.start - 1)
    val quoteMarks = quoteMarksOf(lineAbove)
    return quoteMarks.isNotEmpty() && !calloutPrefix.containsMatchIn(lineAbove) && lineAbove.length > quoteMarks.length
}

/** Adds pictures at the line of the cursor, or below the code, table, picture or quote it is in. */
fun textWithPictures(text: String, cursor: Int, addresses: List<String>, preview: MarkdownPreview): EditedText {
    val pictureLines = addresses.joinToString(EMPTY_LINE_BETWEEN_PICTURES) { address -> "![]($address)" }
    val line = markedLineAt(text, cursor, preview)
    val isInBox = line.quote.isNotEmpty() || preview.fixedRanges.any { range -> cursor in range.start..range.end }
    if (!isInBox) return textWithBlockAtLine(text, line, pictureLines, preview)
    val withLineBelow = textWithLineBelow(text, textBlockAt(text, cursor, preview))
    return textWithBlockInPlaceOfLine(withLineBelow.text, withLineBelow.cursor, withLineBelow.cursor, pictureLines)
}

/** Replaces a line with a block and puts the cursor on an empty line under it. */
internal fun textWithBlockInPlaceOfLine(text: String, lineStart: Int, lineEnd: Int, block: String): EditedText {
    val lineAboveHasText = lineStart > 1 && text[lineStart - 2] != '\n'
    val gapAbove = if (lineAboveHasText) "\n" else ""
    val newLines = "$gapAbove$block\n"
    return EditedText(text.replaceRange(lineStart, lineEnd, newLines), lineStart + newLines.length)
}

/** Puts a block in place of an empty line, or under a line with words. */
private fun textWithBlockAtLine(text: String, line: MarkedLine, block: String, preview: MarkdownPreview): EditedText {
    if (line.isEmpty) return textWithBlockInPlaceOfLine(text, line.start, line.end, block)
    val newLines = "\n\n$block\n"
    val lineEnd = preview.underlinedHeadingAt(line.start)?.underline?.end ?: line.end
    return EditedText(text.replaceRange(lineEnd, lineEnd, newLines), lineEnd + newLines.length)
}

/** Replaces everything before the words of a line. */
private fun textWithLineStart(text: String, cursor: Int, line: MarkedLine, lineStart: String): EditedText {
    val newText = text.replaceRange(line.start, line.textStart, lineStart)
    val lengthChange = lineStart.length - (line.textStart - line.start)
    return EditedText(newText, maxOf(cursor, line.textStart) + lengthChange)
}

/** Puts the words of a line between an opening and a closing line; all three begin with the line start, such as "> ". */
private fun textWithLineBetween(
    text: String,
    cursor: Int,
    line: MarkedLine,
    opening: String,
    closing: String,
    lineStart: String = ""
): EditedText {
    val words = text.substring(line.textStart, line.end)
    val newText = text.replaceRange(line.start, line.end, "$lineStart$opening\n$lineStart$words\n$lineStart$closing")
    val cursorInWords = maxOf(cursor - line.textStart, 0)
    return EditedText(newText, line.start + lineStart.length + opening.length + 1 + lineStart.length + cursorInWords)
}

/** Returns the spaces before a list item, so changing its type keeps its level. */
private fun listIndentOf(line: MarkedLine): String =
    if (line.isHeading) "" else line.marker.takeWhile { character -> character == ' ' || character == '\t' }

/** Counts on from a numbered line right above, or starts at 1. */
private fun numberMarkerFor(text: String, line: MarkedLine): String {
    val firstNumber = listIndentOf(line) + FIRST_NUMBER_MARKER
    if (line.start == 0) return firstNumber
    val lineAbove = text.substring(0, line.start - 1).substringAfterLast('\n')
    if (!lineAbove.startsWith(line.quote)) return firstNumber
    val numberAbove = numberedMarker.find(lineAbove.substring(line.quote.length)) ?: return firstNumber
    return nextMarkerAfter(numberAbove.value)
}

/** Returns an empty line when the line above is quoted, because quoted lines that touch become one quote. */
internal fun gapUnderQuoteAbove(text: String, line: MarkedLine): String {
    if (line.start == 0) return ""
    val lineAbove = text.substring(0, line.start - 1).substringAfterLast('\n')
    return if (lineAbove.startsWith(">")) "\n" else ""
}
