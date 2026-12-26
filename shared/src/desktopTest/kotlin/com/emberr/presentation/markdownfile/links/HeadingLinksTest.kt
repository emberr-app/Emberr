// Checks that links to headings lead to the right line, written the way GitHub writes them.
package com.emberr.presentation.markdownfile.links

import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.markdownfile.preview.testPreviewColors
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests which heading a link finds. */
class HeadingLinksTest {

    /** Formatting, punctuation and accents follow GitHub's rules, and a repeated heading is reached with a number. */
    @Test
    fun linksFindTheirHeading() {
        val file = "# How to **use** it?\n\n## Setup\n\n## Über uns & more ##\n\n### Setup"

        assertEquals("# How to **use** it?", headingFoundIn(file, "#how-to-use-it"))
        assertEquals("## Setup", headingFoundIn(file, "#setup"))
        assertEquals("### Setup", headingFoundIn(file, "#setup-1"))
        assertEquals("## Über uns & more ##", headingFoundIn(file, "#%C3%BCber-uns--more"))
        assertEquals("# How to **use** it?", headingFoundIn(file, "#How to use it?"))
        assertEquals("Trip", headingFoundIn("- item\n---\nTrip\n===", "#trip"))
        assertEquals(null, headingFoundIn(file, "#missing"))
    }

    /** A "#" line in code is a comment, not a heading. */
    @Test
    fun commentsInCodeAreNotHeadings() {
        assertEquals("## Install", headingFoundIn("```sh\n# install\n```\n## Install", "#install"))
    }

    /** Returns the line that a link leads to. */
    private fun headingFoundIn(file: String, address: String): String? {
        val position = headingPositionFor(address, file) { text -> tableCellPreviewOf(text, testPreviewColors).shownText.text }
        return position?.let { start -> file.substring(start).lineSequence().first() }
    }
}
