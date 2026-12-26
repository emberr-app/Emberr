// Shows one section of the file: its text field with checkboxes, pictures, tables and buttons on top.
package com.emberr.presentation.markdownfile.sections

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.markdownfile.MarkdownEditorActions
import com.emberr.presentation.markdownfile.MarkdownTextField
import com.emberr.presentation.markdownfile.find.SectionMatches
import com.emberr.presentation.markdownfile.gutter.AddLineButton
import com.emberr.presentation.markdownfile.gutter.CopyCodeButton
import com.emberr.presentation.markdownfile.gutter.PageMouse
import com.emberr.presentation.markdownfile.gutter.followsPageMouse
import com.emberr.presentation.markdownfile.pictures.KeepCaptionInView
import com.emberr.presentation.markdownfile.pictures.OpenedPicture
import com.emberr.presentation.markdownfile.preview.EmptyFileHint
import com.emberr.presentation.markdownfile.preview.MarkdownPreviewOverlays
import com.emberr.presentation.markdownfile.preview.boxSidePadding
import com.emberr.presentation.markdownfile.preview.rememberCursorEdges
import com.emberr.presentation.markdownfile.slash.MarkdownSlashMenu
import com.emberr.presentation.markdownfile.slash.MarkdownSlashMenuPopup
import com.emberr.presentation.shared.editor.centeredWithMaxWidth

private val pageSideMargin = 48.dp

/** Shows a section and reads its own text from the state, so typing in one section doesn't redraw the others. */
@Composable
fun SectionView(
    sectionId: String,
    state: MarkdownFileState,
    actions: MarkdownEditorActions,
    previews: SectionPreviews,
    pageMouse: PageMouse,
    slashMenu: MarkdownSlashMenu?,
    matches: SectionMatches,
    isReadOnly: Boolean,
    pageMaxWidth: Dp,
    onOpenLink: (address: String) -> Unit,
    onPastePicture: (() -> Unit)?
) {
    val field = remember(state, sectionId) { SectionField(sectionId, state) }
    val currentContent by remember(state, sectionId) { derivedStateOf { state.contentOf(sectionId) } }
    // Lets the selection and the cursor find this section while it is on screen.
    DisposableEffect(field) {
        state.addField(field)
        onDispose { state.removeField(field) }
    }
    val content = currentContent ?: return
    val preview = previews.previewOf(sectionId, content.value.text, content.isStartOfFile, content.isBox)
    // Keeps the field's positions in step with the text on screen.
    SideEffect { field.offsetMapping = preview.offsetMapping }
    val fieldRequester = remember { BringIntoViewRequester() }
    if (content.hasCursor) {
        val cursorEdges = rememberCursorEdges(field.textLayout, content.value.selection.start, preview)
        KeepCaptionInView(content.value.selection, preview, cursorEdges, fieldRequester)
    }

    Box(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates -> state.selectionAcrossSections.rememberBlockCoordinates(sectionId, coordinates) }
            .followsPageMouse(pageMouse, sectionId)
            .centeredWithMaxWidth(pageMaxWidth)
            .padding(horizontal = pageSideMargin)
            .onSizeChanged { size -> state.textWidthPx = size.width }
            .padding(horizontal = if (content.isBox) boxSidePadding else 0.dp)
    ) {
        MarkdownTextField(
            field = field,
            value = content.value,
            preview = preview,
            state = state,
            actions = actions,
            isReadOnly = isReadOnly,
            slashMenu = slashMenu,
            matches = matches,
            onOpenLink = onOpenLink,
            onPastePicture = onPastePicture,
            modifier = Modifier.fillMaxWidth().bringIntoViewRequester(fieldRequester)
        )
        if (actions.canAddMarkdown && content.isOnlySection && content.value.text.isEmpty()) EmptyFileHint(field.textLayout)
        if (slashMenu != null) SectionSlashMenu(slashMenu, sectionId, state, field, previews)
        MarkdownPreviewOverlays(
            preview = preview,
            textLayout = field.textLayout,
            matches = matches,
            isReadOnly = isReadOnly,
            onOpenPicture = { picture, boundsInRoot -> state.openedPicture = OpenedPicture(sectionId, picture, boundsInRoot) },
            onTableFocused = { state.selectionAcrossSections.clear() },
            onReplaceSourceText = { range, replacement -> actions.replaceSourceText(sectionId, range, replacement) }
        )
        CopyCodeButton(pageMouse, sectionId, preview, field.textLayout)
        if (actions.canAddMarkdown) {
            AddLineButton(pageMouse, sectionId, content.value.text, content.isBox, preview, field.textLayout) { block ->
                actions.addLineBelow(sectionId, block)
            }
        }
    }
}

/** Shows the "/" menu beside its "/" in this section. */
@Composable
private fun SectionSlashMenu(
    slashMenu: MarkdownSlashMenu,
    sectionId: String,
    state: MarkdownFileState,
    field: SectionField,
    previews: SectionPreviews
) {
    val slashIndex = state.slashPosition.index ?: return
    val section = state.sections.sectionWith(sectionId) ?: return
    if (slashIndex !in section.start until section.end) return
    MarkdownSlashMenuPopup(slashMenu, slashIndex - section.start, previews.previewOf(section), field.textLayout.value)
}
