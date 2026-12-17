// Checks that notes exported to Markdown come back the same when imported.
package com.emberr.domain.importer.markdown

import com.emberr.domain.importer.ImportLinkResolver
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CalloutBoxBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.CodeBlock
import com.emberr.domain.model.HeadingBlock
import com.emberr.domain.model.InlineSpan
import com.emberr.domain.model.MonthlyRepeatKind
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NumberedListBlock
import com.emberr.domain.model.QuoteBlock
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.SolidDividerBlock
import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ThreeDotDividerBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.editableTextOrNull
import com.emberr.domain.util.export.NoteMarkdownWriter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

class MarkdownRoundTripTest {

    private object NoImportedLinks : ImportLinkResolver {
        override fun noteIdFor(linkTarget: String): String? = null
        override fun attachmentPathFor(linkTarget: String): String? = null
    }

    @Test
    fun markdownExportedByEmberrComesBackUnchanged() {
        val blocks = listOf(
            HeadingBlock(id = "heading", text = "Plan", level = 2),
            HeadingBlock(id = "subheading", text = "Details", level = 3),
            HeadingBlock(id = "label", text = "Small label", level = 4),
            TextBlock(id = "mixed", text = "Mixed bold text", inlineSpans = listOf(InlineSpan(start = 6, end = 10, bold = true))),
            TextBlock(id = "underlined", text = "Whole line underlined", isUnderlined = true),
            TextBlock(id = "colored", text = "warm", inlineSpans = listOf(InlineSpan(start = 0, end = 4, highlight = true, highlightColorName = "red"))),
            TextBlock(id = "inked", text = "blue words here", inlineSpans = listOf(InlineSpan(start = 0, end = 10, textColorName = "blue"))),
            TextBlock(id = "green line", text = "All green", textColorName = "green"),
            TextBlock(id = "symbols", text = "Stars * and == stay plain"),
            BulletedListBlock(id = "bullet", text = "Bullet"),
            BulletedListBlock(id = "nested", text = "Nested", indentationLevel = 1),
            NumberedListBlock(id = "first", text = "First", number = 1),
            NumberedListBlock(id = "second", text = "Second", number = 2),
            CheckboxBlock(id = "task", text = "Done", isChecked = true),
            ToggleBlock(id = "toggle", text = "Toggle"),
            QuoteBlock(id = "quote", text = "Quoted\nlines"),
            CodeBlock(id = "code", code = "fun main() {}\n    return", language = "kotlin"),
            SolidDividerBlock(id = "solid"),
            ThreeDotDividerBlock(id = "dots"),
            TableBlock(id = "table", rows = listOf(listOf("Name", "Note"), listOf("Ann", "a|b"))),
            CalloutBlock(id = "callout", text = "Remember", calloutTypeName = "TIP", isFoldable = true, isExpanded = false),
            TextBlock(id = "inside", text = "Inside the callout", indentationLevel = 1)
        )

        val exportedMarkdown = NoteMarkdownWriter.writeMarkdown(blocks)
        val importedBlocks = ImportedNoteConverter.convert("Round trip.md", exportedMarkdown, NoImportedLinks, now = 1L).blocks

        assertEquals(exportedMarkdown, NoteMarkdownWriter.writeMarkdown(importedBlocks))
    }

    @Test
    fun customTextAndHighlightColorsSurviveExportAndImport() {
        val blocks = listOf(
            TextBlock(id = "inked", text = "teal words", inlineSpans = listOf(InlineSpan(start = 0, end = 4, textColorName = "#1A7F7A"))),
            TextBlock(id = "marked", text = "warm", inlineSpans = listOf(InlineSpan(start = 0, end = 4, highlight = true, highlightColorName = "#FFD1A9")))
        )

        val exportedMarkdown = NoteMarkdownWriter.writeMarkdown(blocks)
        val importedSpans = ImportedNoteConverter.convert("Custom colors.md", exportedMarkdown, NoImportedLinks, now = 1L).blocks
            .filterIsInstance<TextBlock>()
            .map { block -> block.inlineSpans.single() }

        assertEquals("#1A7F7A", importedSpans[0].textColorName)
        assertEquals("#FFD1A9", importedSpans[1].highlightColorName)
    }

