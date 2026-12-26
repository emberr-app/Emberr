// Edits text with bold, links and other formatting, so hidden markers are never left half deleted.
package com.emberr.presentation.markdownfile.editing

import com.emberr.presentation.markdownfile.preview.InlineFormatRange
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.SourceRange

/** Makes an edit and keeps, moves or removes the markers around it. */
fun textWithInlineEdit(text: String, edit: TextEdit, preview: MarkdownPreview): EditedText {
    if (edit.start == edit.end) return textWithInsertion(text, edit, preview)
    val visibleEdit = edit.onVisibleText(text, preview)?.withWholeFootnotes(preview)
        ?: return EditedText(text, if (edit.isBackspace) edit.end else edit.start)
    val hasMarkersInside = preview.inlineMarkers.any { it.start >= visibleEdit.start && it.end <= visibleEdit.end }
    if (visibleEdit.inserted.isNotEmpty() && !hasMarkersInside) return textWithPlainEdit(text, visibleEdit)

    val emptiedFormats = formatsEmptiedBy(text, visibleEdit, preview)
    val wholeEdit = if (visibleEdit.inserted.isEmpty()) visibleEdit.withTouchingMarkers(preview) else visibleEdit
    return textWithMarkersKept(text, wholeEdit, emptiedFormats, preview)
}

/** Inserts text; Markdown doesn't allow spaces at the edges of formatted words, and a backslash must stay beside its character. */
private fun textWithInsertion(text: String, edit: TextEdit, preview: MarkdownPreview): EditedText {
    val start = positionOutsideFootnote(edit.start, preview.inlineFormats)
    val escapeBeforeCursor = preview.inlineFormats.firstOrNull { format ->
        format.closing.start == format.closing.end && format.opening.end == start
    }
    val position = when {
        edit.inserted.isBlank() -> positionOutsideTouchingFormats(start, preview.inlineFormats)
        escapeBeforeCursor != null -> escapeBeforeCursor.opening.start
        else -> start
    }
    return textWithPlainEdit(text, edit.copy(start = position, end = position))
}

/** Moves a position in a footnote's number to before or after it, because other letters there would make it lose its note. */
private fun positionOutsideFootnote(position: Int, formats: List<InlineFormatRange>): Int {
    val footnote = formats.firstOrNull { format ->
        format.isFootnote && position > format.opening.start && position < format.closing.end
    } ?: return position
    return if (position <= footnote.opening.end) footnote.opening.start else footnote.closing.end
}

/** Extends an edit over all of a footnote it touches, because half a number would lead to another note. */
private fun TextEdit.withWholeFootnotes(preview: MarkdownPreview): TextEdit {
    val touchedFootnotes = preview.inlineFormats.filter { format ->
        format.isFootnote && start < format.closing.start && end > format.opening.end
    }
    return copy(
        start = minOf(start, touchedFootnotes.minOfOrNull { footnote -> footnote.opening.start } ?: start),
        end = maxOf(end, touchedFootnotes.maxOfOrNull { footnote -> footnote.closing.end } ?: end)
    )
}

/** Moves a position at the very start or end of formatted words to the other side of their markers. */
fun positionOutsideTouchingFormats(position: Int, formats: List<InlineFormatRange>): Int {
    var outside = position
    for (format in formats.sortedBy { it.closing.start }) {
        val hasClosing = format.closing.start < format.closing.end
        if (hasClosing && outside == format.closing.start) outside = format.closing.end
    }
    if (outside != position) return outside
    for (format in formats.sortedByDescending { it.opening.start }) {
        if (outside == format.opening.end) outside = format.opening.start
    }
    return outside
}

/** Moves the ends of a deletion off the markers, or returns null when there is nothing visible to delete. */
private fun TextEdit.onVisibleText(text: String, preview: MarkdownPreview): TextEdit? {
    val markers = preview.inlineMarkers
    val deletesOneCharacter = end == start + 1 && inserted.isEmpty()
    if (deletesOneCharacter && markers.any { it.containsCharacter(start) }) {
        var index = start
        val step = if (isBackspace) -1 else 1
        while (markers.any { it.containsCharacter(index) }) index += step
        if (index !in text.indices || text[index] == '\n') return null
        return copy(start = index, end = index + 1)
    }

    var visibleStart = markers.firstOrNull { start > it.start && start < it.end }?.start ?: start
    var visibleEnd = markers.firstOrNull { end > it.start && end < it.end }?.end ?: end
    for (marker in markers.sortedBy { it.start }) {
        if (marker.start == visibleStart && marker.end <= visibleEnd) visibleStart = marker.end
    }
    for (marker in markers.sortedByDescending { it.end }) {
        if (marker.end == visibleEnd && marker.start >= visibleStart) visibleEnd = marker.start
    }
    return if (visibleStart < visibleEnd) copy(start = visibleStart, end = visibleEnd) else null
}

