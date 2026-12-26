// Writes a table in a PDF, whose rows can continue on the next page.
package com.emberr.presentation.markdownfile.export.pdf.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import com.emberr.domain.model.TextAlignment
import com.emberr.presentation.markdownfile.export.pdf.page.PdfPage
import com.emberr.presentation.markdownfile.export.pdf.page.PdfRowList
import com.emberr.presentation.markdownfile.export.pdf.page.lineHeightOf
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextLayout
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextLine
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextStyle
import com.emberr.presentation.markdownfile.preview.columnWidthsFor
import kotlin.math.ceil

private const val CELL_SIDE_PADDING = 7f
private const val CELL_EDGE_ROOM = 3f
private const val TABLE_LINE_WIDTH = 0.7f

/** A table's cells, with the header first; every row has as many cells as there are columns. */
internal class PdfTable(val rows: List<List<AnnotatedString>>, val alignments: List<TextAlignment>)

/** Adds tables to the rows of a PDF. */
internal class PdfTableWriter(private val rowList: PdfRowList, private val textLayout: PdfTextLayout, private val lineColor: Color) {

    /** The left edge and width of a column. */
    private class Column(val left: Float, val width: Float, val alignment: TextAlignment)

    /** Adds one table that is as wide as the text around it. */
    fun write(table: PdfTable, style: PdfTextStyle) {
        val columns = columnsOf(table, style)
        addHorizontalLine(columns, staysWithNext = true)
        for ((rowIndex, cells) in table.rows.withIndex()) {
            val rowStyle = if (rowIndex == 0) style.copy(isBold = true) else style
            addTableRow(cells, columns, rowStyle, isHeader = rowIndex == 0)
            addHorizontalLine(columns, staysWithNext = rowIndex == 0)
        }
    }

    /** Shares the width between the columns the same way the preview does. */
    private fun columnsOf(table: PdfTable, style: PdfTextStyle): List<Column> {
        val fullWidths = table.rows.first().indices.map { columnIndex ->
            val widestText = table.rows.withIndex().maxOf { (rowIndex, cells) ->
                textLayout.singleLineOf(cells[columnIndex], style.copy(isBold = rowIndex == 0)).width
            }
            ceil(widestText + CELL_SIDE_PADDING * 2).toInt()
        }
        var columnLeft = rowList.left
        return columnWidthsFor(fullWidths, rowList.width.toInt()).mapIndexed { columnIndex, width ->
            val column = Column(columnLeft, width.toFloat(), table.alignments.getOrElse(columnIndex) { TextAlignment.LEFT })
            columnLeft += width
            column
        }
    }

    /** Adds the lines of a row's cells one by one, so a long cell can continue on the next page; the header stays with the row below. */
    private fun addTableRow(cells: List<AnnotatedString>, columns: List<Column>, style: PdfTextStyle, isHeader: Boolean) {
        val linesByColumn = cells.mapIndexed { columnIndex, cell ->
            textLayout.linesOf(cell, style, maxWidth = columns[columnIndex].width - CELL_SIDE_PADDING * 2)
        }
        val lineHeight = lineHeightOf(style)
        addEdgeRoom(columns, isHeader)
        for (lineIndex in 0 until linesByColumn.maxOf { lines -> lines.size }) {
            rowList.addRow(lineHeight, staysWithNext = isHeader) { page, top ->
                drawColumnLines(page, columns, top, lineHeight)
                for ((columnIndex, column) in columns.withIndex()) {
                    val line = linesByColumn[columnIndex].getOrNull(lineIndex) ?: continue
                    page.drawText(line, textLeftOf(line, column), top, lineHeight, style.size)
                }
            }
        }
        addEdgeRoom(columns, isHeader)
    }

    /** Adds the room between a row's text and the lines above and below it. */
    private fun addEdgeRoom(columns: List<Column>, isHeader: Boolean) {
        rowList.addRow(CELL_EDGE_ROOM, staysWithNext = isHeader) { page, top -> drawColumnLines(page, columns, top, CELL_EDGE_ROOM) }
    }

    /** Adds the line above or below a row. */
    private fun addHorizontalLine(columns: List<Column>, staysWithNext: Boolean) {
        val left = columns.first().left
        val width = columns.last().left + columns.last().width - left
        rowList.addRow(TABLE_LINE_WIDTH, staysWithNext) { page, top -> page.fillArea(left, top, width, TABLE_LINE_WIDTH, lineColor) }
    }

    /** Draws the lines beside every column over a part of a row's height. */
    private fun drawColumnLines(page: PdfPage, columns: List<Column>, top: Float, height: Float) {
        for (column in columns) page.fillArea(column.left, top, TABLE_LINE_WIDTH, height, lineColor)
        val right = columns.last().left + columns.last().width
        page.fillArea(right - TABLE_LINE_WIDTH, top, TABLE_LINE_WIDTH, height, lineColor)
    }

    /** Returns where a line of text starts in its column. */
    private fun textLeftOf(line: PdfTextLine, column: Column): Float = when (column.alignment) {
        TextAlignment.CENTER -> column.left + (column.width - line.width) / 2
        TextAlignment.RIGHT -> column.left + column.width - CELL_SIDE_PADDING - line.width
        else -> column.left + CELL_SIDE_PADDING
    }
}