    @Test
    fun emptyLinesBetweenBlocksSurviveExportCopyAndImport() {
        val blocks = listOf(
            TextBlock(id = "top", text = "Top"),
            TextBlock(id = "first gap", text = ""),
            TextBlock(id = "second gap", text = ""),
            BulletedListBlock(id = "item", text = "Item"),
            ToggleBlock(id = "toggle", text = "Toggle"),
            TextBlock(id = "child", text = "Child", indentationLevel = 1),
            TextBlock(id = "child gap", text = "", indentationLevel = 1),
            TextBlock(id = "second child", text = "Child two", indentationLevel = 1),
            TextBlock(id = "trailing gap", text = "")
        )

        val exportedMarkdown = NoteMarkdownWriter.writeMarkdown(blocks)
        val copiedMarkdown = NoteMarkdownWriter.writeMarkdown(blocks, marksEmptyLines = false)

        assertEquals("Top\n\n&nbsp;\n\n&nbsp;\n\n- Item\n- ▸ Toggle\n\n  Child\n\n  &nbsp;\n\n  Child two", exportedMarkdown)
        assertEquals("Top\n\n\n\n- Item\n- ▸ Toggle\n\n  Child\n\n\n  Child two", copiedMarkdown)
        for (markdown in listOf(exportedMarkdown, copiedMarkdown)) {
            val importedBlocks = ImportedNoteConverter.convert("Gaps.md", markdown, NoImportedLinks, now = 1L).blocks
            assertEquals(exportedMarkdown, NoteMarkdownWriter.writeMarkdown(importedBlocks))
        }
    }

    @Test
    fun blankLinesInsideCodeNestedInAListStayInTheCode() {
        val code = "first\n\n\nlast"
        val blocks = listOf(
            BulletedListBlock(id = "outer", text = "Outer"),
            BulletedListBlock(id = "inner", text = "Inner", indentationLevel = 1),
            CodeBlock(id = "code", code = code, language = "kotlin", indentationLevel = 2)
        )

        val exportedMarkdown = NoteMarkdownWriter.writeMarkdown(blocks)
        val importedBlocks = ImportedNoteConverter.convert("Nested code.md", exportedMarkdown, NoImportedLinks, now = 1L).blocks

        assertEquals(code, importedBlocks.filterIsInstance<CodeBlock>().single().code)
    }

    @Test
    fun commentMarkersInsideCodeNestedInAListStayInTheCode() {
        val code = "%%\nsecret\n%%"
        val blocks = listOf(
            BulletedListBlock(id = "outer", text = "Outer"),
            BulletedListBlock(id = "inner", text = "Inner", indentationLevel = 1),
            CodeBlock(id = "code", code = code, language = "kotlin", indentationLevel = 2)
        )

        val exportedMarkdown = NoteMarkdownWriter.writeMarkdown(blocks)
        val importedBlocks = ImportedNoteConverter.convert("Nested comment code.md", exportedMarkdown, NoImportedLinks, now = 1L).blocks

        assertEquals(code, importedBlocks.filterIsInstance<CodeBlock>().single().code)
    }

