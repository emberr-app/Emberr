// Checks that Markdown and text files become the right blocks, links and formatting.
package com.emberr.domain.importer.markdown

import com.emberr.domain.importer.ImportLinkResolver
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.CodeBlock
import com.emberr.domain.model.DocumentBlock
import com.emberr.domain.model.HeadingBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.InlineSpan
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NumberedListBlock
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.withId
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val NOW = 1_700_000_000_000L

class ImportedNoteConverterTest {

    private class FakeLinkResolver(
        private val noteIdsByTarget: Map<String, String> = emptyMap(),
        private val attachmentPathsByTarget: Map<String, String> = emptyMap()
    ) : ImportLinkResolver {
        override fun noteIdFor(linkTarget: String): String? = noteIdsByTarget[linkTarget]
        override fun attachmentPathFor(linkTarget: String): String? = attachmentPathsByTarget[linkTarget]
    }

    private fun convert(
        markdown: String,
        relativePath: String = "Notes/Example.md",
        linkResolver: ImportLinkResolver = FakeLinkResolver()
    ): ConvertedNote {
        var nextBlockNumber = 0
        return ImportedNoteConverter.convert(relativePath, markdown, linkResolver, NOW) { "block-${++nextBlockNumber}" }
    }

    private fun blocksOf(markdown: String, linkResolver: ImportLinkResolver = FakeLinkResolver()): List<NoteBlock> =
        convert(markdown, linkResolver = linkResolver).blocks.map { block -> block.withId("") }

    @Test
    fun aFirstHeadingThatRepeatsTheTitleIsDropped() {
        assertEquals(
            listOf(TextBlock(id = "", text = "Body", updatedAt = NOW)),
            convert("# Example\n\nBody").blocks.map { it.withId("") }
        )
    }

    @Test
    fun aFirstHeadingWithADifferentTextIsKept() {
        assertEquals(
            HeadingBlock(id = "", text = "Something else", level = 1, updatedAt = NOW),
            convert("# Something else\n\nBody").blocks.first().withId("")
        )
    }

    @Test
    fun inlineFormattingBecomesSpans() {
        val block = blocksOf("Plain **bold** *italic* ~~gone~~ ==marked== <u>under</u> `code`").single() as TextBlock

        assertEquals("Plain bold italic gone marked under code", block.text)
        assertEquals(
            listOf(
                InlineSpan(start = 6, end = 10, bold = true),
                InlineSpan(start = 11, end = 17, italic = true),
                InlineSpan(start = 18, end = 22, strikeThrough = true),
                InlineSpan(start = 23, end = 29, highlight = true),
                InlineSpan(start = 30, end = 35, underline = true)
            ),
            block.inlineSpans
        )
    }

    @Test
    fun escapedMarkersStayAsPlainCharacters() {
        val block = blocksOf("\\*not italic\\* and \\=\\=not marked\\=\\=").single() as TextBlock

        assertEquals("*not italic* and ==not marked==", block.text)
        assertEquals(emptyList(), block.inlineSpans)
    }

    @Test
    fun listsKeepTheirTypeAndNesting() {
        assertEquals(
            listOf(
                BulletedListBlock(id = "", text = "one", updatedAt = NOW),
                BulletedListBlock(id = "", text = "nested", indentationLevel = 1, updatedAt = NOW),
                NumberedListBlock(id = "", text = "first", number = 1, updatedAt = NOW),
                NumberedListBlock(id = "", text = "second", number = 2, updatedAt = NOW)
            ),
            blocksOf("- one\n  - nested\n\n1. first\n2. second")
        )
    }

    @Test
    fun taskListItemsBecomeCheckboxes() {
        assertEquals(
            listOf(
                CheckboxBlock(id = "", text = "todo", isChecked = false, updatedAt = NOW),
                CheckboxBlock(id = "", text = "done", isChecked = true, updatedAt = NOW)
            ),
            blocksOf("- [ ] todo\n- [x] done")
        )
    }

