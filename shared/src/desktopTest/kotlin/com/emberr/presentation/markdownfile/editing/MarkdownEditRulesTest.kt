// Checks that typing and deleting in the preview never leaves broken Markdown in the file.
package com.emberr.presentation.markdownfile.editing

import androidx.compose.ui.unit.IntSize
import com.emberr.presentation.markdownfile.pictures.PictureFile
import com.emberr.presentation.markdownfile.pictures.ShownPictures
import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.testPreviewColors
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

private const val CURSOR = '|'

/** Tests the edit rules with a "|" for the cursor. */
class MarkdownEditRulesTest {

    private val editRules = MarkdownEditRules(holdsBlocks = true) { text -> markdownPreviewOf(text, testPreviewColors) }

    /** Enter goes on with a list or callout, and ends it on an empty line. */
    @Test
    fun enterContinuesListsAndCallouts() {
        assertEquals("- [x] done\n- [ ] |", afterTyping("- [x] done|", "\n"))
        assertEquals("1. a\n2. |\n3. b", afterTyping("1. a|\n2. b", "\n"))
        assertEquals("> [!note] Hi\n> |", afterTyping("> [!note] Hi|", "\n"))
        assertEquals("- one\n|", afterTyping("- one\n- |", "\n"))
        assertEquals("> [!note] Hi\n\n|", afterTyping("> [!note] Hi\n> |", "\n"))
        assertEquals("**bo**\n**|ld**", afterTyping("**bo|ld**", "\n"))
    }

    /** Deleting never leaves half of a hidden marker behind. */
    @Test
    fun deletingKeepsMarkersWhole() {
        assertEquals("|Title", afterBackspace("# |Title"))
        assertEquals("a | c", afterBackspace("a **b|** c"))
        assertEquals("**bold** |", afterBackspace("**bold x|**"))
        assertEquals("a **|d** e", afterReplacing("a [b **c]d** e", ""))
        assertEquals("x|est", afterReplacing("[**bold** r]est", "x"))
    }

    /** Deleting one code fence also deletes its other one, and leaves the next code block alone. */
    @Test
    fun deletingOneFenceDeletesItsPair() {
        assertEquals("|x\nb", afterBackspace("```\n|x\n```\nb"))
        assertEquals("a|y\nc\n```\nz\n```", afterReplacing("a[b\n```\nx]y\n```\nc\n```\nz\n```", ""))
    }

    /** The hidden line under a heading stays with its title, and goes away with it instead of turning into a divider. */
    @Test
    fun underlinedHeadingsKeepTheirLine() {
        assertEquals("Trip\n---\n|\nb", afterTyping("Trip|\n---\nb", "\n"))
        assertEquals("Tr\n---\n|ip\nb", afterTyping("Tr|ip\n---\nb", "\n"))
        assertEquals("Trip|b\n---", afterBackspace("Trip\n---\n|b"))
        assertEquals("a\n|Trip", afterBackspace("a\n|Trip\n---"))
        assertEquals("|\nb", afterReplacing("[Trip]\n---\nb", ""))
        assertEquals("- |Trip\nb", afterTyping("-|Trip\n---\nb", " "))
        assertEquals("Trip\n===\n|", afterTyping("Trip\n==|", "="))
    }

    /** Words typed right above a divider don't become a heading. */
    @Test
    fun dividerStaysADivider() {
        assertEquals("a|\n\n---\nb", afterTyping("|\n---\nb", "a"))
        assertEquals("a|\n\n---", afterBackspace("a\n|\n---"))
        assertEquals("a\n\n---\n|", afterTyping("a\n--|", "-"))
    }

    /** Enter inside a caption goes to the line below, because splitting the caption would show the picture twice. */
    @Test
    fun enterInCaptionKeepsOnePicture() {
        assertEquals("![my cat](a.png)\n|", afterTyping("![my| cat](a.png)", "\n"))
        assertEquals("> ![my cat](a.png)\n> |", afterTyping("> ![my| cat](a.png)", "\n"))
    }

