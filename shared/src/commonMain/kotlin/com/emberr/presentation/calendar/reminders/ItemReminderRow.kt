// The reminder rows of the event and to-do sheet: one that opens the reminder menu and one that only shows the reminders.
package com.emberr.presentation.calendar.reminders

import androidx.compose.runtime.Composable
import com.emberr.presentation.calendar.itemeditor.ItemEditorState
import com.emberr.presentation.calendar.itemeditor.ItemMenuRow
import com.emberr.presentation.calendar.itemeditor.ItemRowIcon
import com.emberr.presentation.calendar.itemeditor.ItemValueRow
import com.emberr.presentation.calendar.itemeditor.shownReminderMinutesBefore
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.bell
import emberr.shared.generated.resources.bell_off2
import emberr.shared.generated.resources.calendar_reminder
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** The row that shows the item's reminders and opens a menu to tick several of them. */
@Composable
internal fun ItemReminderChoiceRow(
    state: ItemEditorState,
    onRemindersChange: (minutesBefore: List<Int>) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit
) {
    ItemMenuRow(
        iconDescription = stringResource(Res.string.calendar_reminder),
        value = reminderRowLabel(state),
        isSet = state.shownReminderMinutesBefore().isNotEmpty(),
        leading = { ItemRowIcon(reminderIcon(state)) }
    ) { anchor, isOpen, closeMenu ->
        ItemReminderMenu(
            anchor = anchor,
            expanded = isOpen,
            state = state,
            onRemindersChange = onRemindersChange,
            onTimeChange = onTimeChange,
            onDismiss = closeMenu
        )
    }
}

/** The row that lists every reminder while the item is only being viewed. */
@Composable
internal fun ItemReminderListRow(state: ItemEditorState) {
    ItemValueRow(
        iconDescription = stringResource(Res.string.calendar_reminder),
        value = reminderListLabel(state),
        leading = { ItemRowIcon(reminderIcon(state)) }
    )
}

/** A bell, crossed out when the item has no reminder. */
private fun reminderIcon(state: ItemEditorState): DrawableResource =
    if (state.shownReminderMinutesBefore().isEmpty()) Res.drawable.bell_off2 else Res.drawable.bell
