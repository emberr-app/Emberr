// Reads the ">" marks at the start of quoted lines.
package com.emberr.presentation.markdownfile.preview

private const val QUOTE_MARK = '>'

/** Returns the ">" marks a line starts with, with the spaces after them, or nothing when it isn't quoted. */
internal fun quoteMarksOf(lineText: String): String {
    if (!lineText.startsWith(QUOTE_MARK)) return ""
    return quotePrefix.find(lineText)?.value.orEmpty()
}

/** Returns how many ">" marks a line starts with. */
internal fun quoteDepthOf(lineText: String): Int = quoteMarksOf(lineText).count { character -> character == QUOTE_MARK }

/** Returns the length of a number of ">" marks, each with the space after it, or null when the line starts with fewer. */
internal fun quoteMarksLengthIn(lineText: String, quoteDepth: Int): Int? {
    var position = 0
    repeat(quoteDepth) {
        if (lineText.getOrNull(position) != QUOTE_MARK) return null
        position++
        val characterAfterMark = lineText.getOrNull(position)
        if (characterAfterMark == ' ' || characterAfterMark == '\t') position++
    }
    return position
}
