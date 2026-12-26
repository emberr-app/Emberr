// Edits around headings that are marked by a hidden "===" or "---" line under them.
package com.emberr.presentation.markdownfile.editing

import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.SourceRange
import com.emberr.presentation.markdownfile.preview.UnderlinedHeading
import com.emberr.presentation.markdownfile.preview.canBeUnderlinedHeading

private const val LARGE_HEADING_UNDERLINE = "==="

/** Turns the heading at a position into normal text, or returns the text as it is when there is none. */
internal fun textWithoutUnderlineAt(text: String, position: Int, preview: MarkdownPreview): String {
    val heading = preview.underlinedHeadingAt(position) ?: return text
    return text.removeRange(heading.title.end, heading.underline.end)
}

/** Splits the heading at the cursor: the words before it stay the heading, and the others go below as normal text. */
internal fun textWithUnderlinedHeadingSplit(
    text: String,
    cursor: Int,
    line: MarkedLine,
    heading: UnderlinedHeading,
    preview: MarkdownPreview
): EditedText {
    val underline = text.substring(heading.title.end, heading.underline.end)
    val split = textWithLineSplit(text, cursor, line, preview)
    val titleEnd = lineStartFrom(split.text, split.cursor) - 1
    val oldUnderlineStart = lineEndFrom(split.text, split.cursor)
    val newText = split.text
        .removeRange(oldUnderlineStart, oldUnderlineStart + underline.length)
        .replaceRange(titleEnd, titleEnd, underline)
    return EditedText(newText, split.cursor + underline.length)
}

/** Handles deleting the line break above or below an underlined heading, or returns null when the edit does something else. */
internal fun textWithLineBreakDeletedBesideHeading(text: String, edit: TextEdit, preview: MarkdownPreview): EditedText? {
    if (!edit.deletesOneLineBreakIn(text)) return null
    val isBackspaceBeforeTitle = edit.isBackspace && preview.underlinedHeadings.any { heading -> heading.title.start == edit.end }
    if (isBackspaceBeforeTitle) return EditedText(textWithoutUnderlineAt(text, edit.end, preview), edit.end)

    val headingAbove = preview.underlinedHeadings.firstOrNull { heading ->
        edit.start == heading.title.end || edit.start == heading.underline.end
    } ?: return null
    return textWithNextLineJoined(text, headingAbove, preview) ?: EditedText(text, if (edit.isBackspace) edit.end else edit.start)
}

/** Moves the words of the line under a heading to the end of its title, or returns null when that line can't be joined. */
private fun textWithNextLineJoined(text: String, heading: UnderlinedHeading, preview: MarkdownPreview): EditedText? {
    val nextLineStart = heading.underline.end + 1
    if (nextLineStart > text.length) return null
    if (preview.fixedRanges.any { range -> nextLineStart in range.start..range.end }) return null

    val nextLine = markedLineAt(text, nextLineStart, preview)
    val words = text.substring(nextLine.textStart, nextLine.end)
    val underline = text.substring(heading.title.end, heading.underline.end)
    val joinedEnd = preview.underlinedHeadingAt(nextLineStart)?.underline?.end ?: nextLine.end
    return EditedText(text.replaceRange(heading.title.end, joinedEnd, words + underline), heading.title.end)
}

/** Drops the underline when its title was deleted or became something else, so it doesn't turn into a divider. */
internal fun withoutLeftOverUnderline(
    oldText: String,
    oldPreview: MarkdownPreview,
    edit: TextEdit,
    result: EditedText,
    newPreview: MarkdownPreview
): EditedText {
    if (edit.inserted == "\n") return result
    val heading = oldPreview.underlinedHeadings.firstOrNull { heading -> edit.end in heading.title.start..heading.title.end }
        ?: return result
    val underline = oldText.substring(heading.title.end, heading.underline.end)
    val underlineStart = heading.title.end + result.text.length - oldText.length
    val isStillThere = underlineStart >= 0 && result.text.startsWith(underline, underlineStart)
    val isStillHeading = newPreview.underlinedHeadings.any { newHeading -> newHeading.title.end == underlineStart }
    if (!isStillThere || isStillHeading) return result
    return EditedText(
        text = result.text.removeRange(underlineStart, underlineStart + underline.length),
        cursor = minOf(result.cursor, underlineStart)
    )
}

/** Keeps an empty line above a divider when words land right above it, because "---" would make them a heading. */
internal fun withDividerKeptApart(
    oldText: String,
    oldPreview: MarkdownPreview,
    edit: TextEdit,
    result: EditedText,
    newPreview: MarkdownPreview
): EditedText {
    val lengthChange = result.text.length - oldText.length
    /** Whether a line was a divider below the edit before. */
    fun wasDivider(line: SourceRange): Boolean = oldPreview.drawnLines.any { oldLine ->
        oldLine.start >= edit.end && oldLine.start + lengthChange == line.start
    }
    val newHeading = newPreview.underlinedHeadings.firstOrNull { heading -> wasDivider(heading.underline) } ?: return result
    val dividerStart = newHeading.underline.start
    val cursor = if (result.cursor >= dividerStart) result.cursor + 1 else result.cursor
    return EditedText(result.text.replaceRange(dividerStart, dividerStart, "\n"), cursor)
}

/** Goes to a line below when "===" was just typed under words, which makes them a heading, or returns null for anything else. */
internal fun withTypedHeadingUnderline(result: EditedText): EditedText? {
    val lineStart = lineStartFrom(result.text, result.cursor)
    val lineEnd = lineEndFrom(result.text, result.cursor)
    if (lineStart == 0 || result.text.substring(lineStart, lineEnd) != LARGE_HEADING_UNDERLINE) return null
    val lineAbove = result.text.substring(lineStartFrom(result.text, lineStart - 1), lineStart - 1)
    if (!canBeUnderlinedHeading(lineAbove)) return null
    return EditedText(result.text.replaceRange(lineEnd, lineEnd, "\n"), lineEnd + 1)
}
