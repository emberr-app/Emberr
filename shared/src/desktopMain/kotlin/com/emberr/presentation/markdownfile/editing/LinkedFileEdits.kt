// Adds links to files at a place in the text without breaking the words, links and boxes there.
package com.emberr.presentation.markdownfile.editing

import com.emberr.presentation.markdownfile.preview.MarkdownPreview

private const val SPACE = " "

/** Adds links between the words at a position, or below the code, table, picture or divider that is there. */
fun textWithLinks(text: String, position: Int, links: List<String>, preview: MarkdownPreview): EditedText {
    val linkText = links.joinToString(SPACE)
    val isInFixedText = preview.fixedRanges.any { range -> position in range.start..range.end }
    if (!isInFixedText) return textWithWords(text, placeBetweenWords(text, position, preview), linkText)
    val withLineBelow = textWithLineBelow(text, textBlockAt(text, position, preview))
    return textWithWords(withLineBelow.text, withLineBelow.cursor, linkText)
}

/** Moves a position out of the marker that starts its line, and to the end of a word, link or other formatted text that it is inside of. */
private fun placeBetweenWords(text: String, position: Int, preview: MarkdownPreview): Int {
    var place = maxOf(position, markedLineAt(text, position, preview).textStart)
    val isAfterWord = place > 0 && !text[place - 1].isWhitespace()
    if (isAfterWord) {
        while (place < text.length && !text[place].isWhitespace()) place++
    }
    val formatEnds = preview.inlineFormats
        .filter { format -> place > format.opening.start && place < format.closing.end }
        .map { format -> format.closing.end }
    return formatEnds.maxOrNull() ?: place
}

/** Puts words at a position with a space on both sides, and the cursor after them. */
private fun textWithWords(text: String, position: Int, words: String): EditedText {
    val spaceBefore = if (position > 0 && !text[position - 1].isWhitespace()) SPACE else ""
    val spaceAfter = if (text.startsWith(SPACE, position)) "" else SPACE
    val newText = text.replaceRange(position, position, spaceBefore + words + spaceAfter)
    return EditedText(newText, position + spaceBefore.length + words.length + SPACE.length)
}
