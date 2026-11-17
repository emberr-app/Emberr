package com.emberr.domain.importer.html

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PastedHtmlToMarkdownTest {

    @Test
    fun googleDocsStyledTextAndNestedListsBecomeMarkdown() {
        val copiedFromDocs = """
            <meta charset="utf-8"><b style="font-weight:normal;" id="docs-internal-guid-1">
            <p dir="ltr"><span style="font-weight:700;">Bold</span><span style="font-weight:400;"> and </span><span style="font-style:italic;">italic</span><span style="background-color:#ffff00;"> marked</span></p>
            <ul><li><p><span>First</span></p></li><li><p><span>Second</span></p><ul><li><p>Nested</p></li></ul></li></ul>
            </b>
        """.trimIndent()

        assertEquals(
            "**Bold** and *italic* ==marked==\n\n- First\n- Second\n    - Nested",
            PastedHtmlToMarkdown.markdownOf(copiedFromDocs)
        )
    }

    @Test
    fun aSimpleGridBecomesATableAndAMergedCellTableStaysAsLines() {
        val simpleGrid = "<table><tbody><tr><th>Item</th><th>Who</th></tr><tr><td><b>Fuel</b></td><td>Ben | Ana</td></tr></tbody></table>"
        val mergedCells = "<table><tr><td colspan=\"2\"><b>Title</b></td></tr><tr><td>a</td><td>b</td></tr></table>"

        assertEquals("| Item | Who |\n| --- | --- |\n| **Fuel** | Ben \\| Ana |", PastedHtmlToMarkdown.markdownOf(simpleGrid))
        assertEquals("**Title**\n\na | b", PastedHtmlToMarkdown.markdownOf(mergedCells))
    }

    @Test
    fun emptyLinesFromDocsAndWebPagesBecomeEmptyLineMarkersButTrailingOnesAreDropped() {
        val copiedFromDocs = "<b style=\"font-weight:normal;\" id=\"docs-internal-guid-2\"><p><span>Top</span></p><br><br><p><span>Bottom</span></p><br></b>"
        val copiedFromWebPage = "<p>Top</p><p><br></p><p>&nbsp;</p><div>Bottom<br><br></div>"

        assertEquals("Top\n\n&nbsp;\n\n&nbsp;\n\nBottom", PastedHtmlToMarkdown.markdownOf(copiedFromDocs))
        assertEquals("Top\n\n&nbsp;\n\n&nbsp;\n\nBottom", PastedHtmlToMarkdown.markdownOf(copiedFromWebPage))
    }

    @Test
    fun htmlWithoutFormattingIsLeftToThePlainPaste() {
        assertNull(PastedHtmlToMarkdown.markdownOf("<p>Just some text</p><p>and another line with ** stars</p>"))
    }

    @Test
    fun pastedHighlightsMatchTheNearestEmberrColorAndPageBackgroundsAreIgnored() {
        assertEquals("blue", PastedHighlightColors.nearestHighlightColorName("rgb(144, 202, 249)"))
        assertEquals("pink", PastedHighlightColors.nearestHighlightColorName("#f8bbd0"))
        assertEquals("green", PastedHighlightColors.nearestHighlightColorName("#00ff00"))
        assertNull(PastedHighlightColors.nearestHighlightColorName("#ffffff"))
        assertNull(PastedHighlightColors.nearestHighlightColorName("transparent"))
        assertNull(PastedHighlightColors.nearestHighlightColorName("rgba(255, 255, 0, 0)"))
    }
}
