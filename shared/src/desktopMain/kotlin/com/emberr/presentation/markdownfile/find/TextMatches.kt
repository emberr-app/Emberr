// Finds the searched words in the text you see, including the text inside tables.
package com.emberr.presentation.markdownfile.find

import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.PreviewTable
import com.emberr.presentation.markdownfile.preview.PreviewTableCell
import com.emberr.presentation.markdownfile.preview.ShownRange
import com.emberr.presentation.markdownfile.preview.SourceRange
import com.emberr.presentation.markdownfile.sections.FileSection

/** One place where the searched words are; pageOffset counts from the section's start, and shownRange from its table cell's start if it has one. */
data class TextMatch(
    val sectionId: String,
    val fileRange: SourceRange,
    val shownRange: ShownRange,
    val pageOffset: Int,
    val tableCell: PreviewTableCell? = null
)

/** Finds every match in a section from top to bottom, ignoring upper and lower case. */
fun textMatchesOf(
    query: String,
    section: FileSection,
    preview: MarkdownPreview,
    cellPreviewOf: (String) -> MarkdownPreview
): List<TextMatch> {
    if (query.isBlank()) return emptyList()
    val textMatches = shownRangesOf(query, preview.shownText.text).map { shownRange ->
        TextMatch(section.id, preview.rangeBehind(shownRange).movedBy(section.start), shownRange, pageOffset = shownRange.start)
    }
    val tableMatches = preview.tables.flatMap { table -> tableMatchesOf(query, section, table, preview.shownText.text, cellPreviewOf) }
    return (textMatches + tableMatches).sortedBy { match -> match.fileRange.start }
}

/** Finds the matches in a table's cells; each row takes up one line of the section's shown text. */
private fun tableMatchesOf(
    query: String,
    section: FileSection,
    table: PreviewTable,
    shownText: String,
    cellPreviewOf: (String) -> MarkdownPreview
): List<TextMatch> {
    val matches = mutableListOf<TextMatch>()
    var rowOffset = table.shownRange.start
    for (row in table.rows) {
        for (cell in row) matches += cellMatchesOf(query, section, cell, rowOffset, cellPreviewOf)
        rowOffset = shownText.indexOf('\n', rowOffset) + 1
    }
    return matches
}

/** Finds the matches in one cell. */
private fun cellMatchesOf(
    query: String,
    section: FileSection,
    cell: PreviewTableCell,
    rowOffset: Int,
    cellPreviewOf: (String) -> MarkdownPreview
): List<TextMatch> {
    if (cell.text.length < query.length) return emptyList()
    val cellPreview = cellPreviewOf(cell.text)
    return shownRangesOf(query, cellPreview.shownText.text).map { shownRange ->
        val fileRange = cellPreview.rangeBehind(shownRange).movedBy(section.start + cell.sourceRange.start)
        TextMatch(section.id, fileRange, shownRange, pageOffset = rowOffset, tableCell = cell)
    }
}

/** Finds where the words are in a text, without matches that overlap. */
private fun shownRangesOf(query: String, text: String): List<ShownRange> {
    val ranges = mutableListOf<ShownRange>()
    var start = text.indexOf(query, ignoreCase = true)
    while (start != -1) {
        val end = start + query.length
        ranges += ShownRange(start, end)
        start = text.indexOf(query, startIndex = end, ignoreCase = true)
    }
    return ranges
}

/** Finds the part of the written text behind shown words, ending at the last letter so a hidden marker after it stays out. */
private fun MarkdownPreview.rangeBehind(shownRange: ShownRange): SourceRange {
    val start = offsetMapping.transformedToOriginal(shownRange.start)
    val lastLetter = offsetMapping.transformedToOriginal(shownRange.end - 1)
    return SourceRange(start, lastLetter + 1)
}

/** Moves a range by a number of characters. */
private fun SourceRange.movedBy(distance: Int): SourceRange = SourceRange(start + distance, end + distance)
