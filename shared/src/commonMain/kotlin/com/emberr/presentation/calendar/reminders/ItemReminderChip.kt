// The reminder chips of the event and to-do sheet: one that opens the reminder menu and one that only shows the reminders.
package com.emberr.presentation.calendar.reminders

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.calendar.ItemEditorState
import com.emberr.presentation.calendar.itemeditor.ItemEditorChip
import com.emberr.presentation.calendar.shownReminderMinutesBefore
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.bell
import emberr.shared.generated.resources.bell_off2
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private const val MAX_LINES_WHEN_LISTING_REMINDERS = 3

/** The chip that shows the item's reminders and opens a menu to tick several of them. */
@Composable
internal fun ItemReminderChip(
    state: ItemEditorState,
    onRemindersChange: (minutesBefore: List<Int>) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.mobileMenuArea(menuAnchor)) {
        ItemEditorChip(
            label = reminderChipLabel(state),
            icon = painterResource(reminderIcon(state)),
            modifier = Modifier
                .mobileMenuTrigger(menuAnchor)
                .then(if (isDesktopPlatform) Modifier else Modifier.opensMobileMenuOnHold(menuAnchor) { showMenu = true }),
            onClick = { showMenu = true }
        )
        ItemReminderMenu(
            anchor = menuAnchor,
            expanded = showMenu,
            state = state,
            onRemindersChange = onRemindersChange,
            onTimeChange = onTimeChange,
            onDismiss = { showMenu = false }
        )
    }
}

/** The chip that lists every reminder while the item is only being viewed. */
@Composable
internal fun ItemReminderListChip(state: ItemEditorState) {
    ItemEditorChip(
        label = reminderListLabel(state),
        icon = painterResource(reminderIcon(state)),
        opensMenu = false,
        labelMaxLines = MAX_LINES_WHEN_LISTING_REMINDERS,
        onClick = null
    )
}

/** A bell, crossed out when the item has no reminder. */
private fun reminderIcon(state: ItemEditorState): DrawableResource =
    if (state.shownReminderMinutesBefore().isEmpty()) Res.drawable.bell_off2 else Res.drawable.bell
