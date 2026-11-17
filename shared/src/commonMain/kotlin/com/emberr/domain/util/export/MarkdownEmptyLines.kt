package com.emberr.domain.util.export

const val MARKDOWN_EMPTY_LINE = "&nbsp;"

private const val NON_BREAKING_SPACE = ' '
private val emptyLineMarkers = setOf(MARKDOWN_EMPTY_LINE, "&#160;", "&#xa0;", "<br>", "<br/>", "<br />")
private val codeFenceOpening = Regex("^ {0,3}(`{3,}|~{3,})")

object MarkdownEmptyLines {

    fun isEmptyLineMarker(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.lowercase() in emptyLineMarkers || (trimmed.isEmpty() && NON_BREAKING_SPACE in line)
    }

    fun withExtraBlankLinesMarked(markdown: String): String {
        val output = mutableListOf<String>()
        var openFence: String? = null
        var hasContentAbove = false
        var blankLinesInARow = 0
        for (line in markdown.lines()) {
            if (openFence == null && isBlankLine(line)) {
                if (blankLinesInARow == 0) output += line
                blankLinesInARow++
                continue
            }
            if (openFence == null) {
                if (hasContentAbove && blankLinesInARow > 1) {
                    val indent = line.takeWhile { it == ' ' || it == '\t' }
                    repeat(blankLinesInARow - 1) {
                        output += indent + MARKDOWN_EMPTY_LINE
                        output += ""
                    }
                }
                val fenceOpening = codeFenceOpening.find(line)?.groupValues?.get(1)
                if (fenceOpening != null) openFence = fenceOpening
            } else if (closesFence(line, openFence)) {
                openFence = null
            }
            output += line
            hasContentAbove = true
            blankLinesInARow = 0
        }
        return output.joinToString("\n")
    }

    private fun isBlankLine(line: String): Boolean = line.all { it == ' ' || it == '\t' || it == '\r' }

    private fun closesFence(line: String, openFence: String): Boolean {
        val trimmed = line.trim()
        return trimmed.length >= openFence.length && trimmed.all { it == openFence.first() }
    }
}
