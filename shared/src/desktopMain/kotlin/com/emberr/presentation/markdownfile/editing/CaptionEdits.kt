// Keeps typing, deleting and the cursor inside the words under a picture, so the picture's address never gets damaged.
package com.emberr.presentation.markdownfile.editing

import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.PreviewPicture
import com.emberr.presentation.markdownfile.preview.SourceRange

/** Edits the words under a picture, or returns null when the edit is Enter, reaches outside the line or replaces all of it. */
fun textWithCaptionEdit(text: String, edit: TextEdit, preview: MarkdownPreview): EditedText? {
    val picture = preview.captionedPictureAt(edit.start) ?: return null
    val caption = picture.editableCaption ?: return null
    val replacesWholeLine = edit.start < caption.start && edit.end > caption.end
    if (edit.inserted == "\n" || edit.end > picture.sourceRange.end || replacesWholeLine) return null

    val start = edit.start.coerceIn(caption.start, caption.end)
    val end = edit.end.coerceIn(caption.start, caption.end)
    if (edit.isBackspace && start == end) return textAfterBackspaceAtCaptionEdge(text, edit, caption)
    return textWithPlainEdit(text, TextEdit(start, end, captionTextOf(edit.inserted)))
}

/** Deletes the picture when its caption is empty, or the caption's last letter when the cursor is behind it. */
private fun textAfterBackspaceAtCaptionEdge(text: String, edit: TextEdit, caption: SourceRange): EditedText = when {
    caption.start == caption.end -> textWithoutLineAt(text, caption.start)
    edit.end > caption.end -> textWithPlainEdit(text, TextEdit(caption.end - 1, caption.end, inserted = ""))
    else -> EditedText(text, caption.start)
}

/** Makes typed or pasted text fit a caption, which can't hold square brackets or more than one line. */
private fun captionTextOf(typedText: String): String =
    typedText.replace('[', '(').replace(']', ')').replace('\n', ' ')

/** Extends a deletion over several lines to the whole picture at its edge when it covers all of the caption. */
fun TextEdit.withWholePictures(preview: MarkdownPreview): TextEdit {
    var wholeStart = start
    var wholeEnd = end
    for (picture in preview.pictures) {
        val caption = picture.editableCaption ?: continue
        if (start == caption.start && end > picture.sourceRange.end) wholeStart = picture.sourceRange.start
        if (end == caption.end && start < picture.sourceRange.start) wholeEnd = picture.sourceRange.end
    }
    return copy(start = wholeStart, end = wholeEnd)
}

/** Handles deleting the line break above or below a picture, which only removes empty lines, or returns null when there is no picture. */
fun textWithLineBreakDeletedBesidePicture(text: String, edit: TextEdit, preview: MarkdownPreview): EditedText? {
    val lineBreak = edit.start
    val captionAbove = preview.captionedPictureAt(lineBreak)?.editableCaption
    if (captionAbove != null) {
        val isLineBelowEmpty = lineBreak + 1 == text.length || text[lineBreak + 1] == '\n'
        val newText = if (isLineBelowEmpty) text.removeRange(lineBreak, lineBreak + 1) else text
        return EditedText(newText, captionAbove.end)
    }
    val hasPictureBelow = preview.pictures.any { picture ->
        picture.editableCaption != null && picture.lineStartIn(preview) == lineBreak + 1
    }
    if (!hasPictureBelow) return null
    val isLineAboveEmpty = lineBreak == 0 || text[lineBreak - 1] == '\n'
    if (isLineAboveEmpty) return textWithPlainEdit(text, edit)
    return EditedText(text, if (edit.isBackspace) edit.end else edit.start)
}

/** Moves the cursor to the next or previous line when it steps out of a caption, or returns the requested place. */
internal fun cursorLeavingCaption(oldCursor: Int, requestedCursor: Int, preview: MarkdownPreview, textLength: Int): Int {
    val picture = preview.captionedPictureAt(requestedCursor) ?: return requestedCursor
    val caption = picture.editableCaption ?: return requestedCursor
    val lineEnd = picture.sourceRange.end
    val isInAddress = requestedCursor > caption.end && requestedCursor < lineEnd
    if (oldCursor == caption.end && isInAddress && lineEnd < textLength) return lineEnd + 1
    val lineStart = picture.lineStartIn(preview)
    if (oldCursor == caption.start && requestedCursor < caption.start && lineStart > 0) return lineStart - 1
    return requestedCursor
}

/** Moves a cursor on a picture's line to the nearest place in its caption. */
internal fun cursorInsideCaption(cursor: Int, preview: MarkdownPreview): Int {
    val caption = preview.captionedPictureAt(cursor)?.editableCaption ?: return cursor
    return cursor.coerceIn(caption.start, caption.end)
}

/** Finds where a picture's line starts, with any "> " in front of it. */
private fun PreviewPicture.lineStartIn(preview: MarkdownPreview): Int =
    startOfLinePrefixesAt(sourceRange.start, preview.linePrefixes)
