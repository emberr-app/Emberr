// Splits Markdown into lines and finds where its blocks, such as code, tables and callouts, start and end.
package com.emberr.presentation.markdownfile.preview

import com.emberr.domain.importer.markdown.FrontMatter
import com.emberr.domain.util.export.ASIDE_CLOSING_TAG
import com.emberr.domain.util.export.ASIDE_OPENING_TAG
import com.emberr.presentation.markdownfile.links.linkDefinitionIn
import com.emberr.presentation.markdownfile.pictures.looksLikePictureLine

/** The lines of a text from a start position on, which must be where a block starts; every end index is the line after the last one. */
internal class MarkdownLines(private val source: String, start: Int = 0) {

    val all: List<SourceRange> = linesFrom(source, start)

    /** Returns the text in the range. */
    fun textOf(range: SourceRange): String = source.substring(range.start, range.end)

    /** Returns a line's text without the ">" marks at its start. */
    fun unquotedTextOf(lineIndex: Int): String = textOf(all[lineIndex]).replace(quotePrefix, "")

    /** Returns the line after the block that starts on a line. */
    fun blockEndIndexFrom(lineIndex: Int): Int {
        val codeFence = codeFenceAt(lineIndex)
        val asideClosingIndex = asideClosingIndexFor(lineIndex)
        return when {
            codeFence != null -> minOf(closingFenceIndexFrom(lineIndex + 1, codeFence.groupValues[1]) + 1, all.size)
            asideClosingIndex != null -> asideEndIndexFrom(lineIndex, asideClosingIndex)
            isTableStart(lineIndex) -> tableEndIndexFrom(lineIndex)
            isQuoteLine(lineIndex) -> quoteEndIndexFrom(lineIndex)
            isUnderlinedHeading(lineIndex) -> lineIndex + 2
            else -> lineIndex + 1
        }
    }

    /** Whether a box starts on a line: code, a callout, a quote, the plain box or the settings at the start of the file. */
    fun isBoxStart(lineIndex: Int): Boolean {
        val isFrontMatter = all[lineIndex].start == 0 && frontMatterEndIndex() > 0
        val isQuote = isQuoteLine(lineIndex) && !isTableStart(lineIndex)
        return isFrontMatter || isQuote || codeFenceAt(lineIndex) != null || asideClosingIndexFor(lineIndex) != null
    }

    /** Returns how many characters the settings at the start of the file take up, which is 0 when there are none. */
    fun frontMatterLength(): Int = source.length - FrontMatter.split(source).body.length

    /** Returns the line after the settings at the start of the file, or the first line when there are none. */
    fun frontMatterEndIndex(): Int {
        val length = frontMatterLength()
        if (length == 0) return 0
        return if (source[length - 1] == '\n') all.indexOfFirst { line -> line.start == length } else all.size
    }

    /** Returns the lines that aren't in a code block or in the settings at the start of the file. */
    fun indexesOutsideCode(isStartOfFile: Boolean): List<Int> {
        val indexes = mutableListOf<Int>()
        var lineIndex = if (isStartOfFile) frontMatterEndIndex() else 0
        while (lineIndex < all.size) {
            if (codeFenceAt(lineIndex) != null) {
                lineIndex = blockEndIndexFrom(lineIndex)
            } else {
                indexes += lineIndex
                lineIndex++
            }
        }
        return indexes
    }

    /** Finds the fence that opens a code block on the line, if there is one. */
    fun codeFenceAt(lineIndex: Int): MatchResult? = codeFenceStart.find(textOf(all[lineIndex]))

    /** Finds the closing fence at or below a line, or the end of the text when the code block isn't closed. */
    fun closingFenceIndexFrom(firstCodeLineIndex: Int, openingFence: String): Int {
        var lineIndex = firstCodeLineIndex
        while (lineIndex < all.size && !closesCodeBlock(lineIndex, openingFence)) lineIndex++
        return lineIndex
    }

