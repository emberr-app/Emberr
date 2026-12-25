// Places the checkboxes, callout icons, pictures and tables that sit on top of the preview's text.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.emberr.presentation.markdownfile.find.TextSearchResult
import com.emberr.presentation.markdownfile.pictures.OpenedPicture
import com.emberr.presentation.markdownfile.pictures.PreviewPictureView
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.editor.blockViews.callout.accentColor
import com.emberr.presentation.shared.editor.blockViews.callout.icon
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

private val overlayIconSize = 20.dp

/** Shows the overlays that are inside the visible part of the page. */
@Composable
fun MarkdownPreviewOverlays(
    preview: MarkdownPreview,
    textLayout: State<TextLayoutResult?>,
    visibleRange: ShownRange,
    searchResult: TextSearchResult,
    isReadOnly: Boolean,
    onOpenPicture: (OpenedPicture) -> Unit,
    onReplaceSourceText: (SourceRange, String) -> Unit
) {
    preview.calloutIcons.forEachIndexed { index, calloutIcon ->
        if (!ShownRange(calloutIcon.shownOffset, calloutIcon.shownOffset).overlaps(visibleRange)) return@forEachIndexed
        key("callout", index) {
            Icon(
                painterResource(calloutIcon.calloutType.icon()),
                contentDescription = null,
                tint = calloutIcon.calloutType.accentColor(),
                modifier = Modifier.placedAtText(textLayout, calloutIcon.shownOffset).size(overlayIconSize)
            )
        }
    }
    preview.checkboxes.forEachIndexed { index, checkbox ->
        if (!ShownRange(checkbox.shownOffset, checkbox.shownOffset).overlaps(visibleRange)) return@forEachIndexed
        key("checkbox", index) {
            EmberrCheckbox(
                checked = checkbox.isChecked,
                onCheckedChange = { isChecked ->
                    val stateRange = SourceRange(checkbox.stateIndex, checkbox.stateIndex + 1)
                    onReplaceSourceText(stateRange, if (isChecked) "x" else " ")
                },
                modifier = Modifier.placedAtText(textLayout, checkbox.shownOffset)
            )
        }
    }
    preview.pictures.forEachIndexed { index, picture ->
        val shownPicture = picture.shownPicture ?: return@forEachIndexed
        if (!ShownRange(picture.shownOffset, picture.shownOffset).overlaps(visibleRange)) return@forEachIndexed
        key("picture", index) {
            PreviewPictureView(picture, shownPicture, textLayout, onOpenPicture)
            val isCaptionEmpty = picture.captionRange != null && picture.captionRange.start == picture.captionRange.end
            if (isCaptionEmpty && !isReadOnly) EmptyCaptionHint(picture, textLayout)
        }
    }
    preview.tables.forEachIndexed { index, table ->
        if (!table.shownRange.overlaps(visibleRange)) return@forEachIndexed
        key("table", index) {
            PreviewTableView(table, searchResult, onReplaceSourceText, Modifier.fillingTextLines(textLayout, table.shownRange))
        }
    }
}

/** Places content at a position in the text, centered on its letters. */
private fun Modifier.placedAtText(textLayout: State<TextLayoutResult?>, shownOffset: Int): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(placeable.width, placeable.height) {
            val currentLayout = textLayout.value
            if (currentLayout != null) {
                val line = currentLayout.lineAt(shownOffset)
                val lineCenter = currentLayout.letterMiddleOf(line)
                val safeOffset = shownOffset.coerceAtMost(currentLayout.layoutInput.text.length)
                val left = currentLayout.getHorizontalPosition(safeOffset, usePrimaryDirection = true)
                placeable.place(left.roundToInt(), (lineCenter - placeable.height / 2f).roundToInt())
            }
        }
    }

/** Stretches a table over its lines, as wide as the boxes, with its "add column" button past their right edge. */
private fun Modifier.fillingTextLines(textLayout: State<TextLayoutResult?>, shownRange: ShownRange): Modifier =
    layout { measurable, constraints ->
        val currentLayout = textLayout.value
        val top = currentLayout?.topOf(shownRange) ?: 0f
        val bottom = currentLayout?.bottomOf(shownRange) ?: 0f
        val height = (bottom - top).roundToInt().coerceAtLeast(0)
        val sideOutset = boxSideOutset.roundToPx()
        val tableWidth = constraints.maxWidth + sideOutset * 2 + addColumnButtonWidth.roundToPx()
        val placeable = measurable.measure(Constraints.fixed(tableWidth, height))
        layout(constraints.maxWidth, placeable.height) {
            placeable.place(-sideOutset, top.roundToInt())
        }
    }
