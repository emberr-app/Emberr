// Finds the heading that a link such as "#my-plans" leads to in the same file, and scrolls there.
package com.emberr.presentation.markdownfile.links

import androidx.compose.foundation.gestures.animateScrollBy
import com.emberr.domain.importer.markdown.percentDecode
import com.emberr.presentation.markdownfile.editing.lineEndFrom
import com.emberr.presentation.markdownfile.preview.MarkdownLines
import com.emberr.presentation.markdownfile.preview.headingPrefix
import com.emberr.presentation.markdownfile.sections.MarkdownFileState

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

/** Scrolls until the heading at a position is the given distance below the top of the page. */
suspend fun MarkdownFileState.scrollToHeading(position: Int, distanceFromTop: Float) {
    val section = sections.sectionAt(position)
    val field = fieldOnScreen(section.id) ?: return
    val headingRect = field.cursorRectInWindow(position - section.start) ?: return
    val page = pageCoordinates ?: return
    listState.animateScrollBy(page.windowToLocal(headingRect.topLeft).y - distanceFromTop)
}

/** Finds where the heading lines start, leaving out lines of code and the settings at the start of the file. */
private fun headingStartsIn(fileText: String): List<Int> {
    val lines = MarkdownLines(fileText)
    val headingStarts = mutableListOf<Int>()
    var lineIndex = lines.frontMatterEndIndex()
    while (lineIndex < lines.all.size) {
        val line = lines.all[lineIndex]
        val isCode = lines.codeFenceAt(lineIndex) != null
        val isHeading = headingPrefix.containsMatchIn(lines.textOf(line)) || lines.isUnderlinedHeading(lineIndex)
        if (!isCode && isHeading) headingStarts += line.start
        lineIndex = if (isCode) lines.blockEndIndexFrom(lineIndex) else lineIndex + 1
    }
    return headingStarts
}

/** Returns a heading's words without the "#" marks around them. */
private fun headingTextAt(headingStart: Int, fileText: String): String {
    val line = fileText.substring(headingStart, lineEndFrom(fileText, headingStart))
    return line.replace(headingPrefix, "").replace(closingHeadingMarks, "").trim()
}

/** Turns a heading's words into what links to it are written with: small letters, and dashes for spaces. */
private fun linkNameOf(headingText: String): String =
    headingText.lowercase().replace(charactersLeftOutOfLinks, "").replace(' ', '-')
