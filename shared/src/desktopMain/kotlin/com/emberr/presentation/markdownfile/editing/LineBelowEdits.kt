// Adds an empty line below a line or below a whole box, and leaves the plain box with Enter.
package com.emberr.presentation.markdownfile.editing

import com.emberr.presentation.markdownfile.preview.MarkdownPreview

private const val EMPTY_LINE_UNDER_LINE = "\n"
private const val EMPTY_LINE_UNDER_BOX = "\n\n"

/** One line, or everything that is shown as one box or table, and where it is in the file. */
data class TextBlock(val start: Int, val end: Int, val isBox: Boolean)

/** Finds the line at a position, or the outermost box, code block, table or quote it is part of. */
fun textBlockAt(text: String, position: Int, preview: MarkdownPreview): TextBlock {
    val pair = preview.linePairs
        .filter { pair -> position in pair.opening.start..pair.closing.end }
        .minByOrNull { pair -> pair.opening.start }
    if (pair != null) return boxOrQuoteAround(text, pair.opening.start, pair.closing.end)

    val table = preview.tables.firstOrNull { table -> position in table.sourceRange.start..table.sourceRange.end }
    if (table != null) return boxOrQuoteAround(text, table.sourceRange.start, table.sourceRange.end)

    val literalText = preview.literalRanges.firstOrNull { range -> position in range.start..range.end }
    if (literalText != null) return TextBlock(literalText.start, lineEndFrom(text, literalText.end), isBox = true)

    val heading = preview.underlinedHeadingAt(position)
    if (heading != null) return TextBlock(heading.title.start, heading.underline.end, isBox = false)

    val lineStart = lineStartFrom(text, position)
    if (text.startsWith(QUOTE_START, lineStart)) return quoteAround(text, lineStart)
    return TextBlock(lineStart, lineEndFrom(text, position), isBox = false)
}

/** Adds an empty line below a block; a box gets one more between them, so other apps don't read the next words as part of it. */
fun textWithLineBelow(text: String, block: TextBlock): EditedText {
    val addedLines = if (block.isBox) EMPTY_LINE_UNDER_BOX else EMPTY_LINE_UNDER_LINE
    return EditedText(text.replaceRange(block.end, block.end, addedLines), block.end + addedLines.length)
}

/** Whether a text ends with a box, quote, table, picture, divider or underlined heading, so the next words need a line of their own below it. */
fun endsWithBlock(text: String, preview: MarkdownPreview): Boolean {
    val endsWithLockedLine = preview.lockedRanges.any { range -> range.end == text.length && range.start < range.end }
    val endsWithQuote = text.startsWith(QUOTE_START, lineStartFrom(text, text.length))
    return endsWithLockedLine || endsWithQuote || preview.captionedPictureAt(text.length) != null
}

/** Moves an empty last line of the plain box to below the box, or returns null when the line isn't one or is the only one. */
internal fun textLeavingPlainBox(text: String, line: MarkedLine, preview: MarkdownPreview): EditedText? {
    if (line.start != line.end) return null
    val box = preview.linePairs.firstOrNull { pair -> pair.closing.start == line.end + 1 } ?: return null
    val isOnlyLine = line.start == box.opening.end + 1
    if (isOnlyLine) return null
    val textWithoutLine = text.removeRange(line.start - 1, line.end)
    val removedLength = line.end - line.start + 1
    val shorterBox = TextBlock(box.opening.start, box.closing.end - removedLength, isBox = true)
    return textWithLineBelow(textWithoutLine, shorterBox)
}

/** Returns a box or table, or the whole quote when it is inside one. */
private fun boxOrQuoteAround(text: String, start: Int, end: Int): TextBlock =
    if (text.startsWith(QUOTE_START, start)) quoteAround(text, start) else TextBlock(start, end, isBox = true)

/** Finds all the quoted lines that touch the one at the position; a callout is made of these too. */
private fun quoteAround(text: String, lineStart: Int): TextBlock {
    var start = lineStart
    while (start > 0) {
        val lineAboveStart = lineStartFrom(text, start - 1)
        if (!text.startsWith(QUOTE_START, lineAboveStart)) break
        start = lineAboveStart
    }
    var end = lineEndFrom(text, lineStart)
    while (text.startsWith("\n$QUOTE_START", end)) end = lineEndFrom(text, end + 1)
    return TextBlock(start, end, isBox = true)
}
