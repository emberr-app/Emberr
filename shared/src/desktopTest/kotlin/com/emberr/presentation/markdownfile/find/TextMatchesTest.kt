// Checks that Find matches the text you see and knows where it is in the file.
package com.emberr.presentation.markdownfile.find

import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.markdownfile.preview.testPreviewColors
import com.emberr.presentation.markdownfile.sections.FileSection
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests which parts of a file a search finds. */
class TextMatchesTest {

    /** Words are found across hidden markers, and the marker after them stays out so typing over a match keeps it. */
    @Test
    fun hiddenMarkersDoNotMatter() {
        assertEquals(listOf("big** cat"), foundIn("# A **big** cat", "BIG cat"))
        assertEquals(listOf("big"), foundIn("- [ ] a **big**", "big"))
        assertEquals(emptyList(), foundIn("a **big** cat", "**"))
    }

    /** Table cells are searched too, in their place between the text above and below. */
    @Test
    fun tableCellsAreFoundInOrder() {
        val file = "cat 1\n\n| a | **cat** 2 |\n| --- | --- |\n| cat 3 | b |\n\ncat 4"
        val preview = markdownPreviewOf(file, testPreviewColors)
        val matches = textMatchesOf("cat", FileSection("0", 0, file), preview) { text -> tableCellPreviewOf(text, testPreviewColors) }

        assertEquals(listOf(null, "**cat** 2", "cat 3", null), matches.map { it.tableCell?.text })
        assertEquals(matches.map { it.pageOffset }.distinct().sorted(), matches.map { it.pageOffset })
    }

    /** Returns the parts of the file that a search finds. */
    private fun foundIn(file: String, query: String): List<String> {
        val section = FileSection("0", 0, file)
        val preview = markdownPreviewOf(file, testPreviewColors)
        return textMatchesOf(query, section, preview) { text -> tableCellPreviewOf(text, testPreviewColors) }
            .map { match -> file.substring(match.fileRange.start, match.fileRange.end) }
    }
}
