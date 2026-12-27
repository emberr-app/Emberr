// Checks that links whose address is on another line find it, and that other text in brackets stays as it is.
package com.emberr.presentation.markdownfile.links

import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.markdownfile.preview.testPreviewColors
import com.emberr.presentation.markdownfile.preview.writtenMarkdownPreviewOf
import com.emberr.presentation.markdownfile.sections.fileSectionsOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests links written as "[my site][1]". */
class LinkTargetsTest {

    private val file = """
        Some words

        [1]: https://a.b/one "Title"
        [My  Plan]: <my plan.md>
        [1]: https://a.b/two
        [^2]: a footnote
        [note]: more than one word

        ```
        [code]: https://a.b/code
        ```

        > [!note] Links
        > [callout]: https://a.b/callout
        > ```
        > [callout code]: https://a.b/code
        > ```

        <aside>
        [aside]: https://a.b/aside
        ```
        [aside code]: https://a.b/code
        ```
        </aside>
    """.trimIndent()

    private val linkTargets = linkTargetsIn(fileSectionsOf(file, isMarkdown = true).all)

    /** The first address with a name counts, boxes count too, and code, footnotes and sentences give no address. */
    @Test
    fun addressesAreFound() {
        assertEquals("https://a.b/one", linkTargets.addressFor("1"))
        assertEquals("my plan.md", linkTargets.addressFor("my plan"))
        assertEquals("https://a.b/callout", linkTargets.addressFor("callout"))
        assertEquals("https://a.b/aside", linkTargets.addressFor("aside"))
        for (name in listOf("^2", "note", "code", "aside code", "callout code")) assertEquals(null, linkTargets.addressFor(name), name)
    }

    /** Only brackets with a known name are hidden. */
    @Test
    fun onlyKnownNamesBecomeLinks() {
        assertEquals("a site b", shownTextOf("a [site][1] b"))
        assertEquals("my plan, My Plan", shownTextOf("[my plan], [My Plan][]"))
        assertEquals("[x] [site][9] 1", shownTextOf("[x] [site][9] [1]"))
        assertEquals("bold site", shownTextOf("[**bold** site][1]"))
        assertEquals("site 1 ![site][9]", shownTextOf("![site][1] ![][1] ![site][9]"))
        assertEquals("badge", shownTextOf("[![badge][1]][my plan]"))
    }

    /** Text shown as written keeps every mark, and colors whole links without making them open. */
    @Test
    fun writtenTextOnlyColorsLinks() {
        val text = "# A **[site](https://a.b)** b\n`[c](d.md)` [x] [e][1]\n\nhttps://a.b/f\n> [2]: <my plan.md>\n"
        val shownText = writtenMarkdownPreviewOf(text, testPreviewColors, linkTargets).shownText
        assertEquals(text, shownText.text)
        val coloredParts = shownText.spanStyles.sortedBy { style -> style.start }.map { style -> text.substring(style.start, style.end) }
        assertEquals(listOf("[site](https://a.b)", "[e][1]", "https://a.b/f", "<my plan.md>"), coloredParts)
        assertEquals(0, shownText.getStringAnnotations(0, text.length).size)
    }

    /** A section of written text can start inside code, whose closing fence must not hide the addresses below it. */
    @Test
    fun addressesBelowCutCodeAreFound() {
        val sections = fileSectionsOf("last line of code\n```\n[1]: https://a.b", isMarkdown = false).all
        assertEquals("https://a.b", linkTargetsIn(sections, includesCode = true).addressFor("1"))
    }

    /** A "---" right under an address or a picture stays a divider instead of making the line a heading. */
    @Test
    fun dividerUnderAnAddressOrPictureStays() {
        for (line in listOf("[1]: https://a.b", "![site][1]")) {
            val preview = markdownPreviewOf("$line\n---", testPreviewColors, linkTargets = linkTargets)
            assertEquals(1, preview.drawnLines.size, line)
            assertEquals(0, preview.underlinedHeadings.size, line)
        }
    }

    /** Returns what the preview shows for a line. */
    private fun shownTextOf(line: String): String = tableCellPreviewOf(line, testPreviewColors, linkTargets).shownText.text
}
