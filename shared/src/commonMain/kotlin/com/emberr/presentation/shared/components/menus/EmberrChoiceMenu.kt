// A menu that lets the person pick one of a few choices, as a desktop menu or a phone menu.
package com.emberr.presentation.shared.components.menus

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.emberr.domain.util.system.isDesktopPlatform

/** Lists the choices with the chosen one marked; picking one runs onChoose and closes the menu. */
@Composable
fun <T> EmberrChoiceMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    choices: List<T>,
    chosen: T,
    desktopWidth: Dp,
    label: @Composable (T) -> String,
    onDismiss: () -> Unit,
    onChoose: (T) -> Unit,
    icon: (@Composable (T) -> Unit)? = null
) {
    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(desktopWidth)
        ) {
            choices.forEach { choice ->
                EmberrDesktopMenuOption(
                    label = label(choice),
                    isSelected = choice == chosen,
                    icon = optionIcon(choice, icon),
                    onClick = {
                        onChoose(choice)
                        onDismiss()
                    }
                )
            }
        }
    } else {
        EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
            choices.forEach { choice ->
                EmberrMobileMenuOption(
                    label = label(choice),
                    isSelected = choice == chosen,
                    icon = optionIcon(choice, icon),
                    onClick = {
                        onDismiss()
                        onChoose(choice)
                    }
                )
            }
        }
    }
}

/** The choice's icon for its menu row, or null when the menu has no icons. */
private fun <T> optionIcon(choice: T, icon: (@Composable (T) -> Unit)?): (@Composable () -> Unit)? {
    if (icon == null) return null
    return { icon(choice) }
}