    /** Added pictures get a line of their own, outside of code. */
    @Test
    fun addedPicturesStayOutOfCode() {
        assertEquals("a\n\n![](b.png)\n|", afterAddingPicture("a|"))
        assertEquals("```\na\n```\n\n![](b.png)\n|\nc", afterAddingPicture("```\n|a\n```\nc"))
    }

    /** Typing around a shown picture always lands in its caption, and only Backspace in an empty caption deletes the picture. */
    @Test
    fun captionEditsKeepThePictureWhole() {
        val picture = PictureFile(File("a.png"), changedAt = 0, byteCount = 0, pixelSize = IntSize(10, 10))
        val pictures = ShownPictures(mapOf("a.png" to picture), pageWidth = 100f)
        val rules = MarkdownEditRules(holdsBlocks = true) { text -> markdownPreviewOf(text, testPreviewColors, pictureAt = pictures::pictureAt) }
        val file = "x\n![](a.png)"
        val caption = "x\n![".length

        assertEquals(EditedText("x\n![b](a.png)", caption + 1), rules.textAfter(file, TextEdit(file.length, file.length, "b")))
        assertEquals(EditedText("x\n![ ](a.png)", caption + 1), rules.textAfter(file, TextEdit(caption, caption, " ")))
        assertEquals(EditedText("$file\n", file.length + 1), rules.textAfter(file, TextEdit(caption, caption, "\n")))
        assertEquals(EditedText("x\n", 2), rules.textAfter(file, TextEdit(caption - 1, caption, "", isBackspace = true)))

        val lineBreak = TextEdit(file.length, file.length + 1, "", isBackspace = true)
        assertEquals(EditedText("$file\ny", caption), rules.textAfter("$file\ny", lineBreak))
        assertEquals(EditedText("x\n![](a.png)", caption), rules.textAfter("x\n![b](a.png)", TextEdit(caption, caption + 1, "", isBackspace = true)))
    }

    /** Typing a code fence in front of words puts them inside the code block instead of hiding them. */
    @Test
    fun typedFenceKeepsTheWordsAfterIt() {
        assertEquals("```\n|words\n```\nb", afterTyping("``|words\nb", "`"))
    }

    /** Every line of code in a quote keeps its ">" marks, or the rest of the quote would turn into something else. */
    @Test
    fun codeInQuotesKeepsItsQuoteMarks() {
        assertEquals("> ```\n> |a\n> ```", afterTyping("> ``|a", "`"))
        assertEquals("> ```\n> a\n> |b\n> ```", afterTyping("> ```\n> a|b\n> ```", "\n"))
        assertEquals("> ```\n> a\n>   b|\n> ```", afterTyping("> ```\n> |\n> ```", "a\n  b"))
        assertEquals("> ```\n>  |\n> ```", afterTyping("> ```\n>|\n> ```", " "))
        assertEquals("> ```\n> a|b\n> ```", afterBackspace("> ```\n> a\n> |b\n> ```"))
        assertEquals("> ```\n> a|b\n> ```", afterDelete("> ```\n> a|\n> b\n> ```"))
        assertEquals("> ```\n> a\n> ```|", afterTyping("> ```\n> a\n> ``|", "`"))
        assertEquals("> a|\n> ```\n> b\n> ```", afterDelete("> a\n> |\n> ```\n> b\n> ```"))
        assertEquals("> ```\n> a|c\n> ```", afterReplacing("> ```\n> a[b\n> ]c\n> ```", ""))
        assertEquals("> a\n> |x\n> b", afterBackspace("> a\n> ```kotlin\n> |x\n> ```\n> b"))
        assertEquals("> ```\n> a\n> ```\n> b\n\n|", afterLineBelow("> ```\n> |a\n> ```\n> b"))
    }

    /** Pasted lines stay in the quote, and lines copied from a quote don't get a second ">". */
    @Test
    fun pastedLinesStayInTheirQuote() {
        assertEquals("> [!note] Hi a\n> \n> b|\n> c", afterTyping("> [!note] Hi |\n> c", "a\n\nb"))
        assertEquals("> a\n> b|", afterTyping("> |", "a\n> b"))
        assertEquals("> ```\n> a\n> b|\n> ```", afterTyping("> ```\n> |\n> ```", "a\n> b"))
        assertEquals("> a\n> b|", afterTyping("> |", "> a\n> b"))
        assertEquals("> ```\n> >>> a\n> >>> b|\n> ```", afterTyping("> ```\n> |\n> ```", ">>> a\n>>> b"))
        assertEquals("a\nb|\n> c", afterTyping("|\n> c", "a\nb"))
    }

