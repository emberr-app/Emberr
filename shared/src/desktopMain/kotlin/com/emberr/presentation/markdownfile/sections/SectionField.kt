// Connects a section's text field to the selection that notes use, so text can be selected from one section into the next.
package com.emberr.presentation.markdownfile.sections

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.preview.lineAt
import com.emberr.presentation.shared.editor.selection.SelectableTextField
import com.emberr.presentation.shared.editor.selection.SelectionStep

/** One section on screen; stored offsets count characters of the section as written in the file. */
@Stable
class SectionField(val sectionId: String, private val state: MarkdownFileState) : SelectableTextField {

    val focusRequester = FocusRequester()
    val textLayout = mutableStateOf<TextLayoutResult?>(null)
    var coordinates: LayoutCoordinates? = null
    var offsetMapping: OffsetMapping = OffsetMapping.Identity

    private var lastShownValue: TextFieldValue? = null
    private var lastTypedText = ""

    /** The newest selection in this section, which can be a moment ahead of the one on screen. */
    val selection: TextRange get() = state.contentOf(sectionId)?.value?.selection ?: TextRange.Zero

    /** Whether the text is laid out and in the window, so it can take the cursor. */
    val isReady: Boolean get() = textLayout.value != null && attachedCoordinates() != null

    /** How long the section is in the file. */
    val storedLength: Int get() = state.sections.sectionWith(sectionId)?.text?.length ?: 0

    /** Finds the place in the text under a point. */
    override fun storedOffsetAt(pointInWindow: Offset): Int? {
        val layout = textLayout.value ?: return null
        val coordinates = attachedCoordinates() ?: return null
        return storedOffsetOf(layout.getOffsetForPosition(coordinates.windowToLocal(pointInWindow)))
    }

    /** Finds the next or previous place that looks different on screen, or returns null at the edge of the section. */
    override fun storedOffsetBeside(storedOffset: Int, forward: Boolean): Int? {
        val layout = textLayout.value ?: return null
        val step = if (forward) 1 else -1
        var shownOffset = shownOffsetOf(storedOffset, layout) + step
        while (shownOffset in 0..layout.layoutInput.text.length) {
            val nextOffset = storedOffsetOf(shownOffset)
            val isFurther = if (forward) nextOffset > storedOffset else nextOffset < storedOffset
            if (isFurther) return nextOffset
            shownOffset += step
        }
        return null
    }

    /** Finds the place one row up or down at the same distance from the left, or returns null when there is no such row. */
    override fun storedOffsetOnNextLine(storedOffset: Int, downward: Boolean, windowX: Float?): Int? {
        val layout = textLayout.value ?: return null
        val shownOffset = shownOffsetOf(storedOffset, layout)
        val line = layout.getLineForOffset(shownOffset) + if (downward) 1 else -1
        if (line !in 0 until layout.lineCount) return null
        val left = leftInField(windowX) ?: layout.getHorizontalPosition(shownOffset, usePrimaryDirection = true)
        return storedOffsetOnLine(line, left, layout)
    }

    /** Finds a place on the first or last row. */
    override fun storedOffsetOnOuterLine(onFirstLine: Boolean, windowX: Float?): Int? {
        if (windowX == null) return if (onFirstLine) 0 else storedLength
        val layout = textLayout.value ?: return null
        val left = leftInField(windowX) ?: return null
        return storedOffsetOnLine(if (onFirstLine) 0 else layout.lineCount - 1, left, layout)
    }

    /** Finds where the cursor is drawn at a place in the text. */
    override fun cursorRectInWindow(storedOffset: Int): Rect? {
        val layout = textLayout.value ?: return null
        val coordinates = attachedCoordinates() ?: return null
        val cursorRect = layout.getCursorRect(shownOffsetOf(storedOffset, layout))
        return Rect(coordinates.localToWindow(cursorRect.topLeft), cursorRect.size)
    }

    /** Returns the selection while the keyboard is in this section. */
    override fun selectionIfFocused(): TextRange? = if (state.focusedSectionId == sectionId) selection else null

    /** Does nothing, because the file's state drops the selection inside a section when one across sections starts. */
    override fun collapseSelectionIfFocused() = Unit

    /** Whether a step from the cursor leaves this section. */
    fun isCursorAtEdge(step: SelectionStep): Boolean {
        val layout = textLayout.value ?: return false
        val cursor = selection.end
        val line = layout.lineAt(shownOffsetOf(cursor, layout))
        return when (step) {
            SelectionStep.CharacterBack -> storedOffsetBeside(cursor, forward = false) == null
            SelectionStep.CharacterForward -> storedOffsetBeside(cursor, forward = true) == null
            SelectionStep.LineUp -> line == 0
            SelectionStep.LineDown -> line == layout.lineCount - 1
        }
    }

    /** Returns the text a key was typed into, which is newer than the one on screen when keys come faster than they are drawn. */
    fun textBeforeTyping(shownValue: TextFieldValue, typedText: String): String {
        val textBefore = if (lastShownValue === shownValue) lastTypedText else shownValue.text
        lastShownValue = shownValue
        lastTypedText = typedText
        return textBefore
    }

    /** Finds where the cursor is drawn in the field, or null while text is selected or not laid out yet. */
    fun cursorRect(): Rect? {
        val layout = textLayout.value ?: return null
        if (!selection.collapsed) return null
        return layout.getCursorRect(shownOffsetOf(selection.start, layout))
    }

    /** Finds the place on a row that is nearest to a distance from the left. */
    private fun storedOffsetOnLine(line: Int, left: Float, layout: TextLayoutResult): Int {
        val middleOfLine = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2
        return storedOffsetOf(layout.getOffsetForPosition(Offset(left, middleOfLine)))
    }

    /** Turns a position on screen into one in the section's text. */
    private fun storedOffsetOf(shownOffset: Int): Int =
        offsetMapping.transformedToOriginal(shownOffset).coerceIn(0, storedLength)

    /** Turns a position in the section's text into one on screen. */
    private fun shownOffsetOf(storedOffset: Int, layout: TextLayoutResult): Int =
        offsetMapping.originalToTransformed(storedOffset).coerceIn(0, layout.layoutInput.text.length)

    /** Turns a distance from the window's left edge into one from the field's. */
    private fun leftInField(windowX: Float?): Float? {
        if (windowX == null) return null
        return attachedCoordinates()?.windowToLocal(Offset(windowX, 0f))?.x
    }

    /** Returns the field's place in the window, or null while it isn't in it. */
    private fun attachedCoordinates(): LayoutCoordinates? = if (coordinates?.isAttached == true) coordinates else null
}
