// Adds, removes and aligns the rows and columns in a Markdown table's text, leaving the other cells as written.
package com.emberr.presentation.markdownfile.editing

import com.emberr.domain.model.TextAlignment
import com.emberr.presentation.markdownfile.preview.PreviewTable
import com.emberr.presentation.markdownfile.preview.SourceRange
import com.emberr.presentation.markdownfile.preview.quoteMarksOf

private const val DELIMITER_LINE_INDEX = 1
private const val EMPTY_CELL = "   "
private const val DELIMITER_CELL = " --- "

/** Finds the text between the "|" marks of a table line, leaving out the ">" marks of a quote and keeping escaped "|" marks in their cell. */
fun tableCellPiecesOf(line: String): List<SourceRange> {
    val pieces = mutableListOf<SourceRange>()
    var pieceStart = quoteMarksOf(line).length
    for (index in line.indices) {
        val isSeparator = line[index] == '|' && (index == 0 || line[index - 1] != '\\')
        if (!isSeparator) continue
        pieces += SourceRange(pieceStart, index)
        pieceStart = index + 1
    }
    pieces += SourceRange(pieceStart, line.length)
    if (pieces.size > 1 && line.substring(pieces.first().start, pieces.first().end).isBlank()) pieces.removeAt(0)
    if (pieces.size > 1 && line.substring(pieces.last().start, pieces.last().end).isBlank()) pieces.removeAt(pieces.lastIndex)
    return pieces
}

/** Adds an empty row under a row, where row 0 is the header. */
fun tableWithRowBelow(table: PreviewTable, rowIndex: Int): String {
    val lines = table.sourceText.split("\n").toMutableList()
    val emptyRow = quoteMarksOf(table.sourceText) + "|" + "$EMPTY_CELL|".repeat(table.columnCount)
    lines.add(maxOf(lineIndexOfRow(rowIndex), DELIMITER_LINE_INDEX) + 1, emptyRow)
    return lines.joinToString("\n")
}

/** Removes a row under the header. */
fun tableWithoutRow(table: PreviewTable, rowIndex: Int): String {
    val lines = table.sourceText.split("\n").toMutableList()
    lines.removeAt(lineIndexOfRow(rowIndex))
    return lines.joinToString("\n")
}

/** Returns what is left when a table is deleted: an empty line, which stays in the quote the table was in. */
fun textWithoutTable(table: PreviewTable): String = quoteMarksOf(table.sourceText)

/** Adds an empty column so that it ends up at the given index. */
fun tableWithColumnAt(table: PreviewTable, columnIndex: Int): String =
    table.sourceText.split("\n").mapIndexed { lineIndex, line ->
        lineWithCellAt(line, columnIndex, if (lineIndex == DELIMITER_LINE_INDEX) DELIMITER_CELL else EMPTY_CELL)
    }.joinToString("\n")

/** Removes a column from every line, including the "---" line. */
fun tableWithoutColumn(table: PreviewTable, columnIndex: Int): String =
    table.sourceText.split("\n").joinToString("\n") { line -> lineWithoutCell(line, columnIndex) }

/** Reads how each column is aligned from the colons in the "---" line. */
fun columnAlignmentsIn(delimiterLine: String): List<TextAlignment> =
    tableCellPiecesOf(delimiterLine).map { piece ->
        val delimiter = delimiterLine.substring(piece.start, piece.end).trim()
        val isOpenedByColon = delimiter.startsWith(':')
        val isClosedByColon = delimiter.endsWith(':')
        when {
            isOpenedByColon && isClosedByColon -> TextAlignment.CENTER
            isClosedByColon -> TextAlignment.RIGHT
            else -> TextAlignment.LEFT
        }
    }

/** Returns the text of each cell of a table line, without the spaces around it. */
fun tableCellTextsOf(line: String): List<String> =
    tableCellPiecesOf(line).map { piece -> line.substring(piece.start, piece.end).trim().replace("\\|", "|") }

/** Aligns a column by changing only its part of the "---" line; left needs no colon, because it is the default. */
fun tableWithColumnAligned(table: PreviewTable, columnIndex: Int, alignment: TextAlignment): String {
    val lines = table.sourceText.split("\n").toMutableList()
    val writtenLine = lines[DELIMITER_LINE_INDEX]
    val isColumnMissing = columnIndex >= tableCellPiecesOf(writtenLine).size
    val line = if (isColumnMissing) lineWithCellAt(writtenLine, columnIndex, DELIMITER_CELL) else writtenLine
    val piece = tableCellPiecesOf(line)[columnIndex]
    val writtenDelimiter = line.substring(piece.start, piece.end)
    val dashes = writtenDelimiter.filter { character -> character == '-' }
    val newDelimiter = when (alignment) {
        TextAlignment.CENTER -> ":$dashes:"
        TextAlignment.RIGHT -> "$dashes:"
        else -> dashes
    }
    lines[DELIMITER_LINE_INDEX] = line.replaceRange(piece.start, piece.end, writtenDelimiter.replace(writtenDelimiter.trim(), newDelimiter))
    return lines.joinToString("\n")
}

/** Skips the "---" line that sits between the header and the other rows. */
private fun lineIndexOfRow(rowIndex: Int): Int = if (rowIndex == 0) 0 else rowIndex + 1

/** Adds a cell to one line, filling in missing cells when the line is shorter than the table. */
private fun lineWithCellAt(line: String, columnIndex: Int, newCell: String): String {
    val pieces = tableCellPiecesOf(line)
    if (columnIndex < pieces.size) {
        val insertPosition = pieces[columnIndex].start
        val openingMark = if (insertPosition == quoteMarksOf(line).length) "|" else ""
        return line.replaceRange(insertPosition, insertPosition, "$openingMark$newCell|")
    }
    val missingCellCount = columnIndex - pieces.size + 1
    val textUpToLastCell = line.substring(0, pieces.last().end)
    return "$textUpToLastCell|" + "$newCell|".repeat(missingCellCount)
}

/** Removes a cell and one of the marks beside it from one line. */
private fun lineWithoutCell(line: String, columnIndex: Int): String {
    val piece = tableCellPiecesOf(line).getOrNull(columnIndex) ?: return line
    val quoteMarks = quoteMarksOf(line)
    val shortenedLine = when {
        piece.end < line.length -> line.removeRange(piece.start, piece.end + 1)
        piece.start > quoteMarks.length -> line.removeRange(piece.start - 1, piece.end)
        else -> quoteMarks
    }
    if ('|' in shortenedLine) return shortenedLine
    return quoteMarks + "|" + shortenedLine.removePrefix(quoteMarks) + "|"
}
