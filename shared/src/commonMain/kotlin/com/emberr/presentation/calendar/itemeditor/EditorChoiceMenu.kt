// The menu of choices that opens under a chip of the event and to-do sheet.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.reminders.DesktopTimePickerMenuWidth
import com.emberr.presentation.shared.components.reminders.MinimalTimePickerDialog

private val PillMenuGap = 6.dp
internal val PillMenuMinWidth = 160.dp
internal val PillMenuMaxWidth = 280.dp

/** Places a menu just below the pill or chip it belongs to. */
@Composable
internal fun BoxScope.BelowPill(menu: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .offset(y = PillMenuGap)
            .size(0.dp)
    ) {
        menu()
    }
}

/** One choice in the menu under a chip. */
internal class EditorChoice(
    val label: String,
    val onClick: () -> Unit,
    val isSelected: Boolean = false,
    val dotColor: Color? = null
)

/** The last row of a chip's menu, which opens a time picker. */
internal class EditorCustomTimeChoice(
    val label: String,
    val initialTimestamp: Long,
    val onTimeChosen: (hour: Int, minute: Int) -> Unit
)

/** A list of choices under a chip, shown as a desktop menu or a phone menu. */
@Composable
internal fun BoxScope.EditorChoiceMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    choices: List<EditorChoice>,
    onDismiss: () -> Unit,
    customTime: EditorCustomTimeChoice? = null
) {
    if (isDesktopPlatform) {
        if (expanded) BelowPill {
            EmberrDesktopMenu(
                expanded = true,
                onDismissRequest = onDismiss,
                modifier = Modifier.widthIn(min = PillMenuMinWidth, max = PillMenuMaxWidth)
            ) {
                choices.forEach { choice ->
                    EmberrDesktopMenuOption(
                        label = choice.label,
                        isSelected = choice.isSelected,
                        icon = if (choice.dotColor != null) { { ChoiceDot(choice.dotColor) } } else null,
                        onClick = {
                            choice.onClick()
                            onDismiss()
                        }
                    )
                }
                if (customTime != null) {
                    EmberrDesktopMenuDivider()
                    EmberrDesktopSubmenu(
                        menuWidthEstimate = DesktopTimePickerMenuWidth,
                        anchor = { openPicker, _ ->
                            EmberrDesktopMenuOption(label = customTime.label, onClick = openPicker)
                        }
                    ) { isPickerOpen, closePicker ->
                        MinimalTimePickerDialog(
                            expanded = isPickerOpen,
                            initialTimestamp = customTime.initialTimestamp,
                            onDismiss = closePicker,
                            onConfirm = { hour, minute -> customTime.onTimeChosen(hour, minute) }
                        )
                    }
                }
            }
        }
        return
    }

    var showsCustomTimePicker by remember { mutableStateOf(false) }

    EmberrMobileMenu(anchor = anchor, expanded = expanded && !showsCustomTimePicker, onDismissRequest = onDismiss) {
        choices.forEach { choice ->
            EmberrMobileMenuOption(
                label = choice.label,
                isSelected = choice.isSelected,
                icon = if (choice.dotColor != null) { { ChoiceDot(choice.dotColor) } } else null,
                onClick = {
                    choice.onClick()
                    onDismiss()
                }
            )
        }
        if (customTime != null) {
            EmberrMobileMenuDivider()
            EmberrMobileMenuOption(label = customTime.label, onClick = { showsCustomTimePicker = true })
        }
    }

    if (customTime != null && expanded && showsCustomTimePicker) {
        MinimalTimePickerDialog(
            initialTimestamp = customTime.initialTimestamp,
            onDismiss = {
                showsCustomTimePicker = false
                onDismiss()
            },
            onConfirm = { hour, minute -> customTime.onTimeChosen(hour, minute) }
        )
    }
}
