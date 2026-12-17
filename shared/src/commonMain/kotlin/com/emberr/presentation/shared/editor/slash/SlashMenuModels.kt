// The rows, icons and sections that slash menus and block menus are built from.
package com.emberr.presentation.shared.editor.slash

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource

val SlashMenuIconSlot = 18.dp
val SlashMenuIconSize = 16.dp

sealed interface SlashMenuIcon {
    data class Drawable(val resource: DrawableResource, val size: Dp = SlashMenuIconSize) : SlashMenuIcon
    data class Vector(val image: ImageVector, val size: Dp = SlashMenuIconSlot) : SlashMenuIcon
    data class Label(val text: String) : SlashMenuIcon
    data class NoteIcon(val savedIcon: String) : SlashMenuIcon
    data class ColorDot(val color: Color) : SlashMenuIcon
    data class NoteColorDot(val colorName: String, val isTextColor: Boolean) : SlashMenuIcon
}

class SlashMenuCustomColorPick(val startColorHex: String, val onColorPicked: (String) -> Unit)

/** Makes a menu row open the icon picker beside the menu, handing back the picked icon's saved text, or null when the icon is removed. */
class SlashMenuIconPick(val currentIcon: String?, val onIconChange: (savedIcon: String?) -> Unit)

/** One row of a slash or block menu: what it shows and what tapping it does, opens or picks. */
data class SlashMenuItemData(
    val label: String,
    val icon: SlashMenuIcon,
    val action: () -> Unit,
    val submenuSections: List<SlashMenuSectionData>?,
    val searchWords: List<String> = emptyList(),
    val shortcutHint: String? = null,
    val showsOnlyWhenSearching: Boolean = false,
    val customColorPick: SlashMenuCustomColorPick? = null,
    val iconPick: SlashMenuIconPick? = null
) {
    constructor(label: String, icon: SlashMenuIcon, action: () -> Unit) : this(label, icon, action, null)
}

fun SlashMenuItemData(label: String, icon: DrawableResource, size: Dp = SlashMenuIconSize, action: () -> Unit) =
    SlashMenuItemData(label, SlashMenuIcon.Drawable(icon, size), action)

fun SlashMenuItemData(label: String, icon: ImageVector, size: Dp = SlashMenuIconSlot, action: () -> Unit) =
    SlashMenuItemData(label, SlashMenuIcon.Vector(icon, size), action)

data class SlashMenuSectionData(
    val title: String,
    val items: List<SlashMenuItemData>
)
