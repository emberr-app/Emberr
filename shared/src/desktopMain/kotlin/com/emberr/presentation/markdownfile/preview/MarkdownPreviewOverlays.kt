// Places the checkboxes, callout icons, pictures and tables that sit on top of the preview's text.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.presentation.markdownfile.find.SectionMatches
import com.emberr.presentation.markdownfile.pictures.PreviewPictureView
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.editor.blockViews.callout.accentColor
import com.emberr.presentation.shared.editor.blockViews.callout.icon
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

private val overlayIconSize = 20.dp

/** Shows the overlays of one section; onTableFocused runs when the keyboard goes into a table cell. */
@Composable
fun MarkdownPreviewOverlays(
    preview: MarkdownPreview,
    textLayout: State<TextLayoutResult?>,
    matches: SectionMatches,
    isReadOnly: Boolean,
    onOpenPicture: (picture: PreviewPicture, boundsInRoot: Rect?) -> Unit,
    onTableFocused: () -> Unit,
    onReplaceSourceText: (SourceRange, String) -> Unit
) {
    preview.calloutIcons.forEachIndexed { index, calloutIcon ->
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
        key("picture", index) {
            PreviewPictureView(picture, shownPicture, textLayout) { boundsInRoot -> onOpenPicture(picture, boundsInRoot) }
            val isCaptionEmpty = picture.captionRange != null && picture.captionRange.start == picture.captionRange.end
            if (isCaptionEmpty && !isReadOnly) EmptyCaptionHint(picture, textLayout)
        }
    }
    preview.tables.forEachIndexed { index, table ->
        key("table", index) {
            PreviewTableView(
                table = table,
                matches = matches,
                onReplaceSourceText = onReplaceSourceText,
                modifier = Modifier
                    .fillingTextLines(textLayout, table)
                    .onFocusChanged { focusState -> if (focusState.hasFocus) onTableFocused() }
            )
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

/** Stretches a table over its lines, with its "add column" button past their right edge, but still inside of a callout. */
private fun Modifier.fillingTextLines(textLayout: State<TextLayoutResult?>, table: PreviewTable): Modifier =
    layout { measurable, constraints ->
        val currentLayout = textLayout.value
        val top = currentLayout?.topOf(table.shownRange) ?: 0f
        val bottom = (currentLayout?.bottomOf(table.shownRange) ?: 0f) - table.roomBelow.sp.toPx()
        val height = (bottom - top).roundToInt().coerceAtLeast(0)
        val roomBesideTable = if (table.isInQuote) roomBesideQuotedTable.roundToPx() else 0
        val tableWidth = constraints.maxWidth - roomBesideTable + addColumnButtonWidth.roundToPx()
        val placeable = measurable.measure(Constraints.fixed(tableWidth, height))
        layout(constraints.maxWidth, placeable.height) {
            placeable.place(0, top.roundToInt())
        }
    }