    @Test
    fun fencedCodeKeepsItsLanguageAndIndentation() {
        assertEquals(
            listOf(CodeBlock(id = "", code = "val x = 1\n  indented", language = "kotlin", updatedAt = NOW)),
            blocksOf("```kotlin\nval x = 1\n  indented\n```")
        )
    }

    @Test
    fun tablesKeepTheirCellsAndCellFormatting() {
        assertEquals(
            listOf(
                TableBlock(
                    id = "",
                    rows = listOf(listOf("Name", "Notes"), listOf("Ann", "a|b")),
                    cellSpans = mapOf("1:0" to listOf(InlineSpan(start = 0, end = 3, bold = true))),
                    updatedAt = NOW
                )
            ),
            blocksOf("| Name | Notes |\n| --- | --- |\n| **Ann** | a\\|b |")
        )
    }

    @Test
    fun aLineThatIsOnlyALinkToAnImportedNoteBecomesALinkedNote() {
        val linkResolver = FakeLinkResolver(noteIdsByTarget = mapOf("Other note.md" to "note-42", "Other note" to "note-42"))

        assertEquals(
            listOf(
                LinkedNoteBlock(id = "", linkedNoteId = "note-42", updatedAt = NOW),
                LinkedNoteBlock(id = "", linkedNoteId = "note-42", updatedAt = NOW)
            ),
            blocksOf("[Other note](Other%20note.md)\n\n[[Other note]]", linkResolver)
        )
    }

    @Test
    fun percentEncodedLinkPathsAreDecodedBeforeTheyAreLookedUp() {
        val linkResolver = FakeLinkResolver(noteIdsByTarget = mapOf("Café menu.md" to "note-7"))

        assertEquals(
            listOf(LinkedNoteBlock(id = "", linkedNoteId = "note-7", updatedAt = NOW)),
            blocksOf("[Menu](Caf%C3%A9%20menu.md)", linkResolver)
        )
    }

    @Test
    fun anImageInsideASentenceSplitsTheSentence() {
        val linkResolver = FakeLinkResolver(attachmentPathsByTarget = mapOf("a.png" to "Notes/a.png"))

        assertEquals(
            listOf(
                TextBlock(id = "", text = "Look", updatedAt = NOW),
                ImageBlock(id = "", updatedAt = NOW),
                TextBlock(id = "", text = "here", updatedAt = NOW)
            ),
            blocksOf("Look ![](a.png) here", linkResolver)
        )
    }

    @Test
    fun anImageThatIsNotInTheImportKeepsItsOriginalText() {
        assertEquals(listOf(TextBlock(id = "", text = "![](missing.png)", updatedAt = NOW)), blocksOf("![](missing.png)"))
    }

    @Test
    fun htmlBlocksKeepOnlyTheirText() {
        assertEquals(
            listOf(
                TextBlock(id = "", text = "More", updatedAt = NOW),
                TextBlock(id = "", text = "Hidden text", updatedAt = NOW)
            ),
            blocksOf("<details>\n<summary>More</summary>\nHidden text\n</details>")
        )
    }

    @Test
    fun anHtmlImageFromTheWebWaitsToBeDownloaded() {
        val converted = convert("<img src=\"https://example.com/logo.png?size=1&amp;dark=0\" alt=\"Logo\" width=\"10\"/>")

        val image = converted.blocks.single()
        assertTrue(image is ImageBlock)
        assertEquals(
            listOf(PendingWebImage(blockId = image.id, url = "https://example.com/logo.png?size=1&dark=0", altText = "Logo")),
            converted.pendingWebImages
        )
    }

    @Test
    fun anHtmlImageInsideAnHtmlBlockKeepsTheTextAroundIt() {
        val linkResolver = FakeLinkResolver(attachmentPathsByTarget = mapOf("c.png" to "Notes/c.png"))

        assertEquals(
            listOf(
                TextBlock(id = "", text = "Intro", updatedAt = NOW),
                ImageBlock(id = "", updatedAt = NOW),
                TextBlock(id = "", text = "outro", updatedAt = NOW)
            ),
            blocksOf("<p align=\"center\">Intro <img src='c.png'> outro</p>", linkResolver)
        )
    }