    /** Finds the closing tag of the aside that opens on a line, or returns null when none opens there or another box opens first. */
    fun asideClosingIndexFor(openingLineIndex: Int): Int? {
        if (!isAsideTag(openingLineIndex, ASIDE_OPENING_TAG)) return null
        for (lineIndex in openingLineIndex + 1 until all.size) {
            if (isAsideTag(lineIndex, ASIDE_CLOSING_TAG)) return lineIndex
            if (isAsideTag(lineIndex, ASIDE_OPENING_TAG)) return null
        }
        return null
    }

    /** Whether a table starts here: a row with "|" and a "---" line with as much under it. */
    fun isTableStart(lineIndex: Int): Boolean {
        val delimiterLine = all.getOrNull(lineIndex + 1) ?: return false
        if ('|' !in textOf(all[lineIndex])) return false
        val delimiterText = textOf(delimiterLine)
        return '|' in delimiterText && tableDelimiterLine.matches(delimiterText)
    }

    /** Returns the line after a table's last row. */
    fun tableEndIndexFrom(headerLineIndex: Int): Int {
        var lineIndex = headerLineIndex + 2
        while (lineIndex < all.size && '|' in textOf(all[lineIndex])) lineIndex++
        return lineIndex
    }

    /** Whether the line starts with ">". */
    fun isQuoteLine(lineIndex: Int): Boolean = source.startsWith(">", all[lineIndex].start)

    /** Returns the line after the quoted lines that follow each other from a line on. */
    fun quoteEndIndexFrom(firstLineIndex: Int): Int {
        var lineIndex = firstLineIndex
        while (lineIndex < all.size && isQuoteLine(lineIndex)) lineIndex++
        return lineIndex
    }

    /** Whether a line is the title of a heading with "===" or "---" under it. */
    fun isUnderlinedHeading(lineIndex: Int): Boolean {
        val lineBelow = all.getOrNull(lineIndex + 1) ?: return false
        return headingUnderline.matches(textOf(lineBelow)) && canBeUnderlinedHeading(textOf(all[lineIndex]))
    }

    /** Returns the line after an aside, which is later when unclosed code inside it runs past its closing tag. */
    private fun asideEndIndexFrom(openingLineIndex: Int, closingLineIndex: Int): Int {
        var lineIndex = openingLineIndex + 1
        while (lineIndex < closingLineIndex) lineIndex = blockEndIndexFrom(lineIndex)
        return if (lineIndex == closingLineIndex) closingLineIndex + 1 else lineIndex
    }

    /** Whether the line holds only the given aside tag. */
    private fun isAsideTag(lineIndex: Int, tag: String): Boolean =
        textOf(all[lineIndex]).trim().equals(tag, ignoreCase = true)

    /** Whether the line holds only a fence at least as long as the one that opened the code block. */
    private fun closesCodeBlock(lineIndex: Int, openingFence: String): Boolean {
        val lineText = textOf(all[lineIndex]).trim()
        return lineText.length >= openingFence.length && lineText.all { character -> character == openingFence.first() }
    }
}

/** Whether "===" or "---" under a line makes it a heading, which it doesn't under empty lines and other kinds of blocks. */
internal fun canBeUnderlinedHeading(lineText: String): Boolean {
    val otherLineStarts = listOf(headingPrefix, bulletPrefix, numberedMarker, codeFenceStart, footnoteMarker, indentedText)
    val isOtherBlock = otherLineStarts.any { lineStart -> lineStart.containsMatchIn(lineText) } ||
        lineText.trimStart().startsWith("<") ||
        lineText.startsWith(">") ||
        headingUnderline.matches(lineText) ||
        dividerLine.matches(lineText) ||
        linkDefinitionIn(lineText) != null ||
        looksLikePictureLine(lineText)
    return lineText.isNotBlank() && !isOtherBlock
}

/** Splits the text into lines without their line breaks. */
private fun linesFrom(source: String, start: Int): List<SourceRange> {
    val lines = mutableListOf<SourceRange>()
    var lineStart = start
    while (true) {
        val lineBreak = source.indexOf('\n', lineStart)
        if (lineBreak == -1) break
        lines += SourceRange(lineStart, lineBreak)
        lineStart = lineBreak + 1
    }
    lines += SourceRange(lineStart, source.length)
    return lines
}
