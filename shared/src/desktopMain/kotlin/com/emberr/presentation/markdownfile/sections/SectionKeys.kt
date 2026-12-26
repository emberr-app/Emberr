// Handles the keys that move or delete past the edge of a section, which its text field can't do by itself.
package com.emberr.presentation.markdownfile.sections

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.emberr.presentation.markdownfile.MarkdownEditorActions
import com.emberr.presentation.shared.editor.selection.BlockTextPosition
import com.emberr.presentation.shared.editor.selection.CrossBlockSelectionCommands
import com.emberr.presentation.shared.editor.selection.CrossBlockSelectionState
import com.emberr.presentation.shared.editor.selection.handleCrossBlockSelectionKey
import com.emberr.presentation.shared.editor.selection.selectionStepFor

/** Runs a key in a section's text field when it reaches past the section, and returns whether it did. */
fun handleSectionKey(
    event: KeyEvent,
    field: SectionField,
    selection: CrossBlockSelectionState,
    actions: MarkdownEditorActions
): Boolean {
    if (event.type != KeyEventType.KeyDown || event.isAltPressed) return false
    val isCommandPressed = event.isCtrlPressed || event.isMetaPressed
    return when (event.key) {
        Key.A -> {
            if (isCommandPressed) actions.selectAll()
            isCommandPressed
        }
        Key.MoveHome, Key.MoveEnd -> isCommandPressed && goToEdgeOfFile(event, field, selection)
        Key.PageUp, Key.PageDown -> {
            val from = BlockTextPosition(field.sectionId, field.selection.end)
            !event.isShiftPressed && selection.moveCaretByPage(from, downward = event.key == Key.PageDown)
        }
        Key.Backspace, Key.Delete -> deleteAtEdge(event, field, actions)
        else -> moveOverEdge(event, field, selection)
    }
}

/** Runs a key while text in more than one section is selected, and returns whether it did something. */
fun handleSectionSelectionKey(
    event: KeyEvent,
    selection: CrossBlockSelectionState,
    commands: CrossBlockSelectionCommands
): Boolean {
    val focus = selection.focusPosition
    if (event.key == Key.Escape && event.type == KeyEventType.KeyDown && selection.isActive && focus != null) {
        commands.collapseTo(focus)
        return true
    }
    return handleCrossBlockSelectionKey(event, selection, commands)
}

/** Moves the cursor to the start or end of the file, or selects up to there with Shift. */
private fun goToEdgeOfFile(event: KeyEvent, field: SectionField, selection: CrossBlockSelectionState): Boolean {
    val toEnd = event.key == Key.MoveEnd
    if (!event.isShiftPressed) return selection.moveCaretToEdgeOfNote(toEnd)
    return selection.selectFromTextFieldToEdgeOfNote(field.sectionId, field.selection, toEnd)
}

/** Deletes the line break between two sections. */
private fun deleteAtEdge(event: KeyEvent, field: SectionField, actions: MarkdownEditorActions): Boolean {
    val isBackspace = event.key == Key.Backspace
    val edge = if (isBackspace) 0 else field.storedLength
    if (!field.selection.collapsed || field.selection.end != edge) return false
    return actions.deleteLineBreakAtCursor(isBackspace)
}

/** Moves the cursor into the section above or below with an arrow key, or selects into it with Shift. */
private fun moveOverEdge(event: KeyEvent, field: SectionField, selection: CrossBlockSelectionState): Boolean {
    val step = selectionStepFor(event.key) ?: return false
    if (!field.isCursorAtEdge(step)) return false
    if (event.isShiftPressed) return selection.startFromTextField(field.sectionId, field.selection, step)
    if (!field.selection.collapsed) return false
    val from = BlockTextPosition(field.sectionId, field.selection.end)
    return selection.moveCaret(from, step, selectsBlocksWithoutText = false, moveInsideBlock = {})
}