    @Test
    fun taskDetailsExportedByEmberrComeBackOnTheSameTask() {
        val timeZone = TimeZone.currentSystemDefault()
        fun timestampAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
            LocalDateTime(year, month, day, hour, minute).toInstant(timeZone).toEpochMilliseconds()
        val meeting = CheckboxBlock(
            id = "meeting",
            text = "Team sync",
            reminderTimestamp = timestampAt(2026, 11, 14, 10, 30),
            durationMinutes = 45,
            categoryId = "work",
            url = "https://meet.example.com/abc",
            location = "Cafe Nero; High St",
            description = "Bring slides\nand notes {draft}",
            recurrenceRule = RecurrenceRule(RecurrenceFrequency.MONTHLY, untilDateString = "2027-06-30", monthlyKind = MonthlyRepeatKind.WEEKDAY_POSITION)
        )
        val trip = CheckboxBlock(
            id = "trip",
            text = "Trip",
            isChecked = true,
            reminderTimestamp = timestampAt(2026, 12, 20, 8, 0),
            allDay = AllDaySpan(lengthInDays = 4, isReminderOn = true)
        )

        val exportedMarkdown = NoteMarkdownWriter.writeMarkdown(listOf(meeting, trip), categoryNamesById = mapOf("work" to "Work"))
        val converted = ImportedNoteConverter.convert("Tasks.md", exportedMarkdown, NoImportedLinks, now = 1L)
        val (importedMeeting, importedTrip) = converted.blocks.filterIsInstance<CheckboxBlock>()

        assertEquals("Team sync", importedMeeting.text)
        assertEquals(meeting.reminderTimestamp, importedMeeting.reminderTimestamp)
        assertEquals(45, importedMeeting.durationMinutes)
        assertEquals("Work", converted.taskCategoryNamesByBlockId[importedMeeting.id])
        assertEquals(meeting.url, importedMeeting.url)
        assertEquals(meeting.location, importedMeeting.location)
        assertEquals(meeting.description, importedMeeting.description)
        assertEquals(meeting.recurrenceRule, importedMeeting.recurrenceRule)
        assertNull(importedMeeting.allDay)

        assertEquals("Trip", importedTrip.text)
        assertEquals(true, importedTrip.isChecked)
        assertEquals(trip.reminderTimestamp, importedTrip.reminderTimestamp)
        assertEquals(trip.allDay, importedTrip.allDay)
    }

    @Test
    fun braceTextInTitleAndBackslashNInDetailsSurviveTheRoundTrip() {
        val reading = CheckboxBlock(
            id = "reading",
            text = "Read {link: chapter 3}",
            reminderTimestamp = LocalDateTime(2026, 11, 14, 9, 0).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds(),
            description = "Files in C:\\notes\nsecond line"
        )

        val exportedMarkdown = NoteMarkdownWriter.writeMarkdown(listOf(reading))
        val importedReading = ImportedNoteConverter.convert("Reading.md", exportedMarkdown, NoImportedLinks, now = 1L)
            .blocks.filterIsInstance<CheckboxBlock>().single()

        assertEquals(reading.text, importedReading.text)
        assertNull(importedReading.url)
        assertEquals(reading.description, importedReading.description)
    }

    @Test
    fun calloutBoxComesBackFromItsAsideWithItsIconAndTheBlocksInside() {
        val blocks = listOf(
            TextBlock(id = "before", text = "Before"),
            CalloutBoxBlock(id = "box", icon = "💡"),
            HeadingBlock(id = "title", text = "Groceries", level = 3, indentationLevel = 1),
            BulletedListBlock(id = "milk", text = "Milk", indentationLevel = 1),
            CalloutBoxBlock(id = "inner box", indentationLevel = 1),
            TextBlock(id = "deep", text = "Deep", indentationLevel = 2),
            BulletedListBlock(id = "item", text = "Item"),
            CalloutBoxBlock(id = "listed box", icon = "🔥", indentationLevel = 1),
            TextBlock(id = "under", text = "Under a list", indentationLevel = 2)
        )

        val exportedMarkdown = NoteMarkdownWriter.writeMarkdown(blocks)
        val importedBlocks = ImportedNoteConverter.convert("Callout 2.md", exportedMarkdown, NoImportedLinks, now = 1L).blocks

        assertEquals(blocks.map(::describeForAside), importedBlocks.map(::describeForAside))
    }

    @Test
    fun notionAsideBecomesCalloutBoxWithTheTextBesideItsIconInside() {
        val notionMarkdown = "<aside>\n💡 Remember the milk\n\n</aside>\n\nAfter"

        val importedBlocks = ImportedNoteConverter.convert("Notion.md", notionMarkdown, NoImportedLinks, now = 1L).blocks

        assertEquals(listOf("box 💡 at 0", "Remember the milk at 1", "After at 0"), importedBlocks.map(::describeForAside))
    }

    /** Describes a block by its icon or text and its indentation, the parts an aside must keep. */
    private fun describeForAside(block: NoteBlock): String =
        if (block is CalloutBoxBlock) "box ${block.icon} at ${block.indentationLevel}" else "${block.editableTextOrNull()} at ${block.indentationLevel}"
}
