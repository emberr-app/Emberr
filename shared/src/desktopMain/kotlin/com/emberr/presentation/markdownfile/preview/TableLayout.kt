// Works out how wide a table's columns are and how tall its rows get when text in a cell wraps.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.markdownfile.links.LinkDefinitions

private const val MOST_REMEMBERED_CELLS = 20_000
private const val LETTER_FOR_LINE_HEIGHT = "x"
internal val tableCellSidePadding = 10.dp
private val tableLineWidth = 1.dp
private val roomForCursor = 2.dp

/** The width of each column, and the height of each row and of a row with a single line of text, in sp. */
data class TableLayout(val columnWidths: List<Dp>, val rowHeights: List<Float>, val singleLineRowHeight: Float) {

    /** Returns how much taller a row is than one with a single line of text, in sp. */
    fun extraHeightOf(rowIndex: Int): Float = rowHeights[rowIndex] - singleLineRowHeight
}

/** Measures the text of table cells and remembers the sizes, so typing in one cell doesn't measure the others again. */
class TableMeasurer(
    private val textMeasurer: TextMeasurer,
    private val textStyle: TextStyle,
    private val colors: MarkdownPreviewColors,
    private val density: Density
) {
    /** What a cell looks like, which decides its size. */
    private data class CellLook(val text: String, val isHeader: Boolean)

    /** A cell in a column of a known width. */
    private data class CellInColumn(val look: CellLook, val textWidth: Int)

    private val fullWidthByLook = mutableMapOf<CellLook, Int>()
    private val heightByCell = mutableMapOf<CellInColumn, Int>()
    private val singleLineHeight = textMeasurer.measure(LETTER_FOR_LINE_HEIGHT, measuredStyle(isHeader = false)).size.height
    private val sidePaddingPx = with(density) { tableCellSidePadding.roundToPx() * 2 }

    private var measuredLinkDefinitions = LinkDefinitions()

    /** Fits a table into a width, or returns null while the width isn't known yet. */
    fun layoutOf(rows: List<List<PreviewTableCell>>, tableWidthPx: Int, linkDefinitions: LinkDefinitions): TableLayout? {
        useLinkDefinitions(linkDefinitions)
        val columnCount = rows.maxOf { row -> row.size }
        val lineWidthPx = with(density) { tableLineWidth.roundToPx() }
        val widthForColumns = tableWidthPx - lineWidthPx * (columnCount - 1)
        if (widthForColumns < columnCount) return null

        val looks = rows.mapIndexed { rowIndex, row -> row.map { cell -> CellLook(cell.text, isHeader = rowIndex == 0) } }
        val fullWidths = List(columnCount) { columnIndex -> fullWidthOfColumn(columnIndex, looks) }
        val columnWidths = columnWidthsFor(fullWidths, widthForColumns)
        val textHeights = looks.map { row -> textHeightOfRow(row, columnWidths) }
        val roomAroundText = tableRowRoom.above + tableRowRoom.below
        return with(density) {
            TableLayout(
                columnWidths = columnWidths.map { width -> width.toDp() },
                rowHeights = textHeights.map { height -> height.toSp().value + roomAroundText },
                singleLineRowHeight = singleLineHeight.toSp().value + roomAroundText
            )
        }
    }

    /** Forgets the measured sizes when a link's address was added or removed, because that hides or shows its markers. */
    private fun useLinkDefinitions(newDefinitions: LinkDefinitions) {
        if (newDefinitions == measuredLinkDefinitions) return
        measuredLinkDefinitions = newDefinitions
        fullWidthByLook.clear()
        heightByCell.clear()
    }

    /** Returns how wide a column must be to show all its text without wrapping; rows can have too few cells. */
    private fun fullWidthOfColumn(columnIndex: Int, looks: List<List<CellLook>>): Int {
        val looksInColumn = looks.mapNotNull { row -> row.getOrNull(columnIndex) }
        return looksInColumn.maxOf { look -> fullColumnWidthOf(look) }
    }

    /** Returns the height of the tallest text in a row. */
    private fun textHeightOfRow(row: List<CellLook>, columnWidths: List<Int>): Int =
        row.indices.maxOf { columnIndex -> textHeightOf(row[columnIndex], columnWidths[columnIndex]) }

    /** Returns how wide a column must be to show a cell's text on one line. */
    private fun fullColumnWidthOf(look: CellLook): Int {
        if (fullWidthByLook.size > MOST_REMEMBERED_CELLS) fullWidthByLook.clear()
        return fullWidthByLook.getOrPut(look) {
            val textWidth = textMeasurer.measure(shownTextOf(look), measuredStyle(look.isHeader), softWrap = false).size.width
            textWidth + sidePaddingPx + with(density) { roomForCursor.roundToPx() }
        }
    }

    /** Returns how tall a cell's text is once it is wrapped to fit its column. */
    private fun textHeightOf(look: CellLook, columnWidth: Int): Int {
        if (fullColumnWidthOf(look) <= columnWidth) return singleLineHeight
        if (heightByCell.size > MOST_REMEMBERED_CELLS) heightByCell.clear()
        val textWidth = maxOf(columnWidth - sidePaddingPx, 1)
        return heightByCell.getOrPut(CellInColumn(look, textWidth)) {
            textMeasurer.measure(
                text = shownTextOf(look),
                style = measuredStyle(look.isHeader),
                constraints = Constraints(maxWidth = textWidth)
            ).size.height
        }
    }

    /** Returns a cell's text without its hidden markers. */
    private fun shownTextOf(look: CellLook): AnnotatedString =
        tableCellPreviewOf(look.text, colors, measuredLinkDefinitions).shownText

    /** Returns the cell's text style with every line equally tall, like the lines that leave room for the table. */
    private fun measuredStyle(isHeader: Boolean): TextStyle = tableCellTextStyle(textStyle, isHeader).copy(
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Proportional, LineHeightStyle.Trim.None)
    )
}

