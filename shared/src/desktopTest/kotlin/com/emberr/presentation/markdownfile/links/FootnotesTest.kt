// Checks that footnote numbers in the text find their note, and that ones without a note stay as they are.
package com.emberr.presentation.markdownfile.links

import com.emberr.presentation.markdownfile.editing.EditedText
import com.emberr.presentation.markdownfile.editing.MarkdownEditRules
import com.emberr.presentation.markdownfile.editing.TextEdit
import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.markdownfile.preview.testPreviewColors
import com.emberr.presentation.markdownfile.sections.fileSectionsOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests footnotes written as "[^1]". */
class FootnotesTest {

    private val file = "Text\n\n[^1]: First\n\n> [^Plan]: Second\n\n```\n[^3]: code\n```"

    /** Only footnotes that have a note lose their brackets. */
    @Test
    fun onlyFootnotesWithANoteAreShown() {
        val linkTargets = linkTargetsIn(fileSectionsOf(file, isMarkdown = true).all)
        val preview = tableCellPreviewOf("a[^1][^plan] b[^3]", testPreviewColors, linkTargets)
        assertEquals("a1plan b[^3]", preview.shownText.text)
    }

    /** A click finds the note's line, also inside a quote. */
    @Test
    fun footnotesLeadToTheirNote() {
        assertEquals(file.indexOf("[^1]:"), footnotePositionFor("[^1]", file))
        assertEquals(file.indexOf("> [^Plan]:"), footnotePositionFor("[^plan]", file))
        assertEquals(null, footnotePositionFor("[^3]", file))
    }

    /** A number is typed around and deleted as a whole, or it would lead to another note or to none. */
    @Test
    fun footnotesAreEditedAsAWhole() {
        val text = "a.[^10] b\n\n[^10]: Tenth"
        val linkTargets = linkTargetsIn(fileSectionsOf(text, isMarkdown = true).all)
        val editRules = MarkdownEditRules(holdsBlocks = true) { newText ->
            markdownPreviewOf(newText, testPreviewColors, linkTargets = linkTargets)
        }
        val numberStart = text.indexOf("10")
        val footnoteEnd = text.indexOf("]") + 1

        assertEquals("a.x[^10] b", firstLineOf(editRules.textAfter(text, TextEdit(numberStart, numberStart, "x"))))
        val backspace = TextEdit(footnoteEnd - 1, footnoteEnd, inserted = "", isBackspace = true)
        assertEquals("a. b", firstLineOf(editRules.textAfter(text, backspace)))
    }

    /** A "---" right under a note stays a divider instead of making the note a heading. */
    @Test
    fun dividerUnderANoteStays() {
        assertEquals(1, markdownPreviewOf("[^1]: First\n---", testPreviewColors).drawnLines.size)
    }

    /** Returns the first line of a changed text. */
    private fun firstLineOf(editedText: EditedText): String = editedText.text.substringBefore('\n')
}
