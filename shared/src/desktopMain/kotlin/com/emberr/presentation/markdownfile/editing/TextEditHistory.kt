// Remembers earlier versions of the text for undo and redo, one word or change at a time.
package com.emberr.presentation.markdownfile.editing

import androidx.compose.ui.text.input.TextFieldValue
import kotlin.math.abs

private const val MOST_CHARACTERS_REMEMBERED = 20_000_000L

/** Undo and redo for one text. */
class TextEditHistory(private var current: TextFieldValue) {

    /** What a change did, because only changes of the same kind are undone together. */
    private enum class ChangeKind { TYPING, DELETING, OTHER }

    private val undoValues = ArrayDeque<TextFieldValue>()
    private val redoValues = ArrayDeque<TextFieldValue>()
    private var lastChangeKind = ChangeKind.OTHER

    /** Takes a new value; typing or deleting several characters in a row counts as one change. */
    fun record(newValue: TextFieldValue) {
        val oldValue = current
        current = newValue
        if (newValue.text == oldValue.text) {
            if (newValue.selection != oldValue.selection) lastChangeKind = ChangeKind.OTHER
            return
        }
        val kind = kindOfChange(oldValue, newValue)
        val continuesLastChange = kind != ChangeKind.OTHER && kind == lastChangeKind && undoValues.isNotEmpty()
        if (!continuesLastChange) undoValues.addLast(oldValue)
        lastChangeKind = kind
        redoValues.clear()
        forgetOldestValues()
    }

    /** Starts over when the text was replaced from outside, such as by another app. */
    fun startOverUnlessShowing(shownValue: TextFieldValue) {
        if (shownValue.text == current.text) return
        current = shownValue
        undoValues.clear()
        redoValues.clear()
        lastChangeKind = ChangeKind.OTHER
    }

    /** Returns the value before the last change, or null when there is none. */
    fun undo(): TextFieldValue? = moveBetween(undoValues, redoValues)

    /** Returns the value from before the last undo, or null when there is none. */
    fun redo(): TextFieldValue? = moveBetween(redoValues, undoValues)

    /** Swaps the current value for the newest one in a list and stores it in the other list. */
    private fun moveBetween(from: ArrayDeque<TextFieldValue>, to: ArrayDeque<TextFieldValue>): TextFieldValue? {
        val restoredValue = from.removeLastOrNull() ?: return null
        to.addLast(current)
        current = restoredValue
        lastChangeKind = ChangeKind.OTHER
        return restoredValue
    }

    /** Tells typing a letter and deleting one apart from bigger changes; a space starts a new change. */
    private fun kindOfChange(oldValue: TextFieldValue, newValue: TextFieldValue): ChangeKind {
        val lengthChange = newValue.text.length - oldValue.text.length
        val cursorMove = newValue.selection.start - oldValue.selection.start
        if (abs(lengthChange) != 1 || !oldValue.selection.collapsed || !newValue.selection.collapsed) return ChangeKind.OTHER
        if (lengthChange == -1) return ChangeKind.DELETING
        val typedCharacter = newValue.text.getOrNull(newValue.selection.start - 1)
        val isLetter = typedCharacter != null && !typedCharacter.isWhitespace()
        return if (cursorMove == 1 && isLetter) ChangeKind.TYPING else ChangeKind.OTHER
    }

    /** Drops the oldest values once they take up too much memory. */
    private fun forgetOldestValues() {
        var characterCount = undoValues.sumOf { value -> value.text.length.toLong() }
        while (characterCount > MOST_CHARACTERS_REMEMBERED && undoValues.size > 1) {
            characterCount -= undoValues.removeFirst().text.length
        }
    }
}
