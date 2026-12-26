// Everything that changes the text in the Markdown editor: typing, undo, formatting, pictures and the "/" menu.
package com.emberr.presentation.markdownfile

import androidx.compose.runtime.Stable
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.editing.TextBlock
import com.emberr.presentation.markdownfile.editing.endsWithBlock
import com.emberr.presentation.markdownfile.editing.textBlockAt
import com.emberr.presentation.markdownfile.editing.textEditBetween
import com.emberr.presentation.markdownfile.editing.textWithItemMoved
import com.emberr.presentation.markdownfile.editing.textWithLineBelow
import com.emberr.presentation.markdownfile.editing.textWithLinks
import com.emberr.presentation.markdownfile.editing.textWithPictures
import com.emberr.presentation.markdownfile.editing.textWithoutLineAt
import com.emberr.presentation.markdownfile.editing.withReplacedText
import com.emberr.presentation.markdownfile.find.TextMatch
import com.emberr.presentation.markdownfile.find.TextSearch
import com.emberr.presentation.markdownfile.format.formatChangeAtCursor
import com.emberr.presentation.markdownfile.format.valueWithSelectionFormat
import com.emberr.presentation.markdownfile.gutter.PageMouse
import com.emberr.presentation.markdownfile.links.footnotePositionFor
import com.emberr.presentation.markdownfile.links.headingPositionFor
import com.emberr.presentation.markdownfile.links.isFootnoteAddress
import com.emberr.presentation.markdownfile.pictures.OpenedPicture
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.SourceRange
import com.emberr.presentation.markdownfile.sections.EditWindow
import com.emberr.presentation.markdownfile.sections.FileSection
import com.emberr.presentation.markdownfile.sections.MarkdownFileState
import com.emberr.presentation.markdownfile.sections.SectionField
import com.emberr.presentation.markdownfile.sections.SectionPreviews
import com.emberr.presentation.markdownfile.slash.SlashCommand
import com.emberr.presentation.markdownfile.slash.WaitingFormat
import com.emberr.presentation.markdownfile.slash.opensSlashMenuAt
import com.emberr.presentation.markdownfile.slash.slashCommandResult
import com.emberr.presentation.markdownfile.slash.valueWithWaitingFormat

