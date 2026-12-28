// The menu under the reminder row, where several reminders can be ticked while it stays open.
package com.emberr.presentation.calendar.reminders

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.MINUTES_BEFORE_WHEN_IT_STARTS
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.MINUTES_PER_DAY
import com.emberr.domain.util.time.MINUTES_PER_HOUR
import com.emberr.domain.util.time.MINUTES_PER_WEEK
import com.emberr.presentation.calendar.itemeditor.BelowRowValue
import com.emberr.presentation.calendar.itemeditor.ItemEditorState
import com.emberr.presentation.calendar.itemeditor.RowMenuMaxWidth
import com.emberr.presentation.calendar.itemeditor.RowMenuMinWidth
import com.emberr.presentation.calendar.itemeditor.shownReminderMinutesBefore
import com.emberr.presentation.calendar.itemeditor.toEpochMillis
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMobileSubmenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.desktopMenuTextPadding
import com.emberr.presentation.shared.components.reminders.DesktopTimePickerMenuWidth
import com.emberr.presentation.shared.components.reminders.MinimalTimePickerDialog
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_no_reminder
import emberr.shared.generated.resources.calendar_pick_a_time
import emberr.shared.generated.resources.calendar_reminder_custom
import emberr.shared.generated.resources.calendar_reminder_limit
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val MAX_REMINDERS_PER_ITEM = 5
private const val DISABLED_OPTION_ALPHA = 0.38f
private val CustomReminderMenuWidth = 240.dp
private val MobileHintHorizontalPadding = 14.dp
private val MobileHintVerticalPadding = 6.dp

private val TimedPresetMinutesBefore = listOf(MINUTES_BEFORE_WHEN_IT_STARTS, 10, 30, MINUTES_PER_HOUR, MINUTES_PER_DAY)
private val AllDayPresetMinutesBefore = listOf(MINUTES_BEFORE_WHEN_IT_STARTS, MINUTES_PER_DAY, 2 * MINUTES_PER_DAY, MINUTES_PER_WEEK)

/** The reminder menu as a desktop menu or a phone menu, where a custom reminder stays listed after it is unticked, until all-day switches. */
@Composable
internal fun BoxScope.ItemReminderMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    state: ItemEditorState,
    onRemindersChange: (minutesBefore: List<Int>) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var addedMinutesBefore by remember(state.allDay != null) { mutableStateOf(emptySet<Int>()) }

    /** Adds and ticks a reminder from the custom part of the menu. */
    fun addCustomReminder(minutesBefore: Int) {
        addedMinutesBefore = addedMinutesBefore + minutesBefore
        onRemindersChange(state.shownReminderMinutesBefore() + minutesBefore)
    }

    /** Sets the time all-day reminders ring at, turning on the one on the day when there was none. */
    fun changeReminderTime(hour: Int, minute: Int) {
        onTimeChange(hour, minute)
        if (state.shownReminderMinutesBefore().isEmpty()) onRemindersChange(listOf(MINUTES_BEFORE_WHEN_IT_STARTS))
    }

    if (isDesktopPlatform) {
        DesktopReminderMenu(
            expanded = expanded,
            state = state,
            addedMinutesBefore = addedMinutesBefore,
            onRemindersChange = onRemindersChange,
            onTimeChosen = { hour, minute -> changeReminderTime(hour, minute) },
            onAddCustom = { minutesBefore -> addCustomReminder(minutesBefore) },
            onDismiss = onDismiss
        )
    } else {
        MobileReminderMenu(
            anchor = anchor,
            expanded = expanded,
            state = state,
            addedMinutesBefore = addedMinutesBefore,
            onRemindersChange = onRemindersChange,
            onTimeChosen = { hour, minute -> changeReminderTime(hour, minute) },
            onAddCustom = { minutesBefore -> addCustomReminder(minutesBefore) },
            onDismiss = onDismiss
        )
    }
}