    @Test
    fun anHtmlImageThatIsNotInTheImportBecomesItsAltTextOrFileName() {
        assertEquals(
            listOf(
                TextBlock(id = "", text = "Diagram", updatedAt = NOW),
                TextBlock(id = "", text = "See missing.png here", updatedAt = NOW)
            ),
            blocksOf("<img src=\"missing.png\" alt=\"Diagram\">\n\nSee <img src=\"pics/missing.png\"> here")
        )
    }

    @Test
    fun aLinkOnItsOwnLineAndAnIframeStayText() {
        assertEquals(
            listOf(
                TextBlock(id = "", text = "https://example.com/page", updatedAt = NOW),
                TextBlock(id = "", text = "https://www.youtube.com/embed/xyz", updatedAt = NOW),
                TextBlock(id = "", text = "https://example.com/embed", updatedAt = NOW)
            ),
            blocksOf(
                "https://example.com/page\n\n" +
                    "<iframe src=\"https://www.youtube.com/embed/xyz\" width=\"560\"></iframe>\n\n" +
                    "<div>\n<iframe src=\"https://example.com/embed\"></iframe>\n</div>"
            )
        )
    }

    @Test
    fun footnotesStayAsPlainText() {
        assertEquals(
            listOf(
                TextBlock(id = "", text = "Water boils at 100°C[^1] and freezes at 0°C[^2][^3].", updatedAt = NOW),
                TextBlock(id = "", text = "[^1]: Celsius", updatedAt = NOW),
                TextBlock(id = "", text = "[^2]: https://example.com", updatedAt = NOW),
                TextBlock(id = "", text = "[^3]: Measured at sea level", updatedAt = NOW)
            ),
            blocksOf(
                "Water boils at 100°C[^1] and freezes at 0°C[^2][^3].\n\n" +
                    "[^1]: Celsius\n[^2]: https://example.com\n\n[^3]: Measured at sea level"
            )
        )
    }

    @Test
    fun aFootnoteNamedLikeAnImportedFileStaysAsPlainText() {
        val linkResolver = FakeLinkResolver(attachmentPathsByTarget = mapOf("chart.png" to "Notes/chart.png"))
        val converted = convert("See the chart[^1].\n\n[^1]: chart.png", linkResolver = linkResolver)

        assertEquals(listOf("See the chart[^1].", "[^1]: chart.png"), converted.blocks.map { (it as TextBlock).text })
        assertEquals(emptyList(), converted.pendingAttachments)
    }

    @Test
    fun ordinaryReferenceLinksStillUseTheirDefinition() {
        assertEquals(
            listOf(TextBlock(id = "", text = "Read the site (https://example.com) today", updatedAt = NOW)),
            blocksOf("Read [the site][ref] today\n\n[ref]: https://example.com")
        )
    }

    @Test
    fun aFrontMatterTitleIsUsedAndTheFrontMatterIsHandedOn() {
        val converted = convert("---\ntitle: Real title\ntags: [work]\n---\n# Real title\n\nBody")

        assertEquals("Real title", converted.title)
        assertEquals(listOf(TextBlock(id = "", text = "Body", updatedAt = NOW)), converted.blocks.map { it.withId("") })
        assertEquals(
            listOf(
                FrontMatterField("title", FrontMatterValue.Single("Real title")),
                FrontMatterField("tags", FrontMatterValue.Many(listOf("work")))
            ),
            converted.frontMatter
        )
    }

    @Test
    fun tagsWrittenInTheTextAreCollectedAndStayInTheText() {
        val converted = convert("Working on the #importer and #ideas/2026 today, not #42 or `#code` or \\#escaped")

        assertEquals(listOf("importer", "ideas/2026"), converted.inlineTags)
        assertEquals(
            "Working on the #importer and #ideas/2026 today, not #42 or #code or #escaped",
            (converted.blocks.single() as TextBlock).text
        )
    }

