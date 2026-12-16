// A desktop menu row with an icon that opens its own menu beside it.
package com.emberr.presentation.shared.components.menus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val DefaultSubmenuItemMenuWidth = 240.dp
private val SubmenuContentVerticalPadding = 4.dp

/** A desktop menu row with an icon that opens its own menu beside it. */
@Composable
internal fun DesktopSubmenuItem(
    icon: Painter,
    text: String,
    menuWidth: Dp = DefaultSubmenuItemMenuWidth,
    iconSize: Dp = EmberrMenuIconSize,
    content: @Composable ColumnScope.() -> Unit
) {
    EmberrDesktopSubmenu(
        menuWidthEstimate = menuWidth,
        anchor = { openSubmenu, _ ->
            EmberrDesktopMenuOption(label = text, icon = { EmberrMenuIcon(icon, iconSize = iconSize) }, onClick = openSubmenu)
        }
    ) { isOpen, closeSubmenu ->
        EmberrDesktopMenu(
            expanded = isOpen,
            onDismissRequest = closeSubmenu,
            modifier = Modifier.width(menuWidth)
        ) {
            Column(modifier = Modifier.padding(vertical = SubmenuContentVerticalPadding), content = content)
        }
    }
}
