// Splits a file into small sections that are each shown in their own text field, so typing stays fast in long files.
package com.emberr.presentation.markdownfile.sections

import com.emberr.presentation.markdownfile.editing.lineEndFrom
import com.emberr.presentation.markdownfile.editing.lineStartFrom
import com.emberr.presentation.markdownfile.preview.MarkdownLines

private const val FULL_SECTION_LENGTH = 1_000
private const val LARGEST_SECTION_LENGTH = 2_000
private const val SECTIONS_BESIDE_AN_EDIT = 2
private const val ASIDE_TAG_NAME = "aside"

/** Some whole lines of the file; the line break to the next section belongs to neither of the two, and a box is a section of its own. */
data class FileSection(val id: String, val start: Int, val text: String, val isBox: Boolean = false) {
    val end: Int get() = start + text.length
}

/** Where a section is in the file, before it has an id. */
private data class SectionRange(val start: Int, val end: Int, val isBox: Boolean) {
    /** Makes a section of this part of the text. */
    fun toSection(id: String, fileText: String): FileSection = FileSection(id, start, fileText.substring(start, end), isBox)
}

/** The whole file as sections; a callout, table, code block or underlined heading is never split. */
class FileSections internal constructor(
    val text: String,
    val all: List<FileSection>,
    private val isMarkdown: Boolean,
    private val nextNumber: Int
) {
    /** Finds the section a position in the file is in. */
    fun sectionAt(position: Int): FileSection = all[indexAt(position)]

    /** Finds a section by its id, or returns null when it is gone. */
    fun sectionWith(id: String): FileSection? = all.firstOrNull { section -> section.id == id }

    /** Gives the sections around a part of the file as one text, which is all an edit there needs to look at. */
    fun windowAround(start: Int, end: Int): EditWindow {
        val firstSection = all[maxOf(indexAt(start) - SECTIONS_BESIDE_AN_EDIT, 0)]
        val lastSection = all[minOf(indexAt(end) + SECTIONS_BESIDE_AN_EDIT, all.lastIndex)]
        return EditWindow(text, firstSection.start, lastSection.end)
    }

    /** Returns the sections of a changed text; untouched ones stay the same, and the one being typed in keeps its id. */
    fun changedTo(newText: String, oldCursor: Int, newCursor: Int): FileSections {
        if (newText == text) return this
        val change = textChangeBetween(text, newText, oldCursor)
        val touchedIndexes = indexesTouchedBy(change, newText)
        val sectionsAbove = all.subList(0, touchedIndexes.first)
        val sectionsBelow = all.subList(touchedIndexes.last + 1, all.size)
        val oldIdByNewStart = oldIdsByNewStart(all.slice(touchedIndexes), change)
        val newRanges = sectionRangesFrom(
            text = newText,
            start = all[touchedIndexes.first].start,
            isMarkdown = isMarkdown,
            longestLength = LARGEST_SECTION_LENGTH,
            keptStarts = oldIdByNewStart.keys,
            startsBelow = sectionsBelow.mapTo(HashSet()) { section -> section.start + change.lengthChange }
        )
        val untouchedSections = movedSectionsAfter(newRanges.last().end, sectionsBelow, change)

        val typedSectionId = sectionAt(oldCursor).id
        val isTypedSectionKept = (sectionsAbove + untouchedSections).any { section -> section.id == typedSectionId } ||
            newRanges.any { range -> oldIdByNewStart[range.start] == typedSectionId }
        val newSections = newRanges.mapIndexed { index, range ->
            val takesTypedSectionId = !isTypedSectionKept && newCursor in range.start..range.end
            val ownId = oldIdByNewStart[range.start] ?: "${nextNumber + index}"
            range.toSection(if (takesTypedSectionId) typedSectionId else ownId, newText)
        }
        return FileSections(newText, sectionsAbove + newSections + untouchedSections, isMarkdown, nextNumber + newRanges.size)
    }

    /** Finds the sections to split again: the changed ones and one on each side, or all when a box far away can change. */
    private fun indexesTouchedBy(change: TextChange, newText: String): IntRange {
        if (isMarkdown && changesAsideTag(change, newText)) return all.indices
        val firstIndex = maxOf(indexAt(change.start) - 1, 0)
        val lastIndex = minOf(indexAt(change.oldEnd) + 1, all.lastIndex)
        return firstIndex..lastIndex
    }

    /** Maps where sections start after a change to their ids, without the ones whose start was deleted. */
    private fun oldIdsByNewStart(sections: List<FileSection>, change: TextChange): Map<Int, String> {
        val idByNewStart = mutableMapOf<Int, String>()
        for (section in sections) {
            val newStart = change.newPositionOf(section.start) ?: continue
            idByNewStart.putIfAbsent(newStart, section.id)
        }
        return idByNewStart
    }

    /** Returns the sections below the ones that were split again, moved by how much longer or shorter the text got. */
    private fun movedSectionsAfter(splitEnd: Int, sectionsBelow: List<FileSection>, change: TextChange): List<FileSection> =
        sectionsBelow
            .map { section -> section.copy(start = section.start + change.lengthChange) }
            .filter { section -> section.start > splitEnd }

    /** Splits the same text again, as Markdown or as plain text; no section keeps its id, because they all look different. */
    fun splitAgain(asMarkdown: Boolean): FileSections = fileSectionsOf(text, asMarkdown, firstNumber = nextNumber)

    /** Finds the last section that starts at or before a position. */
    private fun indexAt(position: Int): Int {
        val foundIndex = all.binarySearchBy(position) { section -> section.start }
        val indexOfNextSection = -foundIndex - 1
        return if (foundIndex >= 0) foundIndex else maxOf(indexOfNextSection - 1, 0)
    }

    /** Whether the changed lines hold an aside tag, which can open or close a box far away from it. */
    private fun changesAsideTag(change: TextChange, newText: String): Boolean =
        linesAround(text, change.start, change.oldEnd).contains(ASIDE_TAG_NAME, ignoreCase = true) ||
            linesAround(newText, change.start, change.newEnd).contains(ASIDE_TAG_NAME, ignoreCase = true)
}