/** What the keyboard, the menus and the buttons can do; positions count from the start of the file unless they come with a section. */
@Stable
class MarkdownEditorActions(
    private val state: MarkdownFileState,
    private val previews: SectionPreviews,
    private val pageMouse: PageMouse,
    private val isReadOnly: Boolean
) {
    /** Whether formatting, pictures and new lines can be added, which plain text and read-only files don't allow. */
    val canAddMarkdown: Boolean = previews.showsPreview && !isReadOnly

    private val value: TextFieldValue get() = state.value

    /** Takes what a section's text field asks for; a field that is losing the keyboard can't move the cursor. */
    fun applyFieldChange(field: SectionField, shownValue: TextFieldValue, fieldValue: TextFieldValue) {
        val textBefore = field.textBeforeTyping(shownValue, fieldValue.text)
        val section = state.sections.sectionWith(field.sectionId) ?: return
        val isTextChanged = fieldValue.text != section.text
        val isFocused = state.focusedSectionId == field.sectionId
        if (state.selectionAcrossSections.isActive || (!isTextChanged && !isFocused)) return
        val isFieldOutdated = shownValue.text != section.text && textBefore != section.text
        val hasCursorMovedAway = isFocused && value.selection.end !in section.start..section.end
        if (isTextChanged && (isFieldOutdated || hasCursorMovedAway)) {
            typeAtCursor(textBefore, fieldValue)
        } else {
            applyTyping(fileValueWith(section, fieldValue))
        }
    }

    /** Remembers which section has the keyboard, and puts the cursor there when it was in another one. */
    fun onFieldFocusChanged(sectionId: String, isFocused: Boolean) {
        state.onFieldFocusChanged(sectionId, isFocused)
        if (!isFocused || state.selectionAcrossSections.isActive) return
        val section = state.sections.sectionWith(sectionId) ?: return
        val hasCursor = value.selection.end in section.start..section.end
        if (hasCursor) return
        val shownCursor = state.contentOf(sectionId)?.value?.selection?.end ?: 0
        applyTyping(value.copy(selection = TextRange(section.start + shownCursor), composition = null))
    }

    /** Moves the cursor to a place in the file, or beside it when the text there is hidden. */
    fun moveCursorTo(position: Int) {
        applyTyping(value.copy(selection = TextRange(position), composition = null))
        state.requestCursorFocus()
    }

    /** Moves the cursor to a place counted from the start of a section. */
    fun moveCursorInSection(sectionId: String, position: Int) {
        val section = state.sections.sectionWith(sectionId) ?: return
        moveCursorTo(section.start + position.coerceIn(0, section.text.length))
    }

    /** Selects text inside one section. */
    fun selectInSection(sectionId: String, range: TextRange) {
        val section = state.sections.sectionWith(sectionId) ?: return
        applyTyping(value.copy(selection = range.movedBy(section.start), composition = null))
        state.requestCursorFocus()
    }

    /** Selects the whole file. */
    fun selectAll() {
        applyTyping(value.copy(selection = TextRange(0, value.text.length), composition = null))
    }

    /** Puts text in place of what is selected, by the same rules as typing it. */
    fun replaceSelectionWith(replacement: String) {
        val selection = state.selectedRange
        applyTyping(
            typedValue = TextFieldValue(
                text = value.text.replaceRange(selection.min, selection.max, replacement),
                selection = TextRange(selection.min + replacement.length)
            ),
            oldValue = value.copy(selection = selection)
        )
    }

    /** Runs Backspace or Delete at the edge of a section, where its text field has nothing to delete, and returns whether it could. */
    fun deleteLineBreakAtCursor(isBackspace: Boolean): Boolean {
        val cursor = value.selection.end
        val lineBreak = if (isBackspace) cursor - 1 else cursor
        if (lineBreak !in value.text.indices) return false
        applyTyping(TextFieldValue(value.text.removeRange(lineBreak, lineBreak + 1), TextRange(lineBreak)))
        return true
    }

    /** Goes one step back or forward in the changes; the keyboard stays in a table cell that has it. */
    fun undoOrRedo(isUndo: Boolean) {
        state.history.startOverUnlessShowing(value)
        val restoredValue = if (isUndo) state.history.undo() else state.history.redo()
        if (restoredValue == null) return
        state.slashPosition.close()
        state.waitingFormat = null
        val hadKeyboard = state.hasKeyboard
        state.show(restoredValue)
        if (hadKeyboard) state.requestCursorFocus()
    }

    /** Formats the selected words, or turns the format on or off at the cursor when nothing is selected. */
    fun toggleFormat(menuFormat: String) {
        state.slashPosition.close()
        val selection = state.selectedRange
        val window = state.sections.windowAround(selection.min, selection.max)
        val windowValue = window.valueWith(selection)
        val preview = previewOf(window)
        if (!selection.collapsed) {
            val formattedValue = valueWithSelectionFormat(windowValue, menuFormat, preview, previews::previewOfCell)
            applyValue(window.fileValueWith(formattedValue))
            return
        }
        val waitingFormat = state.waitingFormat?.movedBy(-window.start)
        val change = formatChangeAtCursor(windowValue, menuFormat, preview, waitingFormat)
        applyValue(window.fileValueWith(change.value))
        state.waitingFormat = change.waitingFormat?.movedBy(window.start)
    }

    /** Moves the list item at the cursor one level in or out, and returns whether there was one. */
    fun moveListItem(isMovingIn: Boolean): Boolean {
        val cursor = state.selectedRange.min
        val window = state.sections.windowAround(cursor, cursor)
        val movedText = textWithItemMoved(window.text, window.positionInWindow(cursor), previewOf(window), isMovingIn) ?: return false
        applyValue(window.fileValueWith(movedText.toTextFieldValue()))
        return true
    }

    /** Changes a part of a section from a checkbox or a table on the page. */
    fun replaceSourceText(sectionId: String, range: SourceRange, replacement: String) {
        val section = state.sections.sectionWith(sectionId) ?: return
        val rangeInFile = SourceRange(section.start + range.start, section.start + range.end)
        applyValue(withReplacedText(value, rangeInFile, replacement), takesKeyboard = false)
    }

    /** Adds an empty line below a block of a section and puts the cursor there. */
    fun addLineBelow(sectionId: String, block: TextBlock) {
        val section = state.sections.sectionWith(sectionId) ?: return
        state.slashPosition.close()
        val blockInFile = block.copy(start = section.start + block.start, end = section.start + block.end)
        applyValue(textWithLineBelow(value.text, blockInFile).toTextFieldValue())
    }

    /** Puts the cursor at the end of the file, on an added line when the file ends with a box, table or picture. */
    fun continueBelowText() {
        val section = state.sections.all.last()
        val preview = previews.previewOf(section)
        if (canAddMarkdown && endsWithBlock(section.text, preview)) {
            addLineBelow(section.id, textBlockAt(section.text, section.text.length, preview))
        } else {
            moveCursorTo(value.text.length)
        }
    }

    /** Finds the heading or footnote that a link in the file leads to, or returns null when there is none. */
    fun linkedPositionOf(address: String): Int? {
        if (isFootnoteAddress(address)) return footnotePositionFor(address, value.text)
        return headingPositionFor(address, value.text) { headingText -> previews.previewOfCell(headingText).shownText.text }
    }

    /** Adds saved pictures where they were dropped, or at the cursor when they were pasted. */
    fun addPictures(addresses: List<String>, droppedAt: Int?) {
        val position = (droppedAt ?: state.selectedRange.max).coerceAtMost(value.text.length)
        state.slashPosition.close()
        val window = state.sections.windowAround(position, position)
        val editedText = textWithPictures(window.text, window.positionInWindow(position), addresses, previewOf(window))
        applyValue(window.fileValueWith(editedText.toTextFieldValue()))
    }

    /** Adds links to saved files where they were dropped, or at the cursor when they were picked. */
    fun addDocumentLinks(links: List<String>, droppedAt: Int?) {
        val position = (droppedAt ?: state.selectedRange.max).coerceAtMost(value.text.length)
        state.slashPosition.close()
        val window = state.sections.windowAround(position, position)
        val editedText = textWithLinks(window.text, window.positionInWindow(position), links, previewOf(window))
        applyValue(window.fileValueWith(editedText.toTextFieldValue()))
    }

    /** Closes the full-screen picture and deletes its line, unless the file changed and it's already gone. */
    fun deletePicture(openedPicture: OpenedPicture) {
        state.openedPicture = null
        val section = state.sections.sectionWith(openedPicture.sectionId) ?: return
        if (openedPicture.picture !in previews.previewOf(section).pictures) return
        val pictureStart = section.start + openedPicture.picture.sourceRange.start
        val valueWithoutPicture = textWithoutLineAt(value.text, pictureStart).toTextFieldValue()
        applyValue(valueWithoutPicture)
        moveCursorTo(valueWithoutPicture.selection.start)
    }

    /** Runs what was picked in the "/" menu; a format picked on an empty line waits for the next words. */
    fun runSlashCommand(slashIndex: Int, command: SlashCommand) {
        val cursor = value.selection.start
        val window = state.sections.windowAround(slashIndex, cursor)
        val result = slashCommandResult(
            text = window.text,
            slashIndex = window.positionInWindow(slashIndex),
            cursor = window.positionInWindow(cursor),
            command = command,
            editRules = previews.editRulesFor(window),
            previewOf = { text -> previews.previewOfWindow(text, window.isStartOfFile) }
        )
        val newValue = window.fileValueWith(result.editedText.toTextFieldValue())
        applyValue(newValue)
        val markers = result.markersForNextWords
        state.waitingFormat = if (markers == null) null else WaitingFormat(newValue.selection.start, markers)
    }

    /** Closes the search and selects the match it was on, so typing goes on there. */
    fun closeSearch(search: TextSearch, currentMatch: TextMatch?) {
        search.close()
        if (currentMatch != null) {
            applyTyping(value.copy(selection = selectionFor(currentMatch), composition = null))
        }
        state.requestCursorFocus()
    }

    /** Whether a place in the file is in a table, whose cells handle the mouse themselves. */
    fun isOnTable(position: Int): Boolean {
        val section = state.sections.sectionAt(position)
        return previews.previewOf(section).tables.any { table ->
            position - section.start in table.sourceRange.start..table.sourceRange.end
        }
    }

    /** Returns the whole file with a section's text and cursor replaced by what its text field holds. */
    private fun fileValueWith(section: FileSection, fieldValue: TextFieldValue): TextFieldValue {
        val isTextChanged = fieldValue.text != section.text
        return TextFieldValue(
            text = if (isTextChanged) value.text.replaceRange(section.start, section.end, fieldValue.text) else value.text,
            selection = fieldValue.selection.movedBy(section.start),
            composition = fieldValue.composition?.movedBy(section.start)
        )
    }

    /** Puts letters where the cursor is now when they were typed into a field before it was redrawn or lost the keyboard. */
    private fun typeAtCursor(textBefore: String, fieldValue: TextFieldValue) {
        val typedText = textEditBetween(TextFieldValue(textBefore), fieldValue)?.inserted ?: return
        if (typedText.isNotEmpty()) replaceSelectionWith(typedText)
    }

    /** Turns a typed or moved value into the change the user means and shows it. */
    private fun applyTyping(typedValue: TextFieldValue, oldValue: TextFieldValue = value) {
        if (typedValue.text != oldValue.text) pageMouse.ignoreWhileTyping()
        val formattedValue = state.waitingFormat?.let { format -> valueWithWaitingFormat(oldValue, typedValue, format) }
        applyValue(formattedValue ?: valueByEditRules(oldValue, typedValue))
        if (!canAddMarkdown) return
        state.slashPosition.followChange(oldValue, value) { slashIndex ->
            val section = state.sections.sectionAt(slashIndex)
            opensSlashMenuAt(slashIndex - section.start, section.text, previews.previewOf(section))
        }
    }

    /** Applies the edit rules to the sections around the change. */
    private fun valueByEditRules(oldValue: TextFieldValue, typedValue: TextFieldValue): TextFieldValue {
        val window = if (typedValue.text == oldValue.text) {
            if (!typedValue.selection.collapsed) return typedValue
            state.sections.windowAround(typedValue.selection.start, typedValue.selection.start)
        } else {
            val edit = textEditBetween(oldValue, typedValue) ?: return typedValue
            state.sections.windowAround(edit.start, edit.end)
        }
        val typedWindowValue = window.valueAfterEdit(typedValue)
        val newWindowValue = previews.editRulesFor(window).valueAfter(window.valueWith(oldValue.selection), typedWindowValue)
        return if (newWindowValue === typedWindowValue) typedValue else window.fileValueWith(newWindowValue)
    }

    /** Shows a value and remembers it for undo; a read-only file only lets the cursor move. */
    private fun applyValue(newValue: TextFieldValue, takesKeyboard: Boolean = true) {
        val isTextChanged = newValue.text != value.text
        if (isReadOnly && isTextChanged) return
        val isCursorMoved = newValue.selection != value.selection
        if (isTextChanged || isCursorMoved) state.waitingFormat = null
        state.history.startOverUnlessShowing(value)
        state.history.record(newValue)
        state.show(newValue)
        val sectionWithCursor = state.sections.sectionAt(newValue.selection.end)
        if (takesKeyboard && sectionWithCursor.id != state.focusedSectionId) state.requestCursorFocus()
    }

    /** Reads the preview of a window. */
    private fun previewOf(window: EditWindow): MarkdownPreview = previews.previewOfWindow(window.text, window.isStartOfFile)
}

/** Moves a selection by a number of characters. */
private fun TextRange.movedBy(distance: Int): TextRange = TextRange(start + distance, end + distance)

/** Moves a waiting format by a number of characters. */
private fun WaitingFormat.movedBy(distance: Int): WaitingFormat = copy(cursor = cursor + distance)

/** Selects a match in the text; one inside a table only gets the cursor, which moves to the line beside the table. */
private fun selectionFor(match: TextMatch): TextRange {
    if (match.tableCell != null) return TextRange(match.fileRange.start)
    return TextRange(match.fileRange.start, match.fileRange.end)
}