/** The desktop reminder menu, with the time picker and the custom form in submenus beside it. */
@Composable
private fun BoxScope.DesktopReminderMenu(
    expanded: Boolean,
    state: ItemEditorState,
    addedMinutesBefore: Set<Int>,
    onRemindersChange: (minutesBefore: List<Int>) -> Unit,
    onTimeChosen: (hour: Int, minute: Int) -> Unit,
    onAddCustom: (minutesBefore: Int) -> Unit,
    onDismiss: () -> Unit
) {
    if (!expanded) return
    BelowRowValue {
        EmberrDesktopMenu(
            expanded = true,
            onDismissRequest = onDismiss,
            modifier = Modifier.widthIn(min = RowMenuMinWidth, max = RowMenuMaxWidth)
        ) {
            ReminderMenuContent(
                pickedMinutesBefore = state.shownReminderMinutesBefore(),
                allDay = state.allDay,
                addedMinutesBefore = addedMinutesBefore,
                onRemindersChange = onRemindersChange,
                onAddCustom = onAddCustom
            ) {
                if (state.allDay != null) DesktopReminderTimeRow(state, onTimeChosen)
            }
        }
    }
}

/** The phone reminder menu, which opens the custom form in a submenu and hides while the time picker is open. */
@Composable
private fun MobileReminderMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    state: ItemEditorState,
    addedMinutesBefore: Set<Int>,
    onRemindersChange: (minutesBefore: List<Int>) -> Unit,
    onTimeChosen: (hour: Int, minute: Int) -> Unit,
    onAddCustom: (minutesBefore: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var showsTimePicker by remember(expanded) { mutableStateOf(false) }

    EmberrMobileMenu(anchor = anchor, expanded = expanded && !showsTimePicker, onDismissRequest = onDismiss) {
        ReminderMenuContent(
            pickedMinutesBefore = state.shownReminderMinutesBefore(),
            allDay = state.allDay,
            addedMinutesBefore = addedMinutesBefore,
            onRemindersChange = onRemindersChange,
            onAddCustom = onAddCustom
        ) {
            if (state.allDay != null) {
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.calendar_pick_a_time),
                    trailing = { ReminderTimeText(state) },
                    onClick = { showsTimePicker = true }
                )
            }
        }
    }

    if (expanded && showsTimePicker) {
        MinimalTimePickerDialog(
            initialTimestamp = state.toEpochMillis(),
            onDismiss = { showsTimePicker = false },
            onConfirm = onTimeChosen
        )
    }
}

/** Everything inside a reminder menu on either platform: the reminders to tick, an optional time row, and the custom row. */
@Composable
internal fun ReminderMenuContent(
    pickedMinutesBefore: List<Int>,
    allDay: AllDaySpan?,
    addedMinutesBefore: Set<Int>,
    onRemindersChange: (minutesBefore: List<Int>) -> Unit,
    onAddCustom: (minutesBefore: Int) -> Unit,
    timeRow: @Composable () -> Unit = {}
) {
    ReminderChoices(pickedMinutesBefore, allDay, addedMinutesBefore, onRemindersChange)
    if (isDesktopPlatform) EmberrDesktopMenuDivider() else EmberrMobileMenuDivider()
    timeRow()
    when {
        !canAddReminder(pickedMinutesBefore) -> ReminderLimitHint()
        isDesktopPlatform -> DesktopCustomReminderRow(allDay, onAddCustom)
        else -> MobileCustomReminderRow(allDay, onAddCustom)
    }
}

/** "No reminder" and every reminder that can be ticked, earliest ring last. */
@Composable
private fun ReminderChoices(
    pickedMinutesBefore: List<Int>,
    allDay: AllDaySpan?,
    addedMinutesBefore: Set<Int>,
    onRemindersChange: (minutesBefore: List<Int>) -> Unit
) {
    val presets = if (allDay == null) TimedPresetMinutesBefore else AllDayPresetMinutesBefore

    ReminderMenuOption(
        label = stringResource(Res.string.calendar_no_reminder),
        isSelected = pickedMinutesBefore.isEmpty(),
        onClick = { onRemindersChange(emptyList()) }
    )
    (presets + pickedMinutesBefore + addedMinutesBefore).distinct().sorted().forEach { minutesBefore ->
        val isPicked = minutesBefore in pickedMinutesBefore
        ReminderMenuOption(
            label = reminderLabel(minutesBefore, allDay),
            isSelected = isPicked,
            isEnabled = isPicked || canAddReminder(pickedMinutesBefore),
            onClick = {
                onRemindersChange(if (isPicked) pickedMinutesBefore - minutesBefore else pickedMinutesBefore + minutesBefore)
            }
        )
    }
}

