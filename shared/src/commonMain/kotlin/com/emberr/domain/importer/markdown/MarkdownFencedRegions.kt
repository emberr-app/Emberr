// Wraps parts of Markdown in marked code fences, so the parser keeps their inside whole for a separate pass.
package com.emberr.domain.importer.markdown

import com.emberr.domain.util.export.CodeFenceTracker
import com.emberr.domain.util.export.codeFenceFor

/** Wraps each region outside code blocks in a code fence marked with fenceLanguage, at the opening line's indent when keepsOpeningIndent; closingIndexOf gives a region's closing line, or null when the line opens none. */
internal fun withRegionsFenced(
    markdown: String,
    fenceLanguage: String,
    keepsOpeningIndent: Boolean,
    closingIndexOf: (lines: List<String>, openingIndex: Int) -> Int?
): String {
    val lines = markdown.lines()
    val output = mutableListOf<String>()
    val codeFences = CodeFenceTracker()
    var index = 0
    while (index < lines.size) {
        val line = lines[index]
        val closingIndex = if (codeFences.isInsideCodeBlock) null else closingIndexOf(lines, index)
        if (closingIndex != null) {
            val indent = if (keepsOpeningIndent) line.takeWhile { it == ' ' || it == '\t' } else ""
            val insideLines = lines.subList(index + 1, closingIndex)
            val fence = codeFenceFor(insideLines.joinToString("\n"))
            output += indent + fence + fenceLanguage
            output += insideLines
            output += indent + fence
            index = closingIndex
        } else {
            output += line
            codeFences.readLine(line)
        }
        index++
    }
    return output.joinToString("\n")
}