/** Splits a whole file into sections, whose ids count up from a number. */
fun fileSectionsOf(text: String, isMarkdown: Boolean, firstNumber: Int = 0): FileSections {
    val ranges = sectionRangesFrom(text, start = 0, isMarkdown = isMarkdown, longestLength = FULL_SECTION_LENGTH)
    val sections = ranges.mapIndexed { index, range -> range.toSection("${firstNumber + index}", text) }
    return FileSections(text, sections, isMarkdown, nextNumber = firstNumber + sections.size)
}

/** Puts blocks together until a section is long enough, a box or a kept section starts, and stops where an untouched section starts. */
private fun sectionRangesFrom(
    text: String,
    start: Int,
    isMarkdown: Boolean,
    longestLength: Int,
    keptStarts: Set<Int> = emptySet(),
    startsBelow: Set<Int> = emptySet()
): List<SectionRange> {
    val lines = MarkdownLines(text, start)
    val ranges = mutableListOf<SectionRange>()
    var sectionStart = start
    var lineIndex = 0
    while (lineIndex < lines.all.size) {
        val isBox = isMarkdown && lines.isBoxStart(lineIndex)
        lineIndex = when {
            !isMarkdown -> lineIndex + 1
            lineIndex == 0 && start == 0 -> maxOf(lines.frontMatterEndIndex(), lines.blockEndIndexFrom(0))
            else -> lines.blockEndIndexFrom(lineIndex)
        }
        val blockEnd = lines.all[lineIndex - 1].end
        val nextStart = blockEnd + 1
        val isAtUntouchedSection = nextStart in startsBelow
        val isSectionDone = lineIndex == lines.all.size ||
            isAtUntouchedSection ||
            isBox ||
            (isMarkdown && lines.isBoxStart(lineIndex)) ||
            nextStart in keptStarts ||
            blockEnd - sectionStart >= longestLength
        if (isSectionDone) {
            ranges += SectionRange(sectionStart, blockEnd, isBox)
            sectionStart = nextStart
        }
        if (isAtUntouchedSection) break
    }
    return ranges
}

/** Returns the whole lines that a part of the text is on. */
private fun linesAround(text: String, start: Int, end: Int): String =
    text.substring(lineStartFrom(text, start), lineEndFrom(text, end))
