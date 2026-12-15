package com.emberr.presentation.shared.editor.selection

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.colorpicker.hexOfColor
import com.emberr.presentation.shared.components.colorpicker.label
import com.emberr.presentation.shared.editor.slash.SlashMenuCustomColorPick
import com.emberr.presentation.shared.editor.slash.SlashMenuIcon
import com.emberr.presentation.shared.editor.slash.SlashMenuItemData
import com.emberr.presentation.shared.editor.slash.SlashMenuSectionData
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.swatchColorOver
import com.emberr.ui.theme.textColorFor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.background_color
import emberr.shared.generated.resources.components_custom_color
import emberr.shared.generated.resources.editor_block_background
import emberr.shared.generated.resources.editor_color
import emberr.shared.generated.resources.editor_default_text_color
import emberr.shared.generated.resources.editor_no_background
import emberr.shared.generated.resources.editor_text_color
import emberr.shared.generated.resources.palette
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun colorMenuItem(
    onSetTextColor: (String?) -> Unit,
    onSetBackgroundColor: ((String?) -> Unit)?
): SlashMenuItemData {
    val isDarkTheme = LocalAppIsDark.current
    val noteBackgroundColor = MaterialTheme.colorScheme.background
    return SlashMenuItemData(
        label = stringResource(Res.string.editor_color),
        icon = SlashMenuIcon.Drawable(Res.drawable.background_color, 17.dp),
        action = {},
        submenuSections = listOfNotNull(
            SlashMenuSectionData(
                title = stringResource(Res.string.editor_text_color),
                items = listOf(
                    SlashMenuItemData(stringResource(Res.string.editor_default_text_color), Res.drawable.x, 14.dp) { onSetTextColor(null) }
                ) + HighlightColor.entries.map { color ->
                    SlashMenuItemData(color.label(), SlashMenuIcon.ColorDot(color.textColorFor(isDarkTheme))) {
                        onSetTextColor(color.storageName)
                    }
                } + customColorItem(
                    startColorHex = hexOfColor(HighlightColor.defaultColor.textColorFor(isDarkTheme)),
                    onColorPicked = onSetTextColor
                )
            ),
            onSetBackgroundColor?.let { setBackgroundColor ->
                SlashMenuSectionData(
                    title = stringResource(Res.string.editor_block_background),
                    items = listOf(
                        SlashMenuItemData(stringResource(Res.string.editor_no_background), Res.drawable.x, 14.dp) { setBackgroundColor(null) }
                    ) + HighlightColor.entries.map { color ->
                        SlashMenuItemData(
                            color.label(),
                            SlashMenuIcon.ColorDot(color.swatchColorOver(noteBackgroundColor, isDarkTheme))
                        ) {
                            setBackgroundColor(color.storageName)
                        }
                    } + customColorItem(
                        startColorHex = hexOfColor(HighlightColor.defaultColor.swatchColorOver(noteBackgroundColor, isDarkTheme)),
                        onColorPicked = setBackgroundColor
                    )
                )
            }
        )
    )
}

@Composable
private fun customColorItem(startColorHex: String, onColorPicked: (String) -> Unit): SlashMenuItemData =
    SlashMenuItemData(stringResource(Res.string.components_custom_color), Res.drawable.palette, 14.dp) {}
        .copy(customColorPick = SlashMenuCustomColorPick(startColorHex, onColorPicked))
