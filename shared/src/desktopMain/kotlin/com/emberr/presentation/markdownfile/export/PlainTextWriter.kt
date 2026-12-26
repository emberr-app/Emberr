// Writes a Markdown file as plain text: the marks are gone, and lists and line breaks stay as they are written.
package com.emberr.presentation.markdownfile.export

import androidx.compose.ui.graphics.Color
import com.emberr.domain.importer.markdown.isSameAddress
import com.emberr.domain.textfile.MARKDOWN_FILE_ENDING
import com.emberr.presentation.markdownfile.editing.tableCellPiecesOf
import com.emberr.presentation.markdownfile.links.LinkTargets
import com.emberr.presentation.markdownfile.links.footnoteNameIn
import com.emberr.presentation.markdownfile.links.isFootnoteAddress
import com.emberr.presentation.markdownfile.links.isHeadingAddress
import com.emberr.presentation.markdownfile.links.linkDefinitionIn
import com.emberr.presentation.markdownfile.links.linkTargetsIn
import com.emberr.presentation.markdownfile.preview.MarkdownLines
import com.emberr.presentation.markdownfile.preview.MarkdownPreviewColors
import com.emberr.presentation.markdownfile.preview.bulletPrefix
import com.emberr.presentation.markdownfile.preview.calloutPrefix
import com.emberr.presentation.markdownfile.preview.checkboxPrefix
import com.emberr.presentation.markdownfile.preview.dividerLine
import com.emberr.presentation.markdownfile.preview.footnoteMarker
import com.emberr.presentation.markdownfile.preview.headingPrefix
import com.emberr.presentation.markdownfile.preview.numberedMarker
import com.emberr.presentation.markdownfile.preview.quotePrefix
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.markdownfile.sections.fileSectionsOf
import com.emberr.presentation.shared.editor.links.WEB_LINK_TAG

private const val TEXT_BETWEEN_CELLS = " | "
private const val EMAIL_ADDRESS_START = "mailto:"

/** The preview needs colors, but plain text has none. */
private val noColors = MarkdownPreviewColors(
    mutedText = Color.Unspecified,
    link = Color.Unspecified,
    codeBackground = Color.Unspecified,
    isDarkTheme = false
)

/** Returns the words of a Markdown file; the address behind a link's words follows them in brackets, if it is asked for. */
fun plainTextOfMarkdown(markdown: String, showsHiddenAddresses: Boolean = true): String {
    val linkTargets = linkTargetsIn(fileSectionsOf(markdown, isMarkdown = true).all)
    return PlainTextWriter(markdown, linkTargets, showsHiddenAddresses).write()
}

