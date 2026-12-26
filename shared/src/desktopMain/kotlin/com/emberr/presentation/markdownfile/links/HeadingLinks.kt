// Finds the heading that a link such as "#my-plans" leads to in the same file.
package com.emberr.presentation.markdownfile.links

import com.emberr.domain.importer.markdown.percentDecode
import com.emberr.presentation.markdownfile.editing.lineEndFrom
import com.emberr.presentation.markdownfile.preview.MarkdownLines
import com.emberr.presentation.markdownfile.preview.headingPrefix

private const val HEADING_ADDRESS_START = "#"
private const val OBSIDIAN_BLOCK_ADDRESS_START = "#^"
private val closingHeadingMarks = Regex("""[ \t]+#+[ \t]*$""")
private val charactersLeftOutOfLinks = Regex("""[^\p{L}\p{M}\p{N}\p{Pc}\- ]""")

/** Whether an address leads to a heading in the same file. */
fun isHeadingAddress(address: String): Boolean =
    address.length > HEADING_ADDRESS_START.length &&
        address.startsWith(HEADING_ADDRESS_START) &&
        !address.startsWith(OBSIDIAN_BLOCK_ADDRESS_START)

/** Finds where a heading's line starts, or returns null when there is none; repeated headings end with "-1", "-2" and so on. */
fun headingPositionFor(address: String, fileText: String, shownTextOf: (headingText: String) -> String): Int? {
    val wantedName = linkNameOf(percentDecode(address.removePrefix(HEADING_ADDRESS_START)).trim())
    val useCountByName = mutableMapOf<String, Int>()
    for (headingStart in headingStartsIn(fileText)) {
        val name = linkNameOf(shownTextOf(headingTextAt(headingStart, fileText)))
        val earlierUseCount = useCountByName[name] ?: 0
        useCountByName[name] = earlierUseCount + 1
        val uniqueName = if (earlierUseCount == 0) name else "$name-$earlierUseCount"
        if (uniqueName == wantedName) return headingStart
    }
    return null
}

/** Finds where the heading lines start, leaving out lines of code and the settings at the start of the file. */
private fun headingStartsIn(fileText: String): List<Int> {
    val lines = MarkdownLines(fileText)
    return lines.indexesOutsideCode(isStartOfFile = true)
        .filter { lineIndex ->
            headingPrefix.containsMatchIn(lines.textOf(lines.all[lineIndex])) || lines.isUnderlinedHeading(lineIndex)
        }
        .map { lineIndex -> lines.all[lineIndex].start }
}

/** Returns a heading's words without the "#" marks around them. */
private fun headingTextAt(headingStart: Int, fileText: String): String {
    val line = fileText.substring(headingStart, lineEndFrom(fileText, headingStart))
    return line.replace(headingPrefix, "").replace(closingHeadingMarks, "").trim()
}

/** Turns a heading's words into what links to it are written with: small letters, and dashes for spaces. */
private fun linkNameOf(headingText: String): String =
    headingText.lowercase().replace(charactersLeftOutOfLinks, "").replace(' ', '-')
