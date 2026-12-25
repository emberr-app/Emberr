// Finds the searched words in the text you see, including the text inside tables.
package com.emberr.presentation.markdownfile.find

import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.PreviewTable
import com.emberr.presentation.markdownfile.preview.PreviewTableCell
import com.emberr.presentation.markdownfile.preview.ShownRange
import com.emberr.presentation.markdownfile.preview.SourceRange

/** One place where the searched words are; in a table, shownRange counts from the start of the cell's own text. */
data class TextMatch(
    val fileRange: SourceRange,
    val shownRange: ShownRange,
    val pageOffset: Int,
    val tableCell: PreviewTableCell? = null
)

/** Finds every match from the top of the file to the bottom, ignoring upper and lower case. */
fun textMatchesOf(query: String, preview: MarkdownPreview, cellPreviewOf: (String) -> MarkdownPreview): List<TextMatch> {
    if (query.isBlank()) return emptyList()
    val textMatches = shownRangesOf(query, preview.shownText.text).map { shownRange ->
        TextMatch(preview.fileRangeOf(shownRange), shownRange, pageOffset = shownRange.start)
    }
    val tableMatches = preview.tables.flatMap { table -> tableMatchesOf(query, table, preview.shownText.text, cellPreviewOf) }
    return (textMatches + tableMatches).sortedBy { match -> match.fileRange.start }
}

/** Finds the matches in a table's cells; each row takes up one line of the page's text. */
private fun tableMatchesOf(
    query: String,
    table: PreviewTable,
    pageText: String,
    cellPreviewOf: (String) -> MarkdownPreview
): List<TextMatch> {
    val matches = mutableListOf<TextMatch>()
    var rowOffset = table.shownRange.start
    for (row in table.rows) {
        for (cell in row) matches += cellMatchesOf(query, cell, rowOffset, cellPreviewOf)
        rowOffset = pageText.indexOf('\n', rowOffset) + 1
    }
    return matches
}

/** Finds the matches in one cell. */
private fun cellMatchesOf(
    query: String,
    cell: PreviewTableCell,
    rowOffset: Int,
    cellPreviewOf: (String) -> MarkdownPreview
): List<TextMatch> {
    if (cell.text.length < query.length) return emptyList()
    val cellPreview = cellPreviewOf(cell.text)
    return shownRangesOf(query, cellPreview.shownText.text).map { shownRange ->
        val rangeInCell = cellPreview.fileRangeOf(shownRange)
        val fileRange = SourceRange(cell.sourceRange.start + rangeInCell.start, cell.sourceRange.start + rangeInCell.end)
        TextMatch(fileRange, shownRange, pageOffset = rowOffset, tableCell = cell)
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

/** Finds the part of the file behind shown words, ending at the last letter so a hidden marker after it stays out. */
private fun MarkdownPreview.fileRangeOf(shownRange: ShownRange): SourceRange {
    val start = offsetMapping.transformedToOriginal(shownRange.start)
    val lastLetter = offsetMapping.transformedToOriginal(shownRange.end - 1)
    return SourceRange(start, lastLetter + 1)
}
