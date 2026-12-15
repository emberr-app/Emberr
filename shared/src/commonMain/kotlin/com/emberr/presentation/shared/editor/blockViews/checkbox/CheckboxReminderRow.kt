package com.emberr.presentation.shared.editor.blockViews.checkbox

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.DEFAULT_ALL_DAY_REMINDER_HOUR
import com.emberr.domain.model.lastDate
import com.emberr.domain.tasks.reminderDateOrDefault
import com.emberr.domain.tasks.reminderTimestampAt
import com.emberr.presentation.calendar.RepeatOptionsMenu
import com.emberr.presentation.calendar.formatRecurrenceSummary
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.reminders.MinimalDatePickerDialog
import com.emberr.presentation.shared.components.reminders.MinimalTimePickerDialog
import com.emberr.presentation.shared.components.reminders.ReminderPresetMenu
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.reminders.TimePresetMenu
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_add
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.refresh_cw
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.painterResource
import kotlin.time.Clock
import kotlin.time.Instant
import com.emberr.presentation.shared.editor.EditorActions
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Stable
import emberr.shared.generated.resources.editor_reminder_all_day
import emberr.shared.generated.resources.editor_reminder_all_day_range
import emberr.shared.generated.resources.editor_reminder_date_and_time
import org.jetbrains.compose.resources.stringResource
import emberr.shared.generated.resources.editor_date
import emberr.shared.generated.resources.editor_task_options
import emberr.shared.generated.resources.editor_more_details
import emberr.shared.generated.resources.editor_time
import emberr.shared.generated.resources.editor_repeat
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.DateTextStyle

private fun shortDateLabel(date: LocalDate): String = formatDate(date, DateTextStyle.SHORT_MONTH_DAY)

private fun CheckboxBlock.reminderTimestampOnNewDate(newTimestamp: Long): Long {
    val currentTimestamp = reminderTimestamp
    if (allDay == null || currentTimestamp == null) return newTimestamp
    val timeZone = TimeZone.currentSystemDefault()
    val currentTime = Instant.fromEpochMilliseconds(currentTimestamp).toLocalDateTime(timeZone)
    val newDate = Instant.fromEpochMilliseconds(newTimestamp).toLocalDateTime(timeZone).date
    return reminderTimestampAt(newDate, currentTime.hour, currentTime.minute)
}

private fun CheckboxBlock.reminderTimestampAtTime(dailyPageDate: LocalDate?, hour: Int, minute: Int): Long =
    reminderTimestampAt(reminderDateOrDefault(dailyPageDate), hour, minute)

@Stable
internal class ReminderPickerState {
    var showPresetMenu by mutableStateOf(false)
    var showTimePresetMenu by mutableStateOf(false)
    var showDatePicker by mutableStateOf(false)
    var showTimePicker by mutableStateOf(false)
    var isReminderPickerOpening by mutableStateOf(false)
    var showRepeatMenu by mutableStateOf(false)
}

