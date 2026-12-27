// Checks that the preview never loses track of which part of the file it shows.
package com.emberr.presentation.markdownfile.preview

import com.emberr.presentation.markdownfile.links.linkTargetsIn
import com.emberr.presentation.markdownfile.sections.fileSectionsOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Tests the shown text and how it maps to the file. */
class MarkdownPreviewReaderTest {

    /** Cursor positions only move forward together, on screen and in the file, or typing would land in the wrong place. */
    @Test
    fun cursorPositionsStayInOrder() {
        val files = listOf(
            markdownTestSample,
            "",
            "---\ntitle: Trip\n---\n# Heading",
            "<aside>\n```\n</aside>\nunclosed",
            "| a | b |\n| --- | --- |",
            "> [!note]\n> > nested\n> - [x] done",
            "> [!tip]\n> ```kotlin\n> val a = 1\n>\n> ```\n\n> ```\n> > b\n> ```\n> c",
            "> [!tip] a | b\n> | c |\n> |---|\n> | d |\n\n> | e |\n> |---|\n> f",
            "Title\n===\nSubtitle\n---\ntext",
            "[a] and [b][a]\n\n[a]: <https://a.b> \"Title\"",
            "# a[^1]\n\n[^1]: **note**"
        )
        for (file in files) {
            val linkTargets = linkTargetsIn(fileSectionsOf(file, isMarkdown = true).all)
            val preview = markdownPreviewOf(file, testPreviewColors, linkTargets = linkTargets)
            val shownPositions = (0..file.length).map { preview.offsetMapping.originalToTransformed(it) }
            val filePositions = (0..preview.shownText.length).map { preview.offsetMapping.transformedToOriginal(it) }

            assertEquals(shownPositions.sorted(), shownPositions)
            assertEquals(filePositions.sorted(), filePositions)
            assertTrue(shownPositions.last() == preview.shownText.length && filePositions.last() == file.length)
        }
    }

    /** The start of a shown line is where its words start in the file, or Home would jump to the line above. */
    @Test
    fun lineStartIsBehindItsMarkers() {
        val preview = markdownPreviewOf("a\n> - item", testPreviewColors)
        val shownLineBreak = preview.offsetMapping.originalToTransformed("a".length)

        assertEquals("a\n> - ".length, preview.offsetMapping.transformedToOriginal(shownLineBreak + 1))
    }

    /** A line break beside a list item's paragraph would show as an extra empty row. */
    @Test
    fun listItemsHaveNoLineBreaksAroundThem() {
        val shownText = markdownPreviewOf("a\n- one\n1. two\n\nb\nc", testPreviewColors).shownText

        assertEquals(2, shownText.paragraphStyles.size)
        assertEquals(2, shownText.text.count { it == '\n' })
    }

    /** Code in a quote shows only the ">" marks that belong to the code, and stays as typed when nothing closes it. */
    @Test
    fun codeInQuotesIsFound() {
        val preview = markdownPreviewOf("> > ```\n> > > a\n> > ```\n> b", testPreviewColors)
        assertEquals(listOf("> a"), preview.decorations.filterIsInstance<PreviewDecoration.CodeBox>().map { box -> box.code })

        val unclosedPreview = markdownPreviewOf("> ```\n> a\n\n```\nb\n```", testPreviewColors)
        assertEquals(listOf("b"), unclosedPreview.decorations.filterIsInstance<PreviewDecoration.CodeBox>().map { box -> box.code })
    }

    /** A table ends where the quote around it changes, and a callout's title is never a table's header. */
    @Test
    fun tablesInQuotesAreFound() {
        val file = "> [!tip] a | b\n> |---|---|\n> | c |\n> |---|\n> | d |\n> > | e |\n\n| f |\n|---|\n> | g |"
        val tables = markdownPreviewOf(file, testPreviewColors).tables
        assertEquals(listOf(listOf("c", "d"), listOf("f")), tables.map { table -> table.rows.map { row -> row.single().text } })
        for (cell in tables.flatMap { table -> table.rows.flatten() }) {
            assertEquals(cell.text, file.substring(cell.sourceRange.start, cell.sourceRange.end))
        }
    }

    /** Markers are hidden, also when they are nested or stand for a color. */
    @Test
    fun markersAreHidden() {
        val shownTextByFile = mapOf(
            "# A **bold** word" to "A bold word",
            "A **bold** title\n---" to "A bold title",
            "***both*** and __bold__ in snake_case_name" to "both and bold in snake_case_name",
            "[a link](https://emberr.app/a_(b)) and `**code**`" to "a link and **code**",
            """<mark class="blue">blue</mark> \*stars\*""" to "blue *stars*",
            "![](attachments/photo.png)" to "photo.png"
        )
        for ((file, shownText) in shownTextByFile) {
            val visibleText = markdownPreviewOf(file, testPreviewColors).shownText.text.filterNot { it == LINE_ROOM_CHARACTER }
            assertEquals(shownText, visibleText)
        }
    }
}