/** Remembers the table measurer for the current font, text size and theme. */
@Composable
fun rememberTableMeasurer(colors: MarkdownPreviewColors): TableMeasurer {
    val textMeasurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.bodyLarge
    val density = LocalDensity.current
    return remember(textMeasurer, textStyle, colors, density) { TableMeasurer(textMeasurer, textStyle, colors, density) }
}

/** Gives the text style of a cell, which is heavier in the header. */
internal fun tableCellTextStyle(textStyle: TextStyle, isHeader: Boolean): TextStyle =
    textStyle.copy(fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal)

/** Shares a table's width: columns are equal until one needs more, and when not all text fits only the widest columns wrap. */
internal fun columnWidthsFor(fullWidths: List<Int>, tableWidth: Int): List<Int> {
    val fitsWithoutWrapping = fullWidths.sum() <= tableWidth
    var sharingColumns = fullWidths.indices.toList()
    var sharedWidth = tableWidth
    do {
        val equalWidth = sharedWidth / sharingColumns.size
        val columnsKeepingTheirWidth = sharingColumns.filter { column ->
            if (fitsWithoutWrapping) fullWidths[column] > equalWidth else fullWidths[column] < equalWidth
        }
        sharingColumns = sharingColumns - columnsKeepingTheirWidth.toSet()
        sharedWidth -= columnsKeepingTheirWidth.sumOf { column -> fullWidths[column] }
    } while (columnsKeepingTheirWidth.isNotEmpty())

    val equalWidth = sharedWidth / sharingColumns.size
    val leftOverPixels = sharedWidth % sharingColumns.size
    return fullWidths.mapIndexed { column, fullWidth ->
        val placeInSharing = sharingColumns.indexOf(column)
        when {
            placeInSharing == -1 -> fullWidth
            placeInSharing < leftOverPixels -> equalWidth + 1
            else -> equalWidth
        }
    }
}
