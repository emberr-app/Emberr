package com.emberr.domain.util.export

const val MARKDOWN_EMPTY_LINE = "&nbsp;"

internal const val NON_BREAKING_SPACE = '\u00A0'
private val emptyLineMarkers = setOf(MARKDOWN_EMPTY_LINE, "&#160;", "&#xa0;", "<br>", "<br/>", "<br />")

object MarkdownEmptyLines {

    fun isEmptyLineMarker(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.lowercase() in emptyLineMarkers || (trimmed.isEmpty() && NON_BREAKING_SPACE in line)
    }

    fun withExtraBlankLinesMarked(markdown: String): String {
        val output = mutableListOf<String>()
        val codeFences = CodeFenceTracker()
        var hasContentAbove = false
        var blankLinesInARow = 0
        for (line in markdown.lines()) {
            if (!codeFences.isInsideCodeBlock && isBlankLine(line)) {
                if (blankLinesInARow == 0) output += line
                blankLinesInARow++
                continue
            }
            if (!codeFences.isInsideCodeBlock && hasContentAbove && blankLinesInARow > 1) {
                val indent = line.takeWhile { it == ' ' || it == '\t' }
                repeat(blankLinesInARow - 1) {
                    output += indent + MARKDOWN_EMPTY_LINE
                    output += ""
                }
            }
            codeFences.readLine(line)
            output += line
            hasContentAbove = true
            blankLinesInARow = 0
        }
        return output.joinToString("\n")
    }

    private fun isBlankLine(line: String): Boolean = line.all { it == ' ' || it == '\t' }
}