/** Finds the formats that have no visible text left after the deletion. */
private fun formatsEmptiedBy(text: String, edit: TextEdit, preview: MarkdownPreview): List<InlineFormatRange> =
    preview.inlineFormats.filter { format ->
        val formattedRange = format.opening.end until format.closing.start
        val isTouched = edit.start < format.closing.start && edit.end > format.opening.end
        isTouched && formattedRange.all { index ->
            val isDeleted = index in edit.start until edit.end
            isDeleted || text[index].isWhitespace() || preview.inlineMarkers.any { it.containsCharacter(index) }
        }
    }

/** Extends a deletion over the markers right beside it, so they can be put back around the text that stays. */
private fun TextEdit.withTouchingMarkers(preview: MarkdownPreview): TextEdit {
    var wholeStart = start
    var wholeEnd = end
    for (format in preview.inlineFormats.sortedBy { it.closing.start }) {
        if (format.closing.start == wholeEnd) wholeEnd = format.closing.end
    }
    for (format in preview.inlineFormats.sortedByDescending { it.opening.start }) {
        if (format.opening.end == wholeStart) wholeStart = format.opening.start
    }
    return copy(start = wholeStart, end = wholeEnd)
}

/** Replaces text and puts back the markers whose words partly remain, with spaces outside them, where Markdown allows them. */
private fun textWithMarkersKept(
    text: String,
    edit: TextEdit,
    emptiedFormats: List<InlineFormatRange>,
    preview: MarkdownPreview
): EditedText {
    val remainingFormats = preview.inlineFormats.filter { it !in emptiedFormats }
    val keptClosings = closingsToPutBack(text, edit, remainingFormats)
    val keptOpenings = openingsToPutBack(text, edit, remainingFormats)

    val emptiedMarkers = emptiedFormats.flatMap { listOf(it.opening, it.closing) }
    val textBefore = textWithoutRanges(text, 0, edit.start, emptiedMarkers)
    val textAfter = textWithoutRanges(text, edit.end, text.length, emptiedMarkers)
    val wordsBefore = if (keptClosings.isEmpty()) textBefore else textBefore.trimEnd(' ')
    val wordsAfter = if (keptOpenings.isEmpty()) textAfter else textAfter.trimStart(' ')
    val spacesBefore = textBefore.substring(wordsBefore.length)
    val spacesAfter = textAfter.substring(0, textAfter.length - wordsAfter.length)

    val newStart = wordsBefore + keptClosings + spacesBefore + edit.inserted
    val cursor = when {
        edit.inserted.isNotEmpty() || spacesBefore.isNotEmpty() -> newStart.length
        keptClosings.isNotEmpty() -> wordsBefore.length
        spacesAfter.isEmpty() -> newStart.length + keptOpenings.length
        else -> newStart.length
    }
    return EditedText(newStart + spacesAfter + keptOpenings + wordsAfter, cursor)
}

/** Joins the deleted closing markers of formats whose words before the edit stay. */
private fun closingsToPutBack(text: String, edit: TextEdit, formats: List<InlineFormatRange>): String =
    formats
        .filter { it.closing.isDeletedBy(edit) && !it.opening.isDeletedBy(edit) }
        .sortedBy { it.closing.start }
        .joinToString("") { text.substring(it.closing.start, it.closing.end) }

/** Joins the deleted opening markers of formats whose words after the edit stay. */
private fun openingsToPutBack(text: String, edit: TextEdit, formats: List<InlineFormatRange>): String =
    formats
        .filter { it.opening.isDeletedBy(edit) && !it.closing.isDeletedBy(edit) }
        .sortedBy { it.opening.start }
        .joinToString("") { text.substring(it.opening.start, it.opening.end) }

/** Whether the edit deletes this marker. */
private fun SourceRange.isDeletedBy(edit: TextEdit): Boolean = start >= edit.start && end <= edit.end && start < end

/** Copies part of the text, leaving out the ranges that lie in it. */
internal fun textWithoutRanges(text: String, start: Int, end: Int, leftOut: List<SourceRange>): String {
    val copiedText = StringBuilder()
    var position = start
    for (range in leftOut.sortedBy { it.start }) {
        if (range.start < position || range.end > end) continue
        copiedText.append(text, position, range.start)
        position = range.end
    }
    copiedText.append(text, position, end)
    return copiedText.toString()
}