    @Test
    fun aCalloutBecomesACalloutBlockWithItsBodyIndentedUnderIt() {
        assertEquals(
            listOf(
                CalloutBlock(id = "", text = "Remember", calloutTypeName = "INFO", updatedAt = NOW),
                TextBlock(id = "", text = "Back up your vault.", indentationLevel = 1, updatedAt = NOW),
                BulletedListBlock(id = "", text = "Twice a week", indentationLevel = 1, updatedAt = NOW)
            ),
            blocksOf("> [!info] Remember\n> Back up your vault.\n>\n> - Twice a week")
        )
    }

    @Test
    fun aCalloutWithoutATitleLetsItsTypeNameShowAndOtherTypesKeepTheirName() {
        assertEquals(
            listOf(
                CalloutBlock(id = "", text = "", calloutTypeName = "TIP", updatedAt = NOW),
                TextBlock(id = "", text = "Stay hydrated.", indentationLevel = 1, updatedAt = NOW),
                CalloutBlock(id = "", text = "Idea", calloutTypeName = "NOTE", updatedAt = NOW),
                TextBlock(id = "", text = "Write it down.", indentationLevel = 1, updatedAt = NOW)
            ),
            blocksOf("> [!TIP]\n> Stay hydrated.\n\n> [!idea]\n> Write it down.")
        )
    }

    @Test
    fun inlineCommentsAreRemovedAndBlockCommentsBecomeAClosedToggle() {
        assertEquals(
            listOf(
                TextBlock(id = "", text = "Call Ann tomorrow", updatedAt = NOW),
                ToggleBlock(id = "", text = "Comment", isExpanded = false, updatedAt = NOW),
                TextBlock(id = "", text = "Private draft", indentationLevel = 1, updatedAt = NOW)
            ),
            blocksOf("Call Ann %%she prefers mornings%% tomorrow\n\n%%\nPrivate draft\n%%")
        )
    }

    @Test
    fun blockIdsAtTheEndOfABlockAreRemoved() {
        assertEquals(
            listOf(
                TextBlock(id = "", text = "Buy milk", updatedAt = NOW),
                BulletedListBlock(id = "", text = "item", updatedAt = NOW)
            ),
            blocksOf("Buy milk ^groceries\n\n- item ^abc-123")
        )
    }

    @Test
    fun inlineMathKeepsItsSourceExactlyAsWritten() {
        assertEquals(
            listOf(TextBlock(id = "", text = "Area \$x\\_1 + y\\{2\\}\$ done", updatedAt = NOW)),
            blocksOf("Area \$x\\_1 + y\\{2\\}\$ done")
        )
    }

    @Test
    fun aWikiEmbedOfAnImportedFileBecomesItsOwnBlockWhereverItIs() {
        val linkResolver = FakeLinkResolver(
            attachmentPathsByTarget = mapOf("a.png" to "Notes/a.png", "b.png" to "Notes/b.png", "report.pdf" to "Notes/report.pdf")
        )
        val converted = convert(
            "![[a.png]]\n![[b.png|300]]\n\n- ![[a.png]]\n\n> [!tip] Setup\n> ![[b.png]]\n\nRead this ![[report.pdf#page=2]] first",
            linkResolver = linkResolver
        )

        assertEquals(
            listOf(
                ImageBlock(id = "", updatedAt = NOW),
                ImageBlock(id = "", updatedAt = NOW),
                ImageBlock(id = "", updatedAt = NOW),
                CalloutBlock(id = "", text = "Setup", calloutTypeName = "TIP", updatedAt = NOW),
                ImageBlock(id = "", indentationLevel = 1, updatedAt = NOW),
                TextBlock(id = "", text = "Read this", updatedAt = NOW),
                DocumentBlock(id = "", fileName = "report.pdf", updatedAt = NOW),
                TextBlock(id = "", text = "first", updatedAt = NOW)
            ),
            converted.blocks.map { it.withId("") }
        )
        assertEquals(
            listOf("Notes/a.png", "Notes/b.png", "Notes/a.png", "Notes/b.png", "Notes/report.pdf"),
            converted.pendingAttachments.map { it.relativePath }
        )
    }

