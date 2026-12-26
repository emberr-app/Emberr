// Puts the rows of a PDF on pages.
package com.emberr.presentation.markdownfile.export.pdf.page

import org.apache.pdfbox.pdmodel.PDDocument

/** Writes the pages of one PDF. */
internal class PdfPages(private val document: PDDocument, private val links: PdfLinks) {

    private val pages = mutableListOf<PdfPage>()

    /** Fills as many pages as the rows need, or one empty page. */
    fun write(rows: List<PdfRow>) {
        var rowIndex = 0
        do {
            val firstRowIndex = firstShownRowFrom(rowIndex, rows)
            rowIndex = pageEndFrom(firstRowIndex, rows)
            writePage(rows.subList(firstRowIndex, rowIndex))
        } while (rowIndex < rows.size)
        for (page in pages) links.addTo(page)
    }

    /** Skips the empty room that a page would start with. */
    private fun firstShownRowFrom(rowIndex: Int, rows: List<PdfRow>): Int {
        var firstRowIndex = rowIndex
        while (firstRowIndex < rows.size && rows[firstRowIndex].isGap) firstRowIndex++
        return firstRowIndex
    }

    /** Returns the row after the last one that fits on a page; a heading moves to the next page with the text under it. */
    private fun pageEndFrom(firstRowIndex: Int, rows: List<PdfRow>): Int {
        var endIndex = firstRowIndex
        var height = 0f
        while (endIndex < rows.size && (endIndex == firstRowIndex || height + rows[endIndex].height <= PAGE_TEXT_HEIGHT)) {
            height += rows[endIndex].height
            endIndex++
        }
        if (endIndex == rows.size) return endIndex
        var lastFullIndex = endIndex
        while (lastFullIndex > firstRowIndex && rows[lastFullIndex - 1].staysWithNext) lastFullIndex--
        return if (lastFullIndex == firstRowIndex) endIndex else lastFullIndex
    }

    /** Draws the boxes of a page and then the rows over them. */
    private fun writePage(rows: List<PdfRow>) {
        val page = PdfPage(document)
        pages += page
        val tops = rows.runningFold(PAGE_MARGIN) { top, row -> top + row.height }
        for (box in rows.flatMap { row -> row.boxes }.distinct()) {
            val top = tops[rows.indexOfFirst { row -> box in row.boxes }]
            val bottom = tops[rows.indexOfLast { row -> box in row.boxes } + 1]
            page.drawBox(box, top, bottom - top)
        }
        for ((index, row) in rows.withIndex()) {
            row.draw(page, tops[index])
            if (row.lineStart != null) links.rememberPlace(row.lineStart, page, tops[index])
        }
        page.close()
    }
}
