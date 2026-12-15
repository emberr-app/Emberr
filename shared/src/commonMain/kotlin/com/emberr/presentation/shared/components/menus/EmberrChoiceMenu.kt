// A menu that lets the person pick one of a few choices, as a desktop menu or a phone menu.
package com.emberr.presentation.shared.components.menus

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.emberr.domain.util.system.isDesktopPlatform

/** Lists the choices with the chosen one marked and optional content before or after each label; picking one runs onChoose and closes the menu. */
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
    icon: (@Composable (T) -> Unit)? = null,
    trailing: (@Composable (T) -> Unit)? = null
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
                    icon = optionContent(choice, icon),
                    trailing = optionContent(choice, trailing),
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
                    icon = optionContent(choice, icon),
                    trailing = optionContent(choice, trailing),
                    onClick = {
                        onDismiss()
                        onChoose(choice)
                    }
                )
            }
        }
    }
}

/** The choice's icon or trailing content for its menu row, or null when the menu has none. */
private fun <T> optionContent(choice: T, content: (@Composable (T) -> Unit)?): (@Composable () -> Unit)? {
    if (content == null) return null
    return { content(choice) }
}