    @Test
    fun aWikiEmbedOfSomethingNotInTheImportStaysText() {
        assertEquals(listOf(TextBlock(id = "", text = "See missing.png here", updatedAt = NOW)), blocksOf("See ![[missing.png]] here"))
    }

    @Test
    fun aListItemThatStartsWithAnImageHasNoEmptyBulletInFrontOfIt() {
        val linkResolver = FakeLinkResolver(attachmentPathsByTarget = mapOf("a.png" to "Notes/a.png"))

        assertEquals(
            listOf(
                ImageBlock(id = "", updatedAt = NOW),
                TextBlock(id = "", text = "the chart", updatedAt = NOW),
                CheckboxBlock(id = "", text = "", updatedAt = NOW),
                ImageBlock(id = "", indentationLevel = 1, updatedAt = NOW)
            ),
            blocksOf("- ![](a.png) the chart\n- [ ] ![](a.png)", linkResolver)
        )
    }

    /** Checks that links to imported notes inside a sentence stay links, while table cells and unknown notes show only the words. */
    @Test
    fun linksToImportedNotesInsideASentenceBecomeNoteLinks() {
        val linkResolver = FakeLinkResolver(noteIdsByTarget = mapOf("Project A" to "note-a", "Meetings.md" to "note-m"))

        val blocks = blocksOf(
            "See [[Project A|the project]], [notes](Meetings.md) and [[Deleted]] today\n\n| Link |\n| --- |\n| [[Project A]] |",
            linkResolver
        )

        assertEquals("See [the project](emberr://note/note-a), [notes](emberr://note/note-m) and Deleted today", (blocks[0] as TextBlock).text)
        assertEquals(listOf(listOf("Link"), listOf("Project A")), (blocks[1] as TableBlock).rows)
    }

    @Test
    fun aListItemThatIsOnlyALinkToAnImportedNoteBecomesALinkedNote() {
        val linkResolver = FakeLinkResolver(
            noteIdsByTarget = mapOf("Project A" to "note-a", "Project B" to "note-b", "Meetings.md" to "note-m")
        )

        assertEquals(
            listOf(
                LinkedNoteBlock(id = "", linkedNoteId = "note-a", updatedAt = NOW),
                LinkedNoteBlock(id = "", linkedNoteId = "note-b", updatedAt = NOW),
                LinkedNoteBlock(id = "", linkedNoteId = "note-m", indentationLevel = 1, updatedAt = NOW),
                BulletedListBlock(id = "", text = "Deleted note", updatedAt = NOW),
                BulletedListBlock(id = "", text = "Some idea, see [Project A](emberr://note/note-a)", updatedAt = NOW),
                CheckboxBlock(id = "", text = "[Project A](emberr://note/note-a)", updatedAt = NOW)
            ),
            blocksOf(
                "- [[Project A]]\n- [[Project B|B (paused)]]\n    - [Meetings](Meetings.md)\n- [[Deleted note]]\n" +
                    "- Some idea, see [[Project A]]\n- [ ] [[Project A]]",
                linkResolver
            )
        )
    }

    @Test
    fun tasksPluginFieldsOnACheckboxBecomeItsReminderAndRepeatRule() {
        val dueAt = LocalDateTime(2026, 11, 1, 9, 0).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

        assertEquals(
            listOf(
                CheckboxBlock(
                    id = "",
                    text = "Pay rent #home",
                    reminderTimestamp = dueAt,
                    recurrenceRule = RecurrenceRule(RecurrenceFrequency.MONTHLY),
                    updatedAt = NOW
                ),
                BulletedListBlock(id = "", text = "Not a task 📅 2026-11-01", updatedAt = NOW)
            ),
            blocksOf("- [ ] Pay rent 🔁 every month #home 📅 2026-11-01\n- Not a task 📅 2026-11-01")
        )
    }
}
