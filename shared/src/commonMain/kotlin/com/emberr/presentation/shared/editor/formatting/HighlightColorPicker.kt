// The highlight, text color and background color circles shown in the editor's menus and toolbars.
package com.emberr.presentation.shared.editor.formatting

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.colorpicker.ColorSwatchSize
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.menus.LocalIsInsideDesktopMenu
import com.emberr.presentation.shared.components.colorpicker.EmberrColorSwatch
import com.emberr.presentation.shared.components.colorpicker.EmberrColorSwatchFlowRow
import com.emberr.presentation.shared.components.colorpicker.EmberrCustomColorSwatchSavedOnPick
import com.emberr.presentation.shared.components.colorpicker.hexOfColor
import com.emberr.presentation.shared.components.colorpicker.label
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.swatchColorOver
import com.emberr.ui.theme.textColorFor
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.components_custom_color
import emberr.shared.generated.resources.editor_close_colours
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.x
import emberr.shared.generated.resources.editor_block_background
import emberr.shared.generated.resources.editor_default_text_color
import emberr.shared.generated.resources.editor_format_highlight
import emberr.shared.generated.resources.editor_no_background
import emberr.shared.generated.resources.editor_no_highlight
import emberr.shared.generated.resources.editor_text_color
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val ColorCirclesHeadingPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp)
private val ColorCirclesCloseIconSize = 14.dp
private val ColorCircleRowPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
private val MenuCircleRowPadding = PaddingValues(top = 8.dp)
private val MenuLaterHeadingPadding = PaddingValues(top = 14.dp)

internal enum class NoteColorKind { HIGHLIGHT, TEXT, BACKGROUND }

/** The highlight color circles; onCustomColorChosen gets each custom color pick, so a menu can close on a circle but stay open while picking. */
@Composable
fun HighlightColorCircles(onColorChosen: (String) -> Unit, onClose: () -> Unit, onCustomColorChosen: (String) -> Unit = onColorChosen) {
    NoteColorCircleRow(
        kind = NoteColorKind.HIGHLIGHT,
        padding = if (LocalIsInsideDesktopMenu.current) EmberrDesktopMenuFieldPadding else ColorCircleRowPadding,
        onColorNameChosen = { colorName -> onColorChosen(formatWithColor(HighlightFormatName, colorName)) },
        onClose = onClose,
        onCustomColorNameChosen = { colorHex -> onCustomColorChosen(formatWithColor(HighlightFormatName, colorHex)) }
    )
}

/** The text color and block background circles, evenly inset inside a desktop menu; onCustomColorChosen gets each custom color pick, so a menu can close on a circle but stay open while picking. */
@Composable
fun TextAndBackgroundColorCircles(
    onColorChosen: (String) -> Unit,
    onClose: () -> Unit,
    showsBlockBackground: Boolean = true,
    onCustomColorChosen: (String) -> Unit = onColorChosen
) {
    val isInsideDesktopMenu = LocalIsInsideDesktopMenu.current
    val outerPadding = if (isInsideDesktopMenu) EmberrDesktopMenuFieldPadding else PaddingValues(0.dp)
    val firstHeadingPadding = if (isInsideDesktopMenu) PaddingValues(0.dp) else ColorCirclesHeadingPadding
    val laterHeadingPadding = if (isInsideDesktopMenu) MenuLaterHeadingPadding else ColorCirclesHeadingPadding
    val rowPadding = if (isInsideDesktopMenu) MenuCircleRowPadding else ColorCircleRowPadding
    Column(modifier = Modifier.width(IntrinsicSize.Max).padding(outerPadding)) {
        ColorSectionHeading(stringResource(Res.string.editor_text_color), firstHeadingPadding, ColorCirclesCloseIconSize, onClose = onClose)
        NoteColorCircleRow(
            kind = NoteColorKind.TEXT,
            padding = rowPadding,
            onColorNameChosen = { colorName -> onColorChosen(formatWithColor(TextColorFormatName, colorName)) },
            onCustomColorNameChosen = { colorHex -> onCustomColorChosen(formatWithColor(TextColorFormatName, colorHex)) }
        )
        if (showsBlockBackground) {
            ColorSectionHeading(stringResource(Res.string.editor_block_background), laterHeadingPadding, ColorCirclesCloseIconSize)
            NoteColorCircleRow(
                kind = NoteColorKind.BACKGROUND,
                padding = rowPadding,
                onColorNameChosen = { colorName -> onColorChosen(formatWithColor(BackgroundFormatName, colorName)) },
                onCustomColorNameChosen = { colorHex -> onCustomColorChosen(formatWithColor(BackgroundFormatName, colorHex)) }
            )
        }
    }
}

