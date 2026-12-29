// The text field of one section in the Markdown editor, with its shortcuts, its right-click menu and its links.
package com.emberr.presentation.markdownfile

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import com.emberr.presentation.markdownfile.find.SectionMatches
import com.emberr.presentation.markdownfile.find.rememberTextWithMatches
import com.emberr.presentation.markdownfile.format.MarkdownTextMenu
import com.emberr.presentation.markdownfile.format.handleFormatShortcut
import com.emberr.presentation.markdownfile.pictures.handlePastePictureShortcut
import com.emberr.presentation.markdownfile.preview.CursorEdges
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.drawPreviewDecorations
import com.emberr.presentation.markdownfile.preview.rememberCursorEdges
import com.emberr.presentation.markdownfile.sections.MarkdownFileState
import com.emberr.presentation.markdownfile.sections.SectionField
import com.emberr.presentation.markdownfile.sections.drawSelectedText
import com.emberr.presentation.markdownfile.sections.handleSectionKey
import com.emberr.presentation.markdownfile.slash.MarkdownSlashMenu
import com.emberr.presentation.shared.editor.links.LinkContextMenu
import com.emberr.presentation.shared.editor.links.linkHover
import com.emberr.presentation.shared.editor.links.openLinksOnPress
import com.emberr.presentation.shared.editor.links.rememberLinkHoverState
import com.emberr.presentation.shared.editor.text.showCursorLineInsteadOfOtherLines

/** Keeps the first and last line of a paragraph as tall as the others, because every list item is its own paragraph. */
internal val sameHeightForEveryLine = LineHeightStyle(LineHeightStyle.Alignment.Proportional, LineHeightStyle.Trim.None)

/** Shows a section's preview as text that can be edited; slashMenu is null unless its "/" is in this section. */
@Composable
fun MarkdownTextField(
    field: SectionField,
    value: TextFieldValue,
    preview: MarkdownPreview,
    state: MarkdownFileState,
    actions: MarkdownEditorActions,
    isReadOnly: Boolean,
    slashMenu: MarkdownSlashMenu?,
    matches: SectionMatches,
    onOpenLink: (address: String) -> Unit,
    onPastePicture: (() -> Unit)?,
    modifier: Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val linkHoverState = rememberLinkHoverState()
    val textWithMatches = rememberTextWithMatches(preview.shownText, matches)
    val previewTransformation = remember(preview, textWithMatches) {
        VisualTransformation { TransformedText(textWithMatches, preview.offsetMapping) }
    }
    val selectionColor = LocalTextSelectionColors.current.backgroundColor
    val onToggleFormat: ((String) -> Unit)? =
        if (actions.canAddMarkdown) ({ menuFormat -> actions.toggleFormat(menuFormat) }) else null

    MarkdownTextMenu(
        onDeleteSelection = if (isReadOnly) null else ({ actions.replaceSelectionWith("") }),
        onToggleFormat = onToggleFormat,
        onPastePicture = onPastePicture,
        onSelectAll = { actions.selectAll() }
    ) {
        BasicTextField(
            value = value,
            onValueChange = { typedValue -> actions.applyFieldChange(field, shownValue = value, typedValue) },
            readOnly = isReadOnly,
            visualTransformation = previewTransformation,
            onTextLayout = { newLayout -> field.textLayout.value = newLayout },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = colorScheme.onBackground,
                lineHeightStyle = sameHeightForEveryLine
            ),
            cursorBrush = rememberCursorBrush(field, value, preview),
            modifier = modifier
                .placesCursorOnRightClick(field, state, actions)
                .onGloballyPositioned { coordinates -> field.coordinates = coordinates }
                .focusRequester(field.focusRequester)
                .onFocusChanged { focusState -> actions.onFieldFocusChanged(field.sectionId, focusState.isFocused) }
                .onPreviewKeyEvent { event ->
                    (slashMenu != null && slashMenu.handleKey(event)) ||
                        handlePastePictureShortcut(event, onPastePicture) ||
                        handleFormatShortcut(event, onToggleFormat) ||
                        handleListItemShortcut(event, actions) ||
                        handleSectionKey(event, field, state.selectionAcrossSections, actions)
                }
                .showCursorLineInsteadOfOtherLines { field.cursorRect() }
                .linkHover(linkHoverState) { field.textLayout.value }
                .openLinksOnPress(
                    onOpenWebLink = onOpenLink,
                    onRightClickLink = { link, position -> linkHoverState.openMenuFor(link, position) }
                ) { field.textLayout.value }
                .drawBehind {
                    val currentLayout = field.textLayout.value ?: return@drawBehind
                    drawPreviewDecorations(
                        decorations = preview.decorations,
                        textLayout = currentLayout,
                        pageColor = colorScheme.background,
                        surfaceColor = colorScheme.surface,
                        dividerColor = colorScheme.outlineVariant
                    )
                    drawSelectedText(field.sectionId, value.text, preview, currentLayout, state.selectionAcrossSections, selectionColor)
                }
        )
    }
    LinkContextMenu(linkHoverState, onOpenWebLink = onOpenLink)
}

/** Remembers how the cursor is painted at its current place. */
@Composable
private fun rememberCursorBrush(field: SectionField, value: TextFieldValue, preview: MarkdownPreview): Brush {
    val color = MaterialTheme.colorScheme.primary
    val cursorEdges = rememberCursorEdges(field.textLayout, value.selection.start, preview)
    return remember(color, cursorEdges) { cursorBrushFor(color, cursorEdges) }
}

/** Moves the cursor to a right-clicked section that doesn't have it, so pasting from the menu puts text there. */
private fun Modifier.placesCursorOnRightClick(
    field: SectionField,
    state: MarkdownFileState,
    actions: MarkdownEditorActions
): Modifier = pointerInput(field, actions) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val press = event.changes.first()
            val isRightClick = event.type == PointerEventType.Press && event.buttons.isSecondaryPressed
            if (!isRightClick || press.isConsumed || state.focusedSectionId == field.sectionId) continue
            val layout = field.textLayout.value ?: continue
            val clickedOffset = field.offsetMapping.transformedToOriginal(layout.getOffsetForPosition(press.position))
            actions.moveCursorInSection(field.sectionId, clickedOffset)
        }
    }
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
