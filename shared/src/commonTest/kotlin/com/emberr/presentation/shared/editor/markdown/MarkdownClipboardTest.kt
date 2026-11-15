package com.emberr.presentation.shared.editor.markdown

import com.emberr.domain.importer.ImportLinkResolver
import com.emberr.domain.importer.markdown.MarkdownToBlocks
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.InlineSpan
import com.emberr.domain.model.TextBlock
import com.emberr.domain.util.export.NoteMarkdownWriter
import com.emberr.presentation.shared.editor.selection.BlockTextPosition
import com.emberr.presentation.shared.editor.selection.TextCaret
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MarkdownClipboardTest {

    @Test
    fun pastingThreeCopiedBlocksGivesThreeBlocksAndKeepsNoteMentions() {
        val copied = NoteMarkdownWriter.writeMarkdown(
            listOf(
                TextBlock(id = "a", text = "First"),
                TextBlock(id = "b", text = "See [Plan](emberr://note/plan-id)"),
                TextBlock(id = "c", text = "Third")
            )
        )
        val noLinks = object : ImportLinkResolver {
            override fun noteIdFor(linkTarget: String): String? = null
            override fun attachmentPathFor(linkTarget: String): String? = null
        }
        var lastId = 0
        val pasted = MarkdownToBlocks.convert(copied, noLinks, now = 1L, newBlockId = { "pasted-${++lastId}" }, keepsEmberrNoteLinks = true).blocks

        val result = pasteBlocksIntoBlock(
            blocks = listOf(TextBlock(id = "target", text = "")),
            blockId = "target",
            replacedStart = 0,
            replacedEnd = 0,
            pastedBlocks = pasted,
            keepsHeadSeparate = false,
            keepsTailSeparate = false,
            newBlockId = { "new-${++lastId}" },
            now = 1L
        )!!

        assertEquals(
            listOf("First", "See [Plan](emberr://note/plan-id)", "Third"),
            result.blocks.filterNot { it.isDeleted }.map { (it as TextBlock).text }
        )
    }

    @Test
    fun aSingleLineCopiedFromEmberrIsReadAsMarkdown() {
        val copied = inlineMarkdownOf(TextBlock(id = "a", text = "very bold", inlineSpans = listOf(InlineSpan(start = 5, end = 9, bold = true))), 0, 9)

        assertEquals(PastedText(3, 3, copied), pastedTextToReadAsMarkdown("abc", "abc$copied", lastCopiedMarkdown = copied))
        assertEquals(null, pastedTextToReadAsMarkdown("abc", "abc plain words", lastCopiedMarkdown = copied))
    }

    @Test
    fun aSingleLineFromAnotherAppIsReadAsMarkdownOnlyWhenItsFormattingIsClear() {
        assertTrue(readsAsMarkdown("The **butler** did it.", lastCopiedMarkdown = null))
        assertTrue(readsAsMarkdown("an *odd* clue", lastCopiedMarkdown = null))
        assertFalse(readsAsMarkdown("2*3*4", lastCopiedMarkdown = null))
        assertFalse(readsAsMarkdown("rename my_var_name", lastCopiedMarkdown = null))
    }

    @Test
    fun copiedBlocksArePastedWithNewIdsAtTheTargetIndentationAndWithoutReminders() {
        val copied = listOf(
            BulletedListBlock(id = "bullet", text = "Pack", indentationLevel = 2),
            ImageBlock(id = "photo", localFilePath = "photo.jpg", indentationLevel = 3),
            CheckboxBlock(id = "task", text = "Call", indentationLevel = 2, reminderTimestamp = 5L)
        )

        val pasted = copiedBlocksReadyToPaste(copied, baseIndentation = 0, now = 1L)

        assertEquals(listOf(0, 1, 0), pasted.map { it.indentationLevel })
        assertEquals("photo.jpg", (pasted[1] as ImageBlock).localFilePath)
        assertNull((pasted[2] as CheckboxBlock).reminderTimestamp)
        assertTrue(pasted.none { it.id in setOf("bullet", "photo", "task") })
    }

    @Test
    fun pastingOverTheMiddleOfAFormattedBlockKeepsTheFormattingOnBothSides() {
        val target = TextBlock(
            id = "target",
            text = "Hello world",
            inlineSpans = listOf(InlineSpan(start = 0, end = 5, bold = true), InlineSpan(start = 6, end = 11, bold = true))
        )

        val result = pasteBlocksIntoBlock(
            blocks = listOf(target),
            blockId = "target",
            replacedStart = 5,
            replacedEnd = 6,
            pastedBlocks = listOf(TextBlock(id = "pasted", text = "X")),
            keepsHeadSeparate = false,
            keepsTailSeparate = false,
            newBlockId = { "new" },
            now = 1L
        )!!

        val merged = result.blocks.single() as TextBlock
        assertEquals("HelloXworld", merged.text)
        assertEquals(listOf(InlineSpan(start = 0, end = 5, bold = true), InlineSpan(start = 6, end = 11, bold = true)), merged.inlineSpans)
        assertEquals(TextCaret(BlockTextPosition("target", 6), "HelloXworld"), result.caret)
    }

    @Test
    fun pastingTwoBlocksIntoTheMiddleOfAFormattedBlockSplitsItAndMovesTheTailFormattingWithIt() {
        val target = TextBlock(
            id = "target",
            text = "Hello world",
            inlineSpans = listOf(InlineSpan(start = 0, end = 5, bold = true), InlineSpan(start = 6, end = 11, bold = true))
        )

        val result = pasteBlocksIntoBlock(
            blocks = listOf(target),
            blockId = "target",
            replacedStart = 5,
            replacedEnd = 5,
            pastedBlocks = listOf(TextBlock(id = "a", text = "A"), TextBlock(id = "b", text = "B")),
            keepsHeadSeparate = false,
            keepsTailSeparate = false,
            newBlockId = { "new" },
            now = 1L
        )!!

        val (first, second) = result.blocks.map { it as TextBlock }
        assertEquals("HelloA", first.text)
        assertEquals(listOf(InlineSpan(start = 0, end = 5, bold = true)), first.inlineSpans)
        assertEquals("B world", second.text)
        assertEquals(listOf(InlineSpan(start = 2, end = 7, bold = true)), second.inlineSpans)
        assertEquals(1, result.caret.position.offset)
        assertEquals("B world", result.caret.blockText)
    }
}
