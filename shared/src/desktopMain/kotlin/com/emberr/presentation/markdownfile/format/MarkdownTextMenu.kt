// The right-click menu and the shortcuts for formatting text in a Markdown file, the same ones notes have.
package com.emberr.presentation.markdownfile.format

import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.LocalTextContextMenu
import androidx.compose.foundation.text.TextContextMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.key.KeyEvent
import com.emberr.domain.util.media.ImageClipboard
import com.emberr.presentation.shared.editor.formatting.RightClickTextMenuArea
import com.emberr.presentation.shared.editor.formatting.formatForShortcut
import com.emberr.presentation.shared.editor.selection.TextSelectionMenuActions

/** Gives the text field inside it Emberr's right-click menu; null actions don't show, except that selecting all stays inside the field. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MarkdownTextMenu(
    onDeleteSelection: (() -> Unit)?,
    onToggleFormat: ((String) -> Unit)?,
    onPastePicture: (() -> Unit)? = null,
    onSelectAll: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val latestOnDeleteSelection by rememberUpdatedState(onDeleteSelection)
    val latestOnToggleFormat by rememberUpdatedState(onToggleFormat)
    val latestOnPastePicture by rememberUpdatedState(onPastePicture)
    val latestOnSelectAll by rememberUpdatedState(onSelectAll)
    val textContextMenu = remember {
        FileTextContextMenu(
            deleteSelection = { latestOnDeleteSelection },
            toggleFormat = { latestOnToggleFormat },
            pastePicture = { latestOnPastePicture },
            selectAll = { latestOnSelectAll }
        )
    }
    CompositionLocalProvider(LocalTextContextMenu provides textContextMenu, content = content)
}

/** Runs a format shortcut such as Ctrl+B, and returns whether the key was one. */
fun handleFormatShortcut(event: KeyEvent, onToggleFormat: ((String) -> Unit)?): Boolean {
    if (onToggleFormat == null) return false
    val menuFormat = formatForShortcut(event) ?: return false
    onToggleFormat(menuFormat)
    return true
}

/** Shows the menu that notes use, with the actions a file allows right now. */
@OptIn(ExperimentalFoundationApi::class)
private class FileTextContextMenu(
    private val deleteSelection: () -> (() -> Unit)?,
    private val toggleFormat: () -> ((String) -> Unit)?,
    private val pastePicture: () -> (() -> Unit)?,
    private val selectAll: () -> (() -> Unit)?
) : TextContextMenu {

    /** Wraps the text field and opens the menu on a right click. */
    @Composable
    override fun Area(textManager: TextContextMenu.TextManager, state: ContextMenuState, content: @Composable () -> Unit) {
        RightClickTextMenuArea(state = state, onOpen = {}, menuActions = { menuActionsFor(textManager) }, content = content)
    }

    /** Pastes a copied picture when the file can take one, or else the copied text. */
    private fun pasteActionFor(textManager: TextContextMenu.TextManager): (() -> Unit)? {
        val pastePictureAction = pastePicture()
        if (pastePictureAction != null && ImageClipboard.holdsImageToPasteAsBlock()) return pastePictureAction
        return enabledActionOf(textManager.paste)
    }

    /** Returns what a menu entry runs, or null while it can't be used. */
    private fun enabledActionOf(action: TextContextMenu.Action?): (() -> Unit)? {
        if (action == null || !action.enabled) return null
        return action.execute
    }

    /** Collects what the menu offers for the current selection. */
    private fun menuActionsFor(textManager: TextContextMenu.TextManager): TextSelectionMenuActions =
        TextSelectionMenuActions(
            copy = enabledActionOf(textManager.copy),
            cut = enabledActionOf(textManager.cut),
            paste = pasteActionFor(textManager),
            delete = if (textManager.selectedText.isEmpty()) null else deleteSelection(),
            selectAll = selectAll() ?: enabledActionOf(textManager.selectAll),
            toggleFormat = toggleFormat(),
            canColorBlockBackground = false
        )
}
