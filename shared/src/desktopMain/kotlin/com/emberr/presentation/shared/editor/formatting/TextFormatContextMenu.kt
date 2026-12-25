// The right-click menu of text fields in notes, with copying, pasting and formatting.
package com.emberr.presentation.shared.editor.formatting

import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.LocalTextContextMenu
import androidx.compose.foundation.text.TextContextMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextRange
import com.emberr.domain.util.media.ImageClipboard
import com.emberr.presentation.shared.editor.GlobalEditorState
import com.emberr.presentation.shared.editor.markdown.MarkdownClipboardActions
import com.emberr.presentation.shared.editor.selection.TextSelectionMenu
import com.emberr.presentation.shared.editor.selection.TextSelectionMenuActions

/** Gives the text field inside it Emberr's right-click menu in place of the system one. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
actual fun TextFormatContextMenu(
    onToggleFormat: ((String) -> Unit)?,
    markdownClipboardActions: MarkdownClipboardActions?,
    onPasteImage: (() -> Boolean)?,
    content: @Composable () -> Unit
) {
    val latestOnToggleFormat by rememberUpdatedState(onToggleFormat)
    val latestOnPasteImage by rememberUpdatedState(onPasteImage)
    val pastesImages = onPasteImage != null
    val canFormat = onToggleFormat != null
    val textContextMenu = remember(markdownClipboardActions, pastesImages, canFormat) {
        val pasteImage: (() -> Unit)? = if (pastesImages) {
            { latestOnPasteImage?.invoke() }
        } else {
            null
        }
        EmberrTextContextMenu(
            markdownClipboardActions = markdownClipboardActions,
            onPasteImage = pasteImage,
            onToggleFormat = if (canFormat) {
                { format -> latestOnToggleFormat?.invoke(format) }
            } else {
                null
            }
        )
    }
    CompositionLocalProvider(LocalTextContextMenu provides textContextMenu, content = content)
}

/** Opens the text menu where the user right-clicks; onOpen runs first, so the caller can remember the selection. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RightClickTextMenuArea(
    state: ContextMenuState,
    onOpen: () -> Unit,
    menuActions: () -> TextSelectionMenuActions,
    content: @Composable () -> Unit
) {
    val latestOnOpen by rememberUpdatedState(onOpen)
    Box(
        modifier = Modifier.pointerInput(state) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type != PointerEventType.Press || !event.buttons.isSecondaryPressed) continue
                    val press = event.changes.firstOrNull() ?: continue
                    if (press.isConsumed) continue
                    press.consume()
                    latestOnOpen()
                    state.status = ContextMenuState.Status.Open(Rect(press.position, 0f))
                }
            }
        }
    ) {
        content()
        val status = state.status
        if (status is ContextMenuState.Status.Open) {
            TextSelectionMenu(
                positionInParent = status.rect.topLeft,
                actions = menuActions(),
                onClose = { state.status = ContextMenuState.Status.Closed },
                takesKeyboardFocus = false
            )
        }
    }
}

/** The menu of one note block, which formats what was selected when it opened. */
@OptIn(ExperimentalFoundationApi::class)
private class EmberrTextContextMenu(
    private val markdownClipboardActions: MarkdownClipboardActions?,
    private val onPasteImage: (() -> Unit)?,
    private val onToggleFormat: ((String) -> Unit)?
) : TextContextMenu {

    /** Wraps the text field and opens the menu on a right click. */
    @Composable
    override fun Area(textManager: TextContextMenu.TextManager, state: ContextMenuState, content: @Composable () -> Unit) {
        var selectionWhenOpened by remember { mutableStateOf(TextRange.Zero) }
        var tableCellKeyWhenOpened by remember { mutableStateOf<String?>(null) }

        RightClickTextMenuArea(
            state = state,
            onOpen = {
                selectionWhenOpened = GlobalEditorState.currentSelection
                tableCellKeyWhenOpened = GlobalEditorState.currentlyFocusedTableCellKey
            },
            menuActions = { menuActionsFor(textManager, selectionWhenOpened, tableCellKeyWhenOpened) },
            content = content
        )
    }

    /** Collects what the menu offers, using the selection from when it opened. */
    private fun menuActionsFor(
        textManager: TextContextMenu.TextManager,
        selectionWhenOpened: TextRange,
        tableCellKeyWhenOpened: String?
    ): TextSelectionMenuActions {
        val clipboardActions = markdownClipboardActions
        val hasSelectedText = textManager.selectedText.isNotEmpty()
        return TextSelectionMenuActions(
            copy = textManager.copy?.takeIf { it.enabled }?.let { defaultCopy ->
                { if (clipboardActions?.copySelection?.invoke() != true) defaultCopy.execute() }
            },
            cut = textManager.cut?.takeIf { it.enabled }?.let { defaultCut ->
                { if (clipboardActions?.cutSelection?.invoke() != true) defaultCut.execute() }
            },
            paste = onPasteImage?.takeIf { ImageClipboard.holdsImageToPasteAsBlock() }
                ?: textManager.paste?.takeIf { it.enabled }?.let { defaultPaste ->
                    { if (clipboardActions?.pasteFormattedText?.invoke() != true) defaultPaste.execute() }
                },
            delete = clipboardActions?.deleteSelection?.takeIf { hasSelectedText }?.let { deleteSelection ->
                { deleteSelection() }
            },
            selectAll = textManager.selectAll?.takeIf { it.enabled }?.execute,
            toggleFormat = onToggleFormat?.let { toggle ->
                { format ->
                    GlobalEditorState.currentSelection = selectionWhenOpened
                    GlobalEditorState.currentlyFocusedTableCellKey = tableCellKeyWhenOpened
                    toggle(format)
                }
            },
            canColorBlockBackground = tableCellKeyWhenOpened == null && selectionWhenOpened.collapsed
        )
    }
}
