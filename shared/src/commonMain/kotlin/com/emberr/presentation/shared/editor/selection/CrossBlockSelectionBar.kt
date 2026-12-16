// The formatting bar shown when a text selection spans several blocks, with its highlight and color circles.
package com.emberr.presentation.shared.editor.selection

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.input.IconTooltipPosition
import com.emberr.presentation.shared.components.buttons.SmallRoundedCornerShape
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.editor.formatting.HighlightColorCircles
import com.emberr.presentation.shared.editor.formatting.ColorPickerFormatName
import com.emberr.presentation.shared.editor.formatting.HighlightFormatName
import com.emberr.presentation.shared.editor.formatting.TextAndBackgroundColorCircles
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.clipboard_text3
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.format_bold
import emberr.shared.generated.resources.italic
import emberr.shared.generated.resources.scissor2
import emberr.shared.generated.resources.select_all
import emberr.shared.generated.resources.text_highlight
import emberr.shared.generated.resources.text_x
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.underline
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.editor_copy
import emberr.shared.generated.resources.editor_cut
import emberr.shared.generated.resources.editor_format_bold
import emberr.shared.generated.resources.editor_format_highlight
import emberr.shared.generated.resources.editor_format_italic
import emberr.shared.generated.resources.editor_format_strikethrough
import emberr.shared.generated.resources.editor_format_underline
import emberr.shared.generated.resources.editor_paste
import emberr.shared.generated.resources.editor_select_all
import emberr.shared.generated.resources.editor_color
import emberr.shared.generated.resources.background_color
import org.jetbrains.compose.resources.stringResource

private val SelectionBarShape = RoundedCornerShape(12.dp)
private val SelectionBarGapFromText = 8.dp
private val SelectionBarSideGutter = 16.dp

