// The menu of choices that opens under a row of the event and to-do sheet.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor

private val RowMenuGap = 6.dp
internal val RowMenuMinWidth = 160.dp
internal val RowMenuMaxWidth = 280.dp

/** Places a menu just below the row value or button it belongs to. */
@Composable
internal fun BoxScope.BelowRowValue(menu: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .offset(y = RowMenuGap)
            .size(0.dp)
    ) {
        menu()
    }
}

/** One choice in the menu of a row. */
internal class EditorChoice(
    val label: String,
    val onClick: () -> Unit,
    val isSelected: Boolean = false,
    val dotColor: Color? = null
)

/** A list of choices for a row, shown as a desktop menu or a phone menu. */
@Composable
internal fun BoxScope.EditorChoiceMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    choices: List<EditorChoice>,
    onDismiss: () -> Unit
) {
    if (isDesktopPlatform) {
        if (expanded) BelowRowValue {
            EmberrDesktopMenu(
                expanded = true,
                onDismissRequest = onDismiss,
                modifier = Modifier.widthIn(min = RowMenuMinWidth, max = RowMenuMaxWidth)
            ) {
                choices.forEach { choice ->
                    EmberrDesktopMenuOption(
                        label = choice.label,
                        isSelected = choice.isSelected,
                        icon = choiceIcon(choice),
                        onClick = { pickChoice(choice, onDismiss) }
                    )
                }
            }
        }
        return
    }

    EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
        choices.forEach { choice ->
            EmberrMobileMenuOption(
                label = choice.label,
                isSelected = choice.isSelected,
                icon = choiceIcon(choice),
                onClick = { pickChoice(choice, onDismiss) }
            )
        }
    }
}

/** The colored dot in front of a choice, or null when the choice has no color. */
private fun choiceIcon(choice: EditorChoice): (@Composable () -> Unit)? {
    val dotColor = choice.dotColor
    if (dotColor == null) return null
    return { ChoiceDot(dotColor) }
}

/** Applies the choice and closes the menu. */
private fun pickChoice(choice: EditorChoice, onDismiss: () -> Unit) {
    choice.onClick()
    onDismiss()
}