    /** Enter on the empty last line of the plain box leaves the box, but its only line stays inside. */
    @Test
    fun enterOnEmptyLastLineLeavesThePlainBox() {
        assertEquals("<aside>\na\n</aside>\n\n|\nb", afterTyping("<aside>\na\n|\n</aside>\nb", "\n"))
        assertEquals("<aside>\n\n|\n</aside>", afterTyping("<aside>\n|\n</aside>", "\n"))
    }

    /** The + adds its line below the whole box, wherever in the box the mouse is. */
    @Test
    fun lineBelowGoesUnderTheWholeBox() {
        assertEquals("> [!note] a\n> b\n\n|\nc", afterLineBelow("> [!no|te] a\n> b\nc"))
        assertEquals("<aside>\n```\na\n```\n</aside>\n\n|", afterLineBelow("<aside>\n```\n|a\n```\n</aside>"))
        assertEquals("> | a |\n> |---|\n> b\n\n|", afterLineBelow("> || a |\n> |---|\n> b"))
        assertEquals("a\n|\nb", afterLineBelow("|a\nb"))
    }

    /** Adds a line below the block at the "|" and returns the result with a "|" at the cursor. */
    private fun afterLineBelow(textWithPosition: String): String {
        val position = textWithPosition.indexOf(CURSOR)
        val text = textWithPosition.removeRange(position, position + 1)
        val result = textWithLineBelow(text, textBlockAt(text, position, markdownPreviewOf(text, testPreviewColors)))
        return result.text.replaceRange(result.cursor, result.cursor, CURSOR.toString())
    }

    /** Adds a picture at the "|" and returns the result with a "|" at the cursor. */
    private fun afterAddingPicture(textWithCursor: String): String {
        val cursor = textWithCursor.indexOf(CURSOR)
        val text = textWithCursor.removeRange(cursor, cursor + 1)
        val result = textWithPictures(text, cursor, listOf("b.png"), markdownPreviewOf(text, testPreviewColors))
        return result.text.replaceRange(result.cursor, result.cursor, CURSOR.toString())
    }

    /** Types text at the "|" and returns the result with a "|" at the cursor. */
    private fun afterTyping(textWithCursor: String, typedText: String): String {
        val cursor = textWithCursor.indexOf(CURSOR)
        return afterEdit(textWithCursor.removeRange(cursor, cursor + 1), TextEdit(cursor, cursor, typedText))
    }

    /** Presses Backspace at the "|" and returns the result with a "|" at the cursor. */
    private fun afterBackspace(textWithCursor: String): String {
        val cursor = textWithCursor.indexOf(CURSOR)
        val edit = TextEdit(cursor - 1, cursor, inserted = "", isBackspace = true)
        return afterEdit(textWithCursor.removeRange(cursor, cursor + 1), edit)
    }

    /** Presses Delete at the "|" and returns the result with a "|" at the cursor. */
    private fun afterDelete(textWithCursor: String): String {
        val cursor = textWithCursor.indexOf(CURSOR)
        return afterEdit(textWithCursor.removeRange(cursor, cursor + 1), TextEdit(cursor, cursor + 1, inserted = ""))
    }

    /** Replaces the text between "[" and "]" and returns the result with a "|" at the cursor. */
    private fun afterReplacing(textWithSelection: String, typedText: String): String {
        val start = textWithSelection.indexOf('[')
        val end = textWithSelection.indexOf(']') - 1
        return afterEdit(textWithSelection.replace("[", "").replace("]", ""), TextEdit(start, end, typedText))
    }

    /** Makes the edit and returns the text with a "|" at the cursor. */
    private fun afterEdit(text: String, edit: TextEdit): String {
        val result = editRules.textAfter(text, edit)
        return result.text.replaceRange(result.cursor, result.cursor, CURSOR.toString())
    }
}