@Composable
fun CrossBlockSelectionBar(
    selection: CrossBlockSelectionState,
    listState: LazyListState,
    topInsetPx: Float,
    editorTopLeftInWindow: Offset,
    actions: TextSelectionMenuActions
) {
    val isShown by remember(selection) { derivedStateOf { selection.isActive && !selection.isBeingTouched } }
    var openColorPicker by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(isShown) {
        if (!isShown) openColorPicker = null
    }

    Layout(
        content = {
            if (isShown) {
                SelectionBarContent(
                    actions = actions,
                    openColorPicker = openColorPicker,
                    onOpenColorPickerChange = { openColorPicker = it }
                )
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { measurables, constraints ->
        val sideGutter = SelectionBarSideGutter.roundToPx()
        val bar = measurables.firstOrNull()?.measure(
            constraints.copy(minWidth = 0, minHeight = 0, maxWidth = (constraints.maxWidth - 2 * sideGutter).coerceAtLeast(0))
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (bar == null) return@layout
            val gap = SelectionBarGapFromText.toPx()
            val visibleTop = topInsetPx + gap
            val lowestTop = constraints.maxHeight - gap - bar.height
            val startRect = selection.cursorRectOf(SelectionEdge.Start)?.translate(-editorTopLeftInWindow)
            val endRect = selection.cursorRectOf(SelectionEdge.End)?.translate(-editorTopLeftInWindow)
            val aboveStart = startRect?.let { it.top - gap - bar.height }?.takeIf { it in visibleTop..lowestTop }
            val belowEndHandle = endRect?.let { it.bottom + 2 * SelectionHandleRadius.toPx() + gap }?.takeIf { it in visibleTop..lowestTop }
            val idsInSelection = selection.blockIdsInSelection().toSet()
            val isSelectionOnScreen = listState.layoutInfo.visibleItemsInfo.any { it.key in idsInSelection }
            val top = aboveStart ?: belowEndHandle ?: visibleTop.takeIf { isSelectionOnScreen } ?: return@layout
            bar.place(IntOffset((constraints.maxWidth - bar.width) / 2, top.roundToInt()))
        }
    }
}

/** The bar's formatting buttons, or the open highlight or color circles; a circle closes them, custom color picks keep them open. */
@Composable
private fun SelectionBarContent(
    actions: TextSelectionMenuActions,
    openColorPicker: String?,
    onOpenColorPickerChange: (String?) -> Unit
) {
    val tint = MaterialTheme.colorScheme.primary
    val toggleFormat = actions.toggleFormat
    Box(
        modifier = Modifier
            .emberrBorder(SelectionBarShape)
            .customEmberrShadow(SelectionBarShape)
            .clip(SelectionBarShape)
            .background(MaterialTheme.colorScheme.surface)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        if (openColorPicker == HighlightFormatName && toggleFormat != null) {
            Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                HighlightColorCircles(
                    onColorChosen = { formatWithColor ->
                        onOpenColorPickerChange(null)
                        toggleFormat(formatWithColor)
                    },
                    onClose = { onOpenColorPickerChange(null) },
                    onCustomColorChosen = toggleFormat
                )
            }
        } else if (openColorPicker == ColorPickerFormatName && toggleFormat != null) {
            Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                TextAndBackgroundColorCircles(
                    onColorChosen = { formatWithColor ->
                        onOpenColorPickerChange(null)
                        toggleFormat(formatWithColor)
                    },
                    onClose = { onOpenColorPickerChange(null) },
                    showsBlockBackground = actions.canColorBlockBackground,
                    onCustomColorChosen = toggleFormat
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                actions.copy?.let { SelectionBarButton(Res.drawable.copy, stringResource(Res.string.editor_copy), 18.dp, it) }
                actions.cut?.let { SelectionBarButton(Res.drawable.scissor2, stringResource(Res.string.editor_cut), 18.dp, it) }
                actions.paste?.let { SelectionBarButton(Res.drawable.clipboard_text3, stringResource(Res.string.editor_paste), 18.dp, it) }
                actions.delete?.let { SelectionBarButton(Res.drawable.trash, stringResource(Res.string.common_delete), 18.dp, it) }
                actions.selectAll?.let { selectAll ->
                    SelectionBarButton(Res.drawable.select_all, stringResource(Res.string.editor_select_all), 18.dp, selectAll)
                }
                if (toggleFormat != null) {
                    Box(Modifier.padding(horizontal = 6.dp).width(1.dp).height(18.dp).background(tint.copy(alpha = 0.2f)))
                    SelectionBarButton(Res.drawable.format_bold, stringResource(Res.string.editor_format_bold), 14.dp) { toggleFormat("bold") }
                    SelectionBarButton(Res.drawable.italic, stringResource(Res.string.editor_format_italic), 14.dp) { toggleFormat("italic") }
                    SelectionBarButton(Res.drawable.text_x, stringResource(Res.string.editor_format_strikethrough), 16.dp) { toggleFormat("strike") }
                    SelectionBarButton(Res.drawable.underline, stringResource(Res.string.editor_format_underline), 16.dp) { toggleFormat("underline") }
                    SelectionBarButton(Res.drawable.text_highlight, stringResource(Res.string.editor_format_highlight), 19.dp) { onOpenColorPickerChange(HighlightFormatName) }
                    SelectionBarButton(Res.drawable.background_color, stringResource(Res.string.editor_color), 18.dp) { onOpenColorPickerChange(ColorPickerFormatName) }
                }
            }
        }
    }
}

@Composable
private fun SelectionBarButton(icon: DrawableResource, label: String, iconSize: Dp, onClick: () -> Unit) {
    SelectionBarButtonFrame(tooltip = label, onClick = onClick) {
        Icon(painterResource(icon), label, modifier = Modifier.size(iconSize), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SelectionBarButtonFrame(tooltip: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    IconTooltip(text = tooltip, position = IconTooltipPosition.Above) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(SmallRoundedCornerShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}
