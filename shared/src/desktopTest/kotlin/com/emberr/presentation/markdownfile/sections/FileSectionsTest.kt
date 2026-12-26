// Checks that a file split into sections never loses text and keeps the section you type in.
package com.emberr.presentation.markdownfile.sections

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

private const val RANDOM_SEED = 7
private const val EDIT_COUNT = 500
private const val LONGEST_DELETION = 300

/** Tests how sections follow the changes in a file. */
class FileSectionsTest {

    private val paragraph = "Some words on a line of their own. ".repeat(10)
    private val table = "| a | b |\n| --- | --- |\n" + "| one | two |\n".repeat(200)
    private val longFile = "$paragraph\n\n$paragraph\n".repeat(10) + table + "\n> [!note]\n> text\n\n" + "$paragraph\n".repeat(20)

    /** The sections put back together are the file, whatever is typed or deleted, because edits are written at their positions. */
    @Test
    fun sectionsAlwaysMatchTheFile() {
        val random = Random(RANDOM_SEED)
        val typedTexts = listOf("a", "\n", "```\n", "<aside>\n", "</aside>\n", "===\n", "---\n", "|", "> ", paragraph, "")
        var sections = fileSectionsOf(longFile, isMarkdown = true)
        repeat(EDIT_COUNT) {
            val start = random.nextInt(sections.text.length + 1)
            val end = minOf(start + random.nextInt(LONGEST_DELETION), sections.text.length)
            val typedText = typedTexts.random(random)
            val newText = sections.text.replaceRange(start, end, typedText)
            sections = sections.changedTo(newText, oldCursor = end, newCursor = start + typedText.length)

            assertEquals(newText, sections.all.joinToString("\n") { section -> section.text })
            for (section in sections.all) assertEquals(section.text, newText.substring(section.start, section.end))
            assertEquals(sections.all.size, sections.all.map { section -> section.id }.distinct().size)
        }
    }

    /** A table longer than a section stays whole. */
    @Test
    fun longTableIsNotSplit() {
        val sections = fileSectionsOf(longFile, isMarkdown = true)
        val tableStart = longFile.indexOf(table)
        assertEquals(sections.sectionAt(tableStart), sections.sectionAt(tableStart + table.length - 2))
    }

    /** Every box is a section of its own, also one that was just typed, because boxes have narrower text than the lines around them. */
    @Test
    fun boxesHaveTheirOwnSection() {
        val file = "a\n> quote\n> more\nb\n```\n> code\n```\n<aside>\nc\n</aside>\nd\ne"
        val sections = fileSectionsOf(file, isMarkdown = true)
        assertEquals(listOf("> quote\n> more", "```\n> code\n```", "<aside>\nc\n</aside>"), boxesOf(sections))

        val start = file.length - 1
        val typedSections = sections.changedTo(file.replaceRange(start, start, "> "), oldCursor = start, newCursor = start + 2)
        assertEquals(boxesOf(sections) + "> e", boxesOf(typedSections))
    }

    /** Returns the texts of the sections that are boxes. */
    private fun boxesOf(sections: FileSections): List<String> =
        sections.all.filter { section -> section.isBox }.map { section -> section.text }

    /** Changing between preview and plain text keeps the text but no id, or parts of the old page would stay on screen. */
    @Test
    fun splittingAgainGivesNewIds() {
        val sections = fileSectionsOf(longFile, isMarkdown = true)
        val plainSections = sections.splitAgain(asMarkdown = false)
        assertEquals(longFile, plainSections.all.joinToString("\n") { section -> section.text })
        val oldIds = sections.all.map { section -> section.id }.toSet()
        assertEquals(emptyList(), plainSections.all.filter { section -> section.id in oldIds })
    }

    /** Typing, Enter and Backspace at a section's edges keep its id, or the keyboard would leave the text field. */
    @Test
    fun typedSectionKeepsItsId() {
        val sections = fileSectionsOf(longFile, isMarkdown = true)
        val typedSection = sections.all[2]
        val end = typedSection.end

        val afterEnter = sections.changedTo(longFile.replaceRange(end, end, "\n"), oldCursor = end, newCursor = end + 1)
        assertEquals(typedSection.id, afterEnter.sectionAt(end + 1).id)
        assertEquals(sections.all.map { section -> section.id }, afterEnter.all.map { section -> section.id })

        val afterBackspace = afterEnter.changedTo(longFile, oldCursor = end + 1, newCursor = end)
        assertEquals(sections.all, afterBackspace.all)
    }
}
