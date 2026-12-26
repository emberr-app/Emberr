// Runs copy, paste, delete, formatting and scrolling while text in more than one section is selected.
package com.emberr.presentation.markdownfile.sections

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.emberr.domain.util.media.ImageClipboard
import com.emberr.presentation.markdownfile.MarkdownEditorActions
import com.emberr.presentation.shared.editor.selection.BlockTextPosition
import com.emberr.presentation.shared.editor.selection.CrossBlockSelectionCommands
import com.emberr.presentation.shared.editor.selection.CrossBlockSelectionHost
import com.emberr.presentation.shared.editor.selection.SelectionStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val FRAMES_UNTIL_SCROLLED_TEXT_IS_READY = 2

/** Edits the selected text of the whole file, which is copied as it is written there; onPastePicture is null when the file can't take pictures. */
class SectionSelectionCommands(
    private val state: MarkdownFileState,
    private val actions: MarkdownEditorActions,
    private val clipboardManager: ClipboardManager,
    private val onPastePicture: (() -> Unit)?
) : CrossBlockSelectionCommands {

    /** Copies the selected text. */
    override fun copy() {
        val selection = state.selectedRange
        clipboardManager.setText(AnnotatedString(state.value.text.substring(selection.min, selection.max)))
    }

    /** Copies the selected text and deletes it. */
    override fun cut() {
        copy()
        replaceWith("")
    }

    /** Puts a copied picture or the copied text in place of the selection. */
    override fun paste() {
        if (onPastePicture != null && ImageClipboard.holdsImageToPasteAsBlock()) {
            onPastePicture()
            return
        }
        val copiedText = clipboardManager.getText()?.text ?: return
        if (copiedText.isNotEmpty()) replaceWith(copiedText)
    }

    /** Puts pasted text in place of the selection. */
    override fun pasteText(text: String) = replaceWith(text)

    /** Puts typed text in place of the selection. */
    override fun replaceWith(text: String) = actions.replaceSelectionWith(text)

    /** Runs Enter, which deletes the selection and starts a new line. */
    override fun splitAtSelection() = replaceWith("\n")

    /** Moves the first selected list item one level in or out. */
    override fun adjustIndentation(increase: Boolean) {
        if (actions.canAddMarkdown) actions.moveListItem(isMovingIn = increase)
    }

    /** Formats the selected words where the file allows it. */
    override fun toggleFormat(format: String) {
        if (actions.canAddMarkdown) actions.toggleFormat(format)
    }

    /** Drops the selection and puts the cursor at one of its ends. */
    override fun collapseTo(position: BlockTextPosition) {
        val cursor = state.filePositionOf(position) ?: return
        state.selectionAcrossSections.clear()
        actions.moveCursorTo(cursor)
    }
}

/** Tells the shared selection code about the sections, and scrolls and moves the cursor for it. */
class SectionSelectionHost(
    private val state: MarkdownFileState,
    private val currentActions: () -> MarkdownEditorActions,
    private val scope: CoroutineScope,
    private val scrollMarginPx: Float
) : CrossBlockSelectionHost {

    /** Takes the keyboard away from the section it was in, because its text field would react to it too. */
    override fun onSelectingStarted() {
        state.slashPosition.close()
        state.waitingFormat = null
        state.pageFocus.requestFocus()
    }

    /** Returns how long a section's text is, or null when it is gone. */
    override fun textLengthOf(blockId: String): Int? = state.sections.sectionWith(blockId)?.text?.length

    /** Scrolls until the moving end of the selection can be seen. */
    override fun revealFocus(step: SelectionStep) {
        val focusedSectionId = state.selectionAcrossSections.focusPosition?.blockId ?: return
        // Brings the section on screen first when the selection jumped far away.
        scope.launch {
            state.fieldOnScreen(focusedSectionId)
            val distance = state.selectionAcrossSections.scrollNeededToShowFocus(topInsetPx = 0f, bottomInsetPx = scrollMarginPx)
            if (distance != null && distance != 0f) state.listState.scrollBy(distance)
        }
    }

    /** Puts typed text in place of the selection. */
    override fun replaceSelectionWithTypedText(typedText: String) = currentActions().replaceSelectionWith(typedText)

    /** Puts the cursor in another section. */
    override fun placeCaret(position: BlockTextPosition) {
        val cursor = state.filePositionOf(position) ?: return
        currentActions().moveCursorTo(cursor)
    }

    /** Puts the cursor in a section, because sections can't be selected as a whole. */
    override fun selectBlock(blockId: String) = placeCaret(BlockTextPosition(blockId, 0))

    /** Does nothing, because sections can't be selected as a whole. */
    override fun clearBlockSelection() = Unit

    /** Scrolls almost one window up or down and reports whether anything moved. */
    override fun scrollByPage(downward: Boolean, afterScroll: (didScroll: Boolean) -> Unit) {
        // Waits for the scrolled text to be laid out before the cursor is put there.
        scope.launch {
            val windowHeight = state.listState.layoutInfo.viewportSize.height
            val distance = (windowHeight - scrollMarginPx).coerceAtLeast(scrollMarginPx)
            val scrolledDistance = state.listState.scrollBy(if (downward) distance else -distance)
            repeat(FRAMES_UNTIL_SCROLLED_TEXT_IS_READY) { withFrameNanos {} }
            afterScroll(scrolledDistance != 0f)
        }
    }
}
