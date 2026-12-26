// Finds the note at the bottom of a file, such as "[^1]: Sync is optional", that a "[^1]" in the text leads to.
package com.emberr.presentation.markdownfile.links

import com.emberr.presentation.markdownfile.preview.MarkdownLines
import com.emberr.presentation.markdownfile.preview.footnoteMarker

private const val FOOTNOTE_ADDRESS_START = "[^"
private const val FOOTNOTE_ADDRESS_END = "]"

/** Whether an address leads to a footnote in the same file. */
fun isFootnoteAddress(address: String): Boolean = address.startsWith(FOOTNOTE_ADDRESS_START)

/** Returns the address of a footnote, which is what the text has in its place. */
fun footnoteAddressOf(name: String): String = FOOTNOTE_ADDRESS_START + name + FOOTNOTE_ADDRESS_END

/** Returns the name of the footnote that a line holds, or null for any other line. */
fun footnoteNameIn(lineText: String): String? {
    val match = footnoteMarker.find(lineText) ?: return null
    val (name) = match.destructured
    return name
}

/** Finds where the line of a footnote starts, or returns null when there is none. */
fun footnotePositionFor(address: String, fileText: String): Int? {
    val name = address.removeSurrounding(FOOTNOTE_ADDRESS_START, FOOTNOTE_ADDRESS_END)
    val lines = MarkdownLines(fileText)
    for (lineIndex in lines.indexesOutsideCode(isStartOfFile = true)) {
        val nameOnLine = footnoteNameIn(lines.unquotedTextOf(lineIndex)) ?: continue
        if (comparableNameOf(nameOnLine) == comparableNameOf(name)) return lines.all[lineIndex].start
    }
    return null
}
