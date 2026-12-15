package com.emberr.presentation.shared.editor.toolbar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.input.IconTooltipPosition
import com.emberr.presentation.shared.components.buttons.SmallRoundedCornerShape
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.editor.formatting.ColorSectionHeading
import com.emberr.presentation.shared.editor.formatting.HighlightFormatName
import com.emberr.presentation.shared.editor.formatting.NoteColorCircleRow
import com.emberr.presentation.shared.editor.formatting.NoteColorKind
import com.emberr.presentation.shared.editor.formatting.formatWithColor
import com.emberr.presentation.shared.editor.formatting.shortcutHintForFormat
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.format_bold
import emberr.shared.generated.resources.italic
import emberr.shared.generated.resources.text_highlight
import emberr.shared.generated.resources.text_x
import emberr.shared.generated.resources.underline
import dev.chrisbanes.haze.HazeState
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.editor_block_background
import emberr.shared.generated.resources.editor_format_bold
import emberr.shared.generated.resources.editor_format_highlight
import emberr.shared.generated.resources.editor_format_italic
import emberr.shared.generated.resources.editor_format_strikethrough
import emberr.shared.generated.resources.editor_format_underline
import emberr.shared.generated.resources.editor_text_color
import org.jetbrains.compose.resources.stringResource

internal val DefaultCornerShape = RoundedCornerShape(12.dp)

@Composable
internal fun InlineFormatButtons(
    tint: Color,
    iconSize: Dp,
    onToggleFormat: (String) -> Unit,
    onHighlightClick: () -> Unit,
    enabled: Boolean = true
) {
    ToolbarButton(enabled = enabled, tooltip = stringResource(Res.string.editor_format_bold), shortcutHint = shortcutHintForFormat("bold"), onClick = { onToggleFormat("bold") }) {
        Icon(painterResource(Res.drawable.format_bold), stringResource(Res.string.editor_format_bold), tint = tint, modifier = Modifier.size(iconSize - 4.dp))
    }
    ToolbarButton(enabled = enabled, tooltip = stringResource(Res.string.editor_format_italic), shortcutHint = shortcutHintForFormat("italic"), onClick = { onToggleFormat("italic") }) {
        Icon(painterResource(Res.drawable.italic), stringResource(Res.string.editor_format_italic), tint = tint, modifier = Modifier.size(iconSize - 4.dp))
    }
    ToolbarButton(enabled = enabled, tooltip = stringResource(Res.string.editor_format_strikethrough), shortcutHint = shortcutHintForFormat("strike"), onClick = { onToggleFormat("strike") }) {
        Icon(painterResource(Res.drawable.text_x), stringResource(Res.string.editor_format_strikethrough), tint = tint, modifier = Modifier.size(iconSize - 2.dp))
    }
    ToolbarButton(enabled = enabled, tooltip = stringResource(Res.string.editor_format_underline), shortcutHint = shortcutHintForFormat("underline"), onClick = { onToggleFormat("underline") }) {
        Icon(painterResource(Res.drawable.underline), stringResource(Res.string.editor_format_underline), tint = tint, modifier = Modifier.size(iconSize - 2.dp))
    }
    ToolbarButton(enabled = enabled, tooltip = stringResource(Res.string.editor_format_highlight), shortcutHint = shortcutHintForFormat("highlight"), onClick = onHighlightClick) {
        Icon(painterResource(Res.drawable.text_highlight), stringResource(Res.string.editor_format_highlight), tint = tint, modifier = Modifier.size(iconSize + 1.dp))
    }
}

@Composable
internal fun FloatingHighlightColors(hazeState: HazeState, onColorChosen: (String) -> Unit, onClose: () -> Unit) {
    FloatingColorsSurface(hazeState = hazeState) {
        NoteColorCircleRow(
            kind = NoteColorKind.HIGHLIGHT,
            onColorNameChosen = { colorName -> onColorChosen(formatWithColor(HighlightFormatName, colorName)) },
            onClose = onClose
        )
    }
}

@Composable
internal fun FloatingTextAndBackgroundColors(
    hazeState: HazeState,
    onTextColorChosen: (String?) -> Unit,
    onBackgroundColorChosen: (String?) -> Unit,
    onClose: () -> Unit,
    showsBlockBackground: Boolean = true,
    modifier: Modifier = Modifier
) {
    FloatingColorsSurface(hazeState = hazeState, modifier = modifier) {
        Column {
            ColorSectionHeading(stringResource(Res.string.editor_text_color), FloatingHeadingPadding, FloatingCloseIconSize, onClose = onClose)
            NoteColorCircleRow(
                kind = NoteColorKind.TEXT,
                onColorNameChosen = onTextColorChosen
            )
            if (showsBlockBackground) {
                ColorSectionHeading(stringResource(Res.string.editor_block_background), FloatingHeadingPadding, FloatingCloseIconSize)
                NoteColorCircleRow(
                    kind = NoteColorKind.BACKGROUND,
                    onColorNameChosen = onBackgroundColorChosen
                )
            }
        }
    }
}

@Composable
private fun FloatingColorsSurface(hazeState: HazeState, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = DefaultCornerShape,
        color = Color.Transparent,
        modifier = modifier
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .emberrBorder(DefaultCornerShape)
            .customEmberrShadow(DefaultCornerShape)
            .clip(DefaultCornerShape)
            .emberrBlur(hazeState, EmberrBlur.Regular),
        content = content
    )
}

private val ToolbarButtonSize = 34.dp
private val FloatingHeadingPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp)
private val FloatingCloseIconSize = 16.dp

@Composable
internal fun ToolbarButton(
    enabled: Boolean = true,
    tooltip: String? = null,
    shortcutHint: String? = null,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    IconTooltip(text = tooltip, position = IconTooltipPosition.Above, shortcutHint = shortcutHint) {
        Box(
            modifier = Modifier
                .size(ToolbarButtonSize)
                .clip(SmallRoundedCornerShape)
                .clickable(enabled = enabled) { onClick() },
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@Composable
internal fun ToolbarLabel(label: String, tint: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(ToolbarButtonSize)
            .defaultMinSize(minWidth = ToolbarButtonSize)
            .clip(SmallRoundedCornerShape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
internal fun ToolbarDivider(tint: Color) {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(18.dp)
            .background(tint.copy(alpha = 0.2f))
    )
}