/** Shows a color section's small heading, with a close ✕ at its end when it can close the colors. */
@Composable
internal fun ColorSectionHeading(title: String, padding: PaddingValues, closeIconSize: Dp, onClose: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(padding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.weight(1f)
        )
        if (onClose != null) {
            Icon(
                painterResource(Res.drawable.x),
                stringResource(Res.string.editor_close_colours),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier
                    .size(closeIconSize)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
            )
        }
    }
}

/** One row of note color circles: an optional close button, no color, the suggested colors and the custom color circle, whose picks go to onCustomColorNameChosen. */
@Composable
internal fun NoteColorCircleRow(
    kind: NoteColorKind,
    onColorNameChosen: (String?) -> Unit,
    onClose: (() -> Unit)? = null,
    onCustomColorNameChosen: (String) -> Unit = onColorNameChosen,
    padding: PaddingValues = ColorCircleRowPadding
) {
    val isDarkTheme = LocalAppIsDark.current
    val noteBackgroundColor = MaterialTheme.colorScheme.background
    fun circleColorOf(color: HighlightColor): Color = when (kind) {
        NoteColorKind.TEXT -> color.textColorFor(isDarkTheme)
        NoteColorKind.HIGHLIGHT, NoteColorKind.BACKGROUND -> color.swatchColorOver(noteBackgroundColor, isDarkTheme)
    }

    val closeButtonCount = if (onClose != null) 1 else 0
    val noColorCircleCount = 1
    val customColorCircleCount = 1
    val circleCount = closeButtonCount + noColorCircleCount + HighlightColor.suggestedColors.size + customColorCircleCount
    EmberrColorSwatchFlowRow(circleCount = circleCount, modifier = Modifier.padding(padding)) {
        if (onClose != null) CloseColorsButton(onClose)
        EmberrColorSwatch(color = null, label = noColorLabelOf(kind), isSelected = false, onClick = { onColorNameChosen(null) })
        HighlightColor.suggestedColors.forEach { highlightColor ->
            EmberrColorSwatch(
                color = circleColorOf(highlightColor),
                label = highlightColor.label(),
                isSelected = false,
                onClick = { onColorNameChosen(highlightColor.storageName) }
            )
        }
        NoteCustomColorCircle(
            pickerTitle = pickerTitleOf(kind),
            pickerStartColor = circleColorOf(HighlightColor.defaultColor),
            onColorPicked = onCustomColorNameChosen
        )
    }
}

@Composable
private fun NoteCustomColorCircle(pickerTitle: String, pickerStartColor: Color, onColorPicked: (String) -> Unit) {
    val selectionWhenOpened = remember { EditorSelectionWhenColorsOpened.capture() }
    val latestOnColorPicked by rememberUpdatedState(onColorPicked)
    val applyColorHex: (String) -> Unit = { colorHex ->
        selectionWhenOpened.runWithSelectionRestored { latestOnColorPicked(colorHex) }
    }
    if (isDesktopPlatform) {
        EmberrCustomColorSwatchSavedOnPick(
            pickerTitle = pickerTitle,
            savedCustomColorHex = null,
            pickerStartColor = pickerStartColor,
            onColorPicked = applyColorHex
        )
        return
    }
    EmberrColorSwatch(
        color = null,
        label = stringResource(Res.string.components_custom_color),
        isSelected = false,
        onClick = {
            NoteCustomColorPicker.openRequest = NoteCustomColorRequest(
                pickerTitle = pickerTitle,
                startColorHex = hexOfColor(pickerStartColor),
                selectionWhenOpened = selectionWhenOpened,
                applyColorHex = applyColorHex
            )
        },
        isCustomColorSwatch = true
    )
}

/** Shows a swatch-sized round ✕ at the end of the color circles that closes them. */
@Composable
private fun CloseColorsButton(onClose: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(ColorSwatchSize)
            .clip(CircleShape)
            .clickable(onClick = onClose)
    ) {
        Icon(
            painterResource(Res.drawable.x),
            stringResource(Res.string.editor_close_colours),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(ColorSwatchSize / 2)
        )
    }
}

@Composable
private fun noColorLabelOf(kind: NoteColorKind): String = stringResource(
    when (kind) {
        NoteColorKind.HIGHLIGHT -> Res.string.editor_no_highlight
        NoteColorKind.TEXT -> Res.string.editor_default_text_color
        NoteColorKind.BACKGROUND -> Res.string.editor_no_background
    }
)

@Composable
private fun pickerTitleOf(kind: NoteColorKind): String = stringResource(
    when (kind) {
        NoteColorKind.HIGHLIGHT -> Res.string.editor_format_highlight
        NoteColorKind.TEXT -> Res.string.editor_text_color
        NoteColorKind.BACKGROUND -> Res.string.editor_block_background
    }
)
