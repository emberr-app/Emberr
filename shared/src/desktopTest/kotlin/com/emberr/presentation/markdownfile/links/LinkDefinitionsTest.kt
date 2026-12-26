// Checks that links whose address is on another line find it, and that other text in brackets stays as it is.
package com.emberr.presentation.markdownfile.links

import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.markdownfile.preview.testPreviewColors
import com.emberr.presentation.markdownfile.sections.fileSectionsOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests links written as "[my site][1]". */
class LinkDefinitionsTest {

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

        <aside>
        [aside]: https://a.b/aside
        ```
        [aside code]: https://a.b/code
        ```
        </aside>
    """.trimIndent()

    private val definitions = linkDefinitionsIn(fileSectionsOf(file, isMarkdown = true).all)

    /** The first address with a name counts, boxes count too, and code, footnotes and sentences give no address. */
    @Test
    fun addressesAreFound() {
        assertEquals("https://a.b/one", definitions.addressFor("1"))
        assertEquals("my plan.md", definitions.addressFor("my plan"))
        assertEquals("https://a.b/callout", definitions.addressFor("callout"))
        assertEquals("https://a.b/aside", definitions.addressFor("aside"))
        for (name in listOf("^2", "note", "code", "aside code")) assertEquals(null, definitions.addressFor(name), name)
    }

    /** Only brackets with a known name are hidden. */
    @Test
    fun onlyKnownNamesBecomeLinks() {
        assertEquals("a site b", shownTextOf("a [site][1] b"))
        assertEquals("my plan, My Plan", shownTextOf("[my plan], [My Plan][]"))
        assertEquals("[x] [site][9] 1", shownTextOf("[x] [site][9] [1]"))
        assertEquals("bold site", shownTextOf("[**bold** site][1]"))
        assertEquals("![site][1]", shownTextOf("![site][1]"))
    }

    /** A "---" right under an address stays a divider instead of making the address a heading. */
    @Test
    fun dividerUnderAnAddressStays() {
        val preview = markdownPreviewOf("[1]: https://a.b\n---", testPreviewColors)
        assertEquals(1, preview.drawnLines.size)
        assertEquals(0, preview.underlinedHeadings.size)
    }

    /** Returns what the preview shows for a line. */
    private fun shownTextOf(line: String): String = tableCellPreviewOf(line, testPreviewColors, definitions).shownText.text
}
