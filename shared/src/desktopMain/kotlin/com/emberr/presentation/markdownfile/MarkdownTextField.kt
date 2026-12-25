// The text field of the Markdown editor, with its shortcuts, its right-click menu and its links.
package com.emberr.presentation.markdownfile

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import com.emberr.presentation.markdownfile.find.TextSearchResult
import com.emberr.presentation.markdownfile.find.rememberTextWithMatches
import com.emberr.presentation.markdownfile.format.MarkdownTextMenu
import com.emberr.presentation.markdownfile.format.handleFormatShortcut
import com.emberr.presentation.markdownfile.pictures.handlePastePictureShortcut
import com.emberr.presentation.markdownfile.preview.CursorEdges
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.cursorEdgesAt
import com.emberr.presentation.markdownfile.preview.drawPreviewDecorations
import com.emberr.presentation.markdownfile.slash.MarkdownSlashMenu
import com.emberr.presentation.shared.editor.links.LinkContextMenu
import com.emberr.presentation.shared.editor.links.linkHover
import com.emberr.presentation.shared.editor.links.openLinksOnPress
import com.emberr.presentation.shared.editor.links.rememberLinkHoverState
import com.emberr.presentation.shared.editor.text.showCursorLineInsteadOfOtherLines

/** Keeps the first and last line of a paragraph as tall as the others, because every list item is its own paragraph. */
private val sameHeightForEveryLine = LineHeightStyle(LineHeightStyle.Alignment.Proportional, LineHeightStyle.Trim.None)

/** Shows the preview as text that can be edited; onPastePicture is null when the file can't take pictures. */
@Composable
fun MarkdownTextField(
    text: EditorText,
    state: MarkdownEditorState,
    actions: MarkdownEditorActions,
    slashMenu: MarkdownSlashMenu,
    searchResult: TextSearchResult,
    onOpenLink: (address: String) -> Unit,
    onPastePicture: (() -> Unit)?,
    modifier: Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val preview = text.preview
    val linkHoverState = rememberLinkHoverState()
    val textWithMatches = rememberTextWithMatches(preview.shownText, searchResult)
    val previewTransformation = remember(preview, textWithMatches) {
        VisualTransformation { TransformedText(textWithMatches, preview.offsetMapping) }
    }
    val onToggleFormat: ((String) -> Unit)? =
        if (text.canAddMarkdown) ({ menuFormat -> actions.toggleFormat(menuFormat) }) else null

    MarkdownTextMenu(
        onDeleteSelection = if (text.isReadOnly) null else ({ actions.deleteSelection() }),
        onToggleFormat = onToggleFormat,
        onPastePicture = onPastePicture
    ) {
        BasicTextField(
            value = text.value,
            onValueChange = { typedValue -> actions.applyTyping(typedValue) },
            readOnly = text.isReadOnly,
            visualTransformation = previewTransformation,
            onTextLayout = { newLayout -> state.textLayout.value = newLayout },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = colorScheme.onBackground,
                lineHeightStyle = sameHeightForEveryLine
            ),
            cursorBrush = rememberCursorBrush(text, state),
            modifier = modifier
                .onGloballyPositioned { coordinates -> state.textFieldCoordinates = coordinates }
                .onSizeChanged { size -> state.pageWidthPx = size.width }
                .focusRequester(state.textFieldFocus)
                .onPreviewKeyEvent { event ->
                    slashMenu.handleKey(event) ||
                        handlePastePictureShortcut(event, onPastePicture) ||
                        handleFormatShortcut(event, onToggleFormat) ||
                        handleListItemShortcut(event, actions)
                }
                .showCursorLineInsteadOfOtherLines { cursorRectOf(state.newestSelection, preview, state.textLayout.value) }
                .linkHover(linkHoverState) { state.textLayout.value }
                .openLinksOnPress(
                    onOpenWebLink = onOpenLink,
                    onRightClickLink = { link, position -> linkHoverState.openMenuFor(link, position) }
                ) { state.textLayout.value }
                .drawBehind {
                    val currentLayout = state.textLayout.value ?: return@drawBehind
                    drawPreviewDecorations(preview.decorations, currentLayout, colorScheme.surface, colorScheme.outlineVariant)
                }
        )
    }
    LinkContextMenu(linkHoverState, onOpenWebLink = onOpenLink)
}

/** Remembers the edges of the letters beside the cursor, or null before the text is laid out. */
@Composable
fun rememberCursorEdges(text: EditorText, state: MarkdownEditorState): CursorEdges? {
    val cursor = text.value.selection.start
    val cursorEdges by remember(text.preview, text.value.selection) {
        derivedStateOf { state.textLayout.value?.cursorEdgesAt(text.preview.offsetMapping.originalToTransformed(cursor)) }
    }
    return cursorEdges
}

/** Remembers how the cursor is painted at its current place. */
@Composable
private fun rememberCursorBrush(text: EditorText, state: MarkdownEditorState): Brush {
    val color = MaterialTheme.colorScheme.primary
    val cursorEdges = rememberCursorEdges(text, state)
    return remember(color, cursorEdges) { cursorBrushFor(color, cursorEdges) }
}

/** Moves a list item in with Tab and out with Shift+Tab, and returns whether it did. */
private fun handleListItemShortcut(event: KeyEvent, actions: MarkdownEditorActions): Boolean {
    if (event.key != Key.Tab || event.type != KeyEventType.KeyDown) return false
    return actions.moveListItem(isMovingIn = !event.isShiftPressed)
}

/** Paints only the part of the cursor beside the letters, because the text field draws it as tall as the whole line. */
private fun cursorBrushFor(color: Color, edges: CursorEdges?): Brush {
    if (edges == null) return SolidColor(color)
    return Brush.verticalGradient(listOf(color, color), startY = edges.top, endY = edges.bottom, tileMode = TileMode.Decal)
}

/** Finds where the cursor is drawn, or null while text is selected or not laid out yet. */
private fun cursorRectOf(selection: TextRange, preview: MarkdownPreview, textLayout: TextLayoutResult?): Rect? {
    if (textLayout == null || !selection.collapsed) return null
    val shownOffset = preview.offsetMapping.originalToTransformed(selection.start)
    return textLayout.getCursorRect(shownOffset.coerceAtMost(textLayout.layoutInput.text.length))
}