/** One row of the reminder menu in the shape of the current platform, faded when it can't be ticked. */
@Composable
internal fun ReminderMenuOption(label: String, onClick: () -> Unit, isSelected: Boolean = false, isEnabled: Boolean = true) {
    if (isDesktopPlatform) {
        EmberrDesktopMenuOption(
            label = label,
            isSelected = isSelected,
            modifier = Modifier.alpha(if (isEnabled) 1f else DISABLED_OPTION_ALPHA),
            onClick = { if (isEnabled) onClick() }
        )
    } else {
        EmberrMobileMenuOption(label = label, isSelected = isSelected, enabled = isEnabled, onClick = onClick)
    }
}

/** The desktop row that shows when all-day reminders ring and opens a time picker beside the menu. */
@Composable
private fun DesktopReminderTimeRow(state: ItemEditorState, onTimeChosen: (hour: Int, minute: Int) -> Unit) {
    EmberrDesktopSubmenu(
        menuWidthEstimate = DesktopTimePickerMenuWidth,
        anchor = { openPicker, _ ->
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.calendar_pick_a_time),
                trailing = { ReminderTimeText(state) },
                onClick = openPicker
            )
        }
    ) { isPickerOpen, closePicker ->
        MinimalTimePickerDialog(
            expanded = isPickerOpen,
            initialTimestamp = state.toEpochMillis(),
            onDismiss = closePicker,
            onConfirm = onTimeChosen
        )
    }
}

/** The desktop row that opens the custom reminder form beside the menu. */
@Composable
private fun DesktopCustomReminderRow(allDay: AllDaySpan?, onAdd: (minutesBefore: Int) -> Unit) {
    EmberrDesktopSubmenu(
        menuWidthEstimate = CustomReminderMenuWidth,
        anchor = { openCustom, _ ->
            EmberrDesktopMenuOption(label = stringResource(Res.string.calendar_reminder_custom), onClick = openCustom)
        }
    ) { isCustomOpen, closeCustom ->
        EmberrDesktopMenu(
            expanded = isCustomOpen,
            onDismissRequest = closeCustom,
            modifier = Modifier.widthIn(min = RowMenuMinWidth, max = CustomReminderMenuWidth)
        ) {
            CustomReminderForm(
                allDay = allDay,
                onAdd = { minutesBefore ->
                    onAdd(minutesBefore)
                    closeCustom()
                }
            )
        }
    }
}

/** The phone row that opens the custom reminder form in a submenu over the menu. */
@Composable
private fun MobileCustomReminderRow(allDay: AllDaySpan?, onAdd: (minutesBefore: Int) -> Unit) {
    var isCustomOpen by remember { mutableStateOf(false) }

    EmberrMobileSubmenuOption(
        label = stringResource(Res.string.calendar_reminder_custom),
        isOpen = isCustomOpen,
        onOpen = { isCustomOpen = true },
        onClose = { isCustomOpen = false }
    ) {
        CustomReminderForm(
            allDay = allDay,
            onAdd = { minutesBefore ->
                onAdd(minutesBefore)
                isCustomOpen = false
            }
        )
    }
}

/** The faded time at the end of the "Pick a time" row. */
@Composable
private fun ReminderTimeText(state: ItemEditorState) {
    Text(
        text = reminderTimeOfDay(state),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    )
}

/** The faded line that takes the place of the custom row once no more reminders fit. */
@Composable
private fun ReminderLimitHint() {
    Text(
        text = pluralStringResource(Res.plurals.calendar_reminder_limit, MAX_REMINDERS_PER_ITEM, MAX_REMINDERS_PER_ITEM),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = if (isDesktopPlatform) {
            Modifier.desktopMenuTextPadding()
        } else {
            Modifier.padding(horizontal = MobileHintHorizontalPadding, vertical = MobileHintVerticalPadding)
        }
    )
}

/** True while there are fewer reminders than the most an item can have. */
private fun canAddReminder(pickedMinutesBefore: List<Int>): Boolean = pickedMinutesBefore.size < MAX_REMINDERS_PER_ITEM