@Composable
private fun ReminderRowIconButton(
    menuAnchor: MobileMenuAnchor,
    label: String,
    icon: Painter,
    iconSize: Dp,
    isSet: Boolean,
    onOpenMenu: () -> Unit
) {
    IconTooltip(text = label) {
        Row(
            modifier = Modifier
                .mobileMenuTrigger(menuAnchor)
                .then(if (isDesktopPlatform) Modifier else Modifier.opensMobileMenuOnHold(menuAnchor, onOpen = onOpenMenu))
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onOpenMenu)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon, label,
                modifier = Modifier.size(iconSize),
                tint = if (isSet) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun ColumnScope.CheckboxReminderRow(
    block: CheckboxBlock,
    actions: EditorActions,
    isActiveBlock: Boolean,
    pickerState: ReminderPickerState,
    afterKeyboardCloses: (action: () -> Unit) -> Unit
) {
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val hasReminder = block.reminderTimestamp != null
    val isPickerOpen = pickerState.showPresetMenu || pickerState.showTimePresetMenu || pickerState.showDatePicker ||
        pickerState.showTimePicker || pickerState.isReminderPickerOpening || pickerState.showRepeatMenu
    AnimatedVisibility(
        visible = isActiveBlock || hasReminder || isPickerOpen,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Row(
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasReminder) {
                IconTooltip(text = stringResource(Res.string.editor_more_details)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.surface)
                        .clickable {
                            val occurrenceDate = block.reminderTimestamp.let {
                                Instant.fromEpochMilliseconds(it)
                                    .toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
                            }
                            afterKeyboardCloses {
                                actions.onOpenTaskOptions(block.id, occurrenceDate)
                            }
                        }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Default.MoreVert, stringResource(Res.string.editor_task_options),
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
            if (!block.isShownFromAnotherNote) {
                val dateMenuAnchor = rememberMobileMenuAnchor()
                Box(modifier = Modifier.mobileMenuArea(dateMenuAnchor)) {
                    ReminderRowIconButton(
                        menuAnchor = dateMenuAnchor,
                        label = stringResource(Res.string.editor_date),
                        icon = painterResource(Res.drawable.calendar_add),
                        iconSize = 15.dp,
                        isSet = hasReminder,
                        onOpenMenu = { pickerState.showPresetMenu = true }
                    )
                    ReminderPresetMenu(
                        anchor = dateMenuAnchor,
                        expanded = pickerState.showPresetMenu,
                        onDismiss = { pickerState.showPresetMenu = false },
                        onPresetSelected = {
                            actions.onUpdateReminder(
                                block.id,
                                block.reminderTimestampOnNewDate(it),
                                block.allDay
                            )
                        },
                        onCustomSelected = { pickerState.showDatePicker = true },
                        customDateInitialTimestamp = block.reminderTimestamp,
                        onCustomDateChosen = { timestamp ->
                            actions.onUpdateReminder(block.id, block.reminderTimestampOnNewDate(timestamp), block.allDay)
                        },
                        onRemove = if (hasReminder) {
                            { actions.onUpdateReminder(block.id, null, null) }
                        } else null
                    )
                }
                val timeMenuAnchor = rememberMobileMenuAnchor()
                Box(modifier = Modifier.mobileMenuArea(timeMenuAnchor)) {
                    ReminderRowIconButton(
                        menuAnchor = timeMenuAnchor,
                        label = stringResource(Res.string.editor_time),
                        icon = painterResource(Res.drawable.clock_circle),
                        iconSize = 16.dp,
                        isSet = hasReminder,
                        onOpenMenu = { pickerState.showTimePresetMenu = true }
                    )
                    TimePresetMenu(
                        anchor = timeMenuAnchor,
                        expanded = pickerState.showTimePresetMenu,
                        onDismiss = { pickerState.showTimePresetMenu = false },
                        onPresetSelected = {
                            actions.onUpdateReminder(
                                block.id,
                                it,
                                null
                            )
                        },
                        onCustomSelected = { pickerState.showTimePicker = true },
                        customTimeInitialTimestamp = block.reminderTimestamp,
                        onCustomTimeChosen = { hour, minute ->
                            actions.onUpdateReminder(block.id, block.reminderTimestampAtTime(actions.dailyPageDate, hour, minute), null)
                        },
                        isAllDay = block.allDay != null,
                        showsTimesFromNow = block.recurrenceRule == null,
                        onAllDaySelected = {
                            if (block.allDay == null) {
                                actions.onUpdateReminder(
                                    block.id,
                                    block.reminderTimestampAtTime(actions.dailyPageDate, DEFAULT_ALL_DAY_REMINDER_HOUR, 0),
                                    AllDaySpan()
                                )
                            }
                        }
                    )
                }
                if (actions.canSetRepeat) {
                    val repeatMenuAnchor = rememberMobileMenuAnchor()
                    Box(modifier = Modifier.mobileMenuArea(repeatMenuAnchor)) {
                        ReminderRowIconButton(
                            menuAnchor = repeatMenuAnchor,
                            label = stringResource(Res.string.editor_repeat),
                            icon = painterResource(Res.drawable.refresh_cw),
                            iconSize = 15.dp,
                            isSet = block.recurrenceRule != null,
                            onOpenMenu = { pickerState.showRepeatMenu = true }
                        )
                        RepeatOptionsMenu(
                            anchor = repeatMenuAnchor,
                            expanded = pickerState.showRepeatMenu,
                            initialRule = block.recurrenceRule,
                            anchorDate = block.reminderDateOrDefault(actions.dailyPageDate),
                            onDismiss = { pickerState.showRepeatMenu = false },
                            onConfirm = { rule ->
                                actions.onUpdateRepeat(block.id, rule)
                                pickerState.showRepeatMenu = false
                            },
                            showsNever = block.recurrenceRule != null
                        )
                    }
                }
            }
            if (hasReminder) {
                val dt = remember(block.reminderTimestamp) {
                    Instant.fromEpochMilliseconds(block.reminderTimestamp).toLocalDateTime(TimeZone.currentSystemDefault())
                }
                val allDay = block.allDay
                val timeText = when {
                    allDay == null -> stringResource(Res.string.editor_reminder_date_and_time, shortDateLabel(dt.date), formatTimeOfDay(dt.hour, dt.minute, usesTwentyFourHourClock))
                    allDay.lengthInDays > 1 -> stringResource(Res.string.editor_reminder_all_day_range, shortDateLabel(dt.date), shortDateLabel(allDay.lastDate(dt.date)))
                    else -> stringResource(Res.string.editor_reminder_all_day, shortDateLabel(dt.date))
                }
                val timeZone = TimeZone.currentSystemDefault()
                val reminderDate = Instant.fromEpochMilliseconds(block.reminderTimestamp)
                    .toLocalDateTime(timeZone).date
                val lastReminderDate = block.allDay?.lastDate(reminderDate) ?: reminderDate
                val isOverdue = !block.isChecked && lastReminderDate < Clock.System.todayIn(timeZone)
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOverdue) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
            }
            val repeatRule = block.recurrenceRule
            if (block.isShownFromAnotherNote && repeatRule != null) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painterResource(Res.drawable.refresh_cw), null,
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )
                    Text(
                        text = formatRecurrenceSummary(repeatRule, block.reminderDateOrDefault(null)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun CheckboxReminderPickerDialogs(block: CheckboxBlock, actions: EditorActions, pickerState: ReminderPickerState) {
    if (pickerState.showDatePicker) {
        MinimalDatePickerDialog(
            initialTimestamp = block.reminderTimestamp,
            onDismiss = { pickerState.showDatePicker = false },
            onConfirm = { timestamp ->
                actions.onUpdateReminder(block.id, block.reminderTimestampOnNewDate(timestamp), block.allDay)
                pickerState.showDatePicker = false
            }
        )
    }
    if (pickerState.showTimePicker) {
        MinimalTimePickerDialog(
            initialTimestamp = block.reminderTimestamp,
            onDismiss = { pickerState.showTimePicker = false },
            onConfirm = { hour, minute ->
                actions.onUpdateReminder(block.id, block.reminderTimestampAtTime(actions.dailyPageDate, hour, minute), null)
                pickerState.showTimePicker = false
            }
        )
    }
}
