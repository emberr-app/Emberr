// Checks that picking from the "/" menu writes Markdown that other apps and the preview can read.
package com.emberr.presentation.markdownfile.slash

import com.emberr.presentation.markdownfile.editing.MarkdownEditRules
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.testPreviewColors
import kotlin.test.Test
import kotlin.test.assertEquals

private const val CURSOR = '|'

/** Tests the menu's commands with a "|" for the cursor. */
class SlashCommandsTest {

    private val previewOf: (String) -> MarkdownPreview = { text -> markdownPreviewOf(text, testPreviewColors) }
    private val editRules = MarkdownEditRules(holdsBlocks = true, previewOf = previewOf)

    /** The line keeps its words and its quote, and the lines around it stay separate. */
    @Test
    fun lineTypesKeepTheWords() {
        assertEquals("# Trip |", afterCommand("- Trip /h|", SlashCommand.ChangeLineType("h1")))
        assertEquals("> - [ ] |", afterCommand("> /|", SlashCommand.ChangeLineType("checkbox")))
        assertEquals("2. b\n3. |", afterCommand("2. b\n/num|", SlashCommand.ChangeLineType("number")))
        assertEquals("> a\n\n> [!note] |", afterCommand("> a\n/|", SlashCommand.ChangeLineType("callout")))
        assertEquals("```\nx |\n```\ny", afterCommand("x /code|\ny", SlashCommand.ChangeLineType("code")))
        assertEquals("> ```\n> x |\n> ```\n> y", afterCommand("> x /code|\n> y", SlashCommand.ChangeLineType("code")))
        assertEquals("a\n\n---\n|\nb", afterCommand("a\n/|\nb", SlashCommand.ChangeLineType("divider_solid")))
    }

    /** A table picked in a quote stays in it. */
    @Test
    fun tableStaysInItsQuote() {
        val table = "> |   |   |\n> | --- | --- |\n> |   |   |"
        assertEquals("> [!tip] a\n$table\n> |\n> b", afterCommand("> [!tip] a\n> /|\n> b", SlashCommand.InsertTable))
        assertEquals("> a \n> \n$table\n> |", afterCommand("> a /|", SlashCommand.InsertTable))
    }

    /** A list item or quote that becomes text doesn't turn the divider under it into a heading marker. */
    @Test
    fun dividerUnderChangedLineStays() {
        assertEquals("item |\n\n---", afterCommand("- item /|\n---", SlashCommand.ChangeLineType("text")))
        assertEquals("a |\n\n---", afterCommand("> a /|\n---", SlashCommand.ChangeLineType("text")))
    }

    /** Formatting a line works around formatting it already has, and a second time takes it off. */
    @Test
    fun lineFormatsFitAroundOtherFormats() {
        assertEquals("**a b c** |", afterCommand("a **b** c /|", SlashCommand.FormatLine("bold")))
        assertEquals("a *b* |", afterCommand("**a *b*** /|", SlashCommand.FormatLine("bold")))
        assertEquals("_a **b** c_ |", afterCommand("a **b** c /|", SlashCommand.FormatLine("italic")))
    }

    /** Runs a command on text whose "/" and search end at the "|", and returns the result with a "|" at the cursor. */
    private fun afterCommand(textWithCursor: String, command: SlashCommand): String {
        val cursor = textWithCursor.indexOf(CURSOR)
        val text = textWithCursor.removeRange(cursor, cursor + 1)
        val result = slashCommandResult(text, text.lastIndexOf('/', cursor), cursor, command, editRules, previewOf).editedText
        return result.text.replaceRange(result.cursor, result.cursor, CURSOR.toString())
    }
}