/** Writes one file; made for a single use. */
private class PlainTextWriter(
    markdown: String,
    private val linkTargets: LinkTargets,
    private val showsHiddenAddresses: Boolean
) {
    private val lines = MarkdownLines(markdown)
    private val writtenLines = mutableListOf<String>()
    private val asideClosingIndexes = mutableSetOf<Int>()

    /** Writes every line; the settings at the start of the file stay as they are. */
    fun write(): String {
        val firstLineIndex = lines.frontMatterEndIndex()
        for (lineIndex in 0 until firstLineIndex) writtenLines += textOf(lineIndex)
        var lineIndex = firstLineIndex
        while (lineIndex < lines.all.size) lineIndex = writeBlockAt(lineIndex)
        return writtenLines.joinToString("\n")
    }

    /** Writes the block that starts on a line and returns the line after it. */
    private fun writeBlockAt(lineIndex: Int): Int {
        val codeFence = lines.codeFenceAt(lineIndex)
        val asideClosingIndex = lines.asideClosingIndexFor(lineIndex)
        if (asideClosingIndex != null) asideClosingIndexes += asideClosingIndex
        return when {
            codeFence != null -> writeCode(lineIndex, openingFence = codeFence.groupValues[1])
            asideClosingIndex != null || lineIndex in asideClosingIndexes -> lineIndex + 1
            lines.isTableStart(lineIndex) -> writeTable(lineIndex)
            lines.isUnderlinedHeading(lineIndex) -> {
                writtenLines += wordsOf(textOf(lineIndex))
                lineIndex + 2
            }
            else -> {
                writtenLines += plainLineOf(textOf(lineIndex))
                lineIndex + 1
            }
        }
    }

    /** Writes the lines between two code fences as they are. */
    private fun writeCode(openingLineIndex: Int, openingFence: String): Int {
        val closingLineIndex = lines.closingFenceIndexFrom(openingLineIndex + 1, openingFence)
        for (lineIndex in openingLineIndex + 1 until closingLineIndex) writtenLines += textOf(lineIndex)
        return minOf(closingLineIndex + 1, lines.all.size)
    }

    /** Writes a line for each row of a table, without the "---" line. */
    private fun writeTable(headerLineIndex: Int): Int {
        val endIndex = lines.tableEndIndexFrom(headerLineIndex)
        writtenLines += plainRowOf(textOf(headerLineIndex))
        for (lineIndex in headerLineIndex + 2 until endIndex) writtenLines += plainRowOf(textOf(lineIndex))
        return endIndex
    }

    /** Puts the words of a row's cells on one line. */
    private fun plainRowOf(lineText: String): String =
        tableCellPiecesOf(lineText).joinToString(TEXT_BETWEEN_CELLS) { piece ->
            wordsOf(lineText.substring(piece.start, piece.end).trim().replace("\\|", "|"))
        }

    /** Returns a line without the marks at its start and around its words; a callout without a title gets its type's name. */
    private fun plainLineOf(lineText: String): String {
        val callout = calloutPrefix.find(lineText) ?: return plainInnerLineOf(lineText.replace(quotePrefix, ""))
        val title = lineText.substring(callout.value.length)
        val typeName = callout.groupValues[1].replaceFirstChar { character -> character.uppercase() }
        return if (title.isBlank()) typeName else wordsOf(title)
    }

    /** Returns a line that has no ">" marks; list marks, dividers and lines that give a link its address stay. */
    private fun plainInnerLineOf(lineText: String): String {
        if (dividerLine.matches(lineText) || linkDefinitionIn(lineText) != null) return lineText
        val heading = headingPrefix.find(lineText)
        if (heading != null) return wordsOf(lineText.substring(heading.value.length))
        val footnoteName = footnoteNameIn(lineText)
        if (footnoteName != null) return "[$footnoteName]: " + wordsOf(lineText.replace(footnoteMarker, ""))
        val listMark = listMarkOf(lineText)
        return listMark + wordsOf(lineText.substring(listMark.length))
    }

    /** Returns the "- ", "- [ ] " or "1. " that a line starts with, or nothing when it isn't a list item. */
    private fun listMarkOf(lineText: String): String {
        for (listPrefix in listOf(checkboxPrefix, bulletPrefix, numberedMarker)) {
            val match = listPrefix.find(lineText)
            if (match != null) return match.value
        }
        return ""
    }

    /** Returns text as the preview shows it, with "[1]" for a footnote's raised number and the addresses the preview hides. */
    private fun wordsOf(text: String): String {
        val shownText = tableCellPreviewOf(text, noColors, linkTargets, linkAddressOf = { destination -> destination }).shownText
        val words = StringBuilder(shownText.text)
        val links = shownText.getStringAnnotations(WEB_LINK_TAG, 0, shownText.length)
        for (link in links.sortedByDescending { link -> link.start }) {
            val linkWords = shownText.text.substring(link.start, link.end)
            if (isFootnoteAddress(link.item)) {
                words.insert(link.end, "]").insert(link.start, "[")
            } else if (showsHiddenAddresses && hidesAddress(linkWords, link.item)) {
                words.insert(link.end, " (${link.item.removePrefix(EMAIL_ADDRESS_START)})")
            }
        }
        return words.toString()
    }

    /** Whether a link's words don't tell where it leads; a note's name is enough, and headings in the same file need no address. */
    private fun hidesAddress(linkWords: String, address: String): Boolean {
        if (address.isEmpty() || isHeadingAddress(address)) return false
        val isNoteName = linkWords.substringBefore('#').trim() == address.removeSuffix(MARKDOWN_FILE_ENDING)
        return !isNoteName && !isSameAddress(linkWords, address)
    }

    /** Returns the text of a line. */
    private fun textOf(lineIndex: Int): String = lines.textOf(lines.all[lineIndex])
}
