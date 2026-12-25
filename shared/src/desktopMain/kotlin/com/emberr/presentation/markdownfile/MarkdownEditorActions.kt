// Everything that changes the text in the Markdown editor: typing, undo, formatting, pictures and the "/" menu.
package com.emberr.presentation.markdownfile

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.editing.TextBlock
import com.emberr.presentation.markdownfile.editing.textWithItemMoved
import com.emberr.presentation.markdownfile.editing.textWithLineBelow
import com.emberr.presentation.markdownfile.editing.textWithPictures
import com.emberr.presentation.markdownfile.editing.textWithoutLineAt
import com.emberr.presentation.markdownfile.editing.valueWithoutSelection
import com.emberr.presentation.markdownfile.editing.withReplacedText
import com.emberr.presentation.markdownfile.find.TextMatch
import com.emberr.presentation.markdownfile.find.TextSearch
import com.emberr.presentation.markdownfile.format.formatChangeAtCursor
import com.emberr.presentation.markdownfile.format.valueWithSelectionFormat
import com.emberr.presentation.markdownfile.gutter.PageMouse
import com.emberr.presentation.markdownfile.preview.PreviewPicture
import com.emberr.presentation.markdownfile.preview.SourceRange
import com.emberr.presentation.markdownfile.slash.MarkdownSlashMenu
import com.emberr.presentation.markdownfile.slash.SlashCommand
import com.emberr.presentation.markdownfile.slash.WaitingFormat
import com.emberr.presentation.markdownfile.slash.slashCommandResult
import com.emberr.presentation.markdownfile.slash.valueWithWaitingFormat

/** Applies changes to the text on screen and keeps the undo steps, the cursor and the waiting format in step with them. */
class EditorChanges(
    private val text: EditorText,
    private val state: MarkdownEditorState,
    private val onValueChange: (TextFieldValue) -> Unit
) {
    /** Shows a value without adding an undo step. */
    fun showValue(newValue: TextFieldValue) {
        state.newestSelection = newValue.selection
        onValueChange(newValue)
    }

    /** Shows a value and remembers it for undo; a read-only file only lets the cursor move. */
    fun applyValue(newValue: TextFieldValue) {
        val isTextChanged = newValue.text != text.value.text
        if (text.isReadOnly && isTextChanged) return
        val isCursorMoved = newValue.selection != text.value.selection
        if (isTextChanged || isCursorMoved) state.waitingFormat = null
        state.history.startOverUnlessShowing(text.value)
        state.history.record(newValue)
        showValue(newValue)
    }

    /** Changes a part of the file from a checkbox or a table on the page. */
    fun replaceSourceText(range: SourceRange, replacement: String) {
        applyValue(withReplacedText(text.value, range, replacement))
    }

    /** Runs what was picked in the "/" menu; a format picked on an empty line waits for the next words. */
    fun runSlashCommand(slashIndex: Int, command: SlashCommand) {
        val cursor = text.value.selection.start
        val result = slashCommandResult(text.value.text, slashIndex, cursor, command, text.editRules, text::previewOf)
        applyValue(result.editedText.toTextFieldValue())
        val markers = result.markersForNextWords
        state.waitingFormat = if (markers == null) null else WaitingFormat(result.editedText.cursor, markers)
    }
}

/** What the keyboard, the menus and the buttons can do; it is made again for every text, so it always works on what is shown. */
class MarkdownEditorActions(
    private val text: EditorText,
    private val state: MarkdownEditorState,
    private val changes: EditorChanges,
    private val slashMenu: MarkdownSlashMenu,
    private val pageMouse: PageMouse
) {
    private val value: TextFieldValue get() = text.value

    /** Takes what the text field asks for and turns it into the change the user means. */
    fun applyTyping(typedValue: TextFieldValue) {
        if (typedValue.text != value.text) pageMouse.ignoreWhileTyping()
        val formattedValue = state.waitingFormat?.let { format -> valueWithWaitingFormat(value, typedValue, format) }
        val newValue = formattedValue ?: text.editRules.valueAfter(value, typedValue)
        if (text.canAddMarkdown) slashMenu.followChange(value, newValue, text.previewOf(newValue.text))
        changes.applyValue(newValue)
    }

    /** Goes one step back or forward in the changes. */
    fun undoOrRedo(isUndo: Boolean) {
        state.history.startOverUnlessShowing(value)
        val restoredValue = if (isUndo) state.history.undo() else state.history.redo()
        if (restoredValue == null) return
        slashMenu.close()
        state.waitingFormat = null
        changes.showValue(restoredValue)
    }

    /** Formats the selected words, or turns the format on or off at the cursor when nothing is selected. */
    fun toggleFormat(menuFormat: String) {
        slashMenu.close()
        if (value.selection.collapsed) {
            val change = formatChangeAtCursor(value, menuFormat, text.preview, state.waitingFormat)
            changes.applyValue(change.value)
            state.waitingFormat = change.waitingFormat
        } else {
            changes.applyValue(valueWithSelectionFormat(value, menuFormat, text.preview, text::cellPreviewOf))
        }
    }

    /** Deletes the selected text by the same rules as the Delete key. */
    fun deleteSelection() {
        applyTyping(valueWithoutSelection(value))
    }

    /** Moves the list item at the cursor one level in or out, and returns whether there was one. */
    fun moveListItem(isMovingIn: Boolean): Boolean {
        val movedText = textWithItemMoved(value.text, value.selection.start, text.preview, isMovingIn) ?: return false
        changes.applyValue(movedText.toTextFieldValue())
        return true
    }

    /** Adds an empty line below a block and puts the cursor there. */
    fun addLineBelow(block: TextBlock) {
        slashMenu.close()
        changes.applyValue(textWithLineBelow(value.text, block).toTextFieldValue())
        state.textFieldFocus.requestFocus()
    }

    /** Adds saved pictures where they were dropped, or at the cursor when they were pasted. */
    fun addPictures(addresses: List<String>, droppedAt: Int?) {
        val position = (droppedAt ?: value.selection.max).coerceAtMost(value.text.length)
        slashMenu.close()
        changes.applyValue(textWithPictures(value.text, position, addresses, text.preview).toTextFieldValue())
    }

    /** Closes the full-screen picture and deletes its line, unless the file changed and it's already gone. */
    fun deletePicture(picture: PreviewPicture) {
        state.openedPicture = null
        if (picture !in text.preview.pictures) return
        val valueWithoutPicture = textWithoutLineAt(value.text, picture.sourceRange.start).toTextFieldValue()
        changes.applyValue(text.editRules.valueAfter(valueWithoutPicture, valueWithoutPicture))
        state.textFieldFocus.requestFocus()
    }

    /** Closes the search and selects the match it was on, so typing goes on there. */
    fun closeSearch(search: TextSearch, currentMatch: TextMatch?) {
        search.close()
        if (currentMatch != null) applyTyping(value.copy(selection = selectionFor(currentMatch)))
        state.textFieldFocus.requestFocus()
    }
}

/** Selects a match in the text; one inside a table only gets the cursor, which moves to the line beside the table. */
private fun selectionFor(match: TextMatch): TextRange {
    if (match.tableCell != null) return TextRange(match.fileRange.start)
    return TextRange(match.fileRange.start, match.fileRange.end)
}
