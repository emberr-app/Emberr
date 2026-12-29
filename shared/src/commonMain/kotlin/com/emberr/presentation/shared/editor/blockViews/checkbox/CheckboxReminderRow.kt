// The row under a to-do: its date as text, or while it's being edited, the date button and priority flag.
package com.emberr.presentation.shared.editor.blockViews.checkbox

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.DEFAULT_ALL_DAY_REMINDER_HOUR
import com.emberr.domain.model.TaskPriority
import com.emberr.domain.model.lastDate
import com.emberr.domain.tasks.reminderDateOrDefault
import com.emberr.domain.tasks.reminderDateTime
import com.emberr.domain.tasks.reminderTimestampAt
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.domain.util.time.localDateTimeOf
import com.emberr.presentation.calendar.RepeatDesktopMenu
import com.emberr.presentation.calendar.RepeatOptionsMenu
import com.emberr.presentation.calendar.itemeditor.RowMenuMaxWidth
import com.emberr.presentation.calendar.itemeditor.formatRecurrenceSummary
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.reminders.DesktopTimePickerMenuWidth
import com.emberr.presentation.shared.components.reminders.MinimalDatePickerDialog
import com.emberr.presentation.shared.components.reminders.MinimalTimePickerDialog
import com.emberr.presentation.shared.components.reminders.ReminderMenuDesktopSubmenu
import com.emberr.presentation.shared.components.reminders.ReminderMenuExtraOption
import com.emberr.presentation.shared.components.reminders.ReminderPresetMenu
import com.emberr.presentation.shared.editor.EditorActions
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.ui.theme.markerColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_add
import emberr.shared.generated.resources.calendar_day
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.components_reminder_all_day
import emberr.shared.generated.resources.editor_date
import emberr.shared.generated.resources.editor_more_details
import emberr.shared.generated.resources.editor_priority
import emberr.shared.generated.resources.editor_reminder_all_day
import emberr.shared.generated.resources.editor_reminder_all_day_range
import emberr.shared.generated.resources.editor_reminder_date_and_time
import emberr.shared.generated.resources.editor_repeat
import emberr.shared.generated.resources.editor_time
import emberr.shared.generated.resources.flag
import emberr.shared.generated.resources.info
import emberr.shared.generated.resources.refresh_cw
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

private val ReminderRowButtonHeight = 27.dp
private val ReminderRowButtonCorner = 5.dp
private val ReminderRowButtonHorizontalPadding = 8.dp
private val ReminderRowButtonContentGap = 6.dp
private val ReminderRowButtonGap = 8.dp
private val ReminderRowIconSize = 15.dp
private val ReminderRowRepeatIconSize = 12.dp
private val ReminderRowButtonsTopPadding = 8.dp
private val ReminderRowBottomPadding = 4.dp
private val TaskDateTextTopPadding = 2.dp
private val TaskDateTextGap = 10.dp
private val RepeatSummaryIconGap = 4.dp
private const val FadedTextAlpha = 0.5f
private const val ReminderRowFadeInMillis = 220
private const val ReminderRowFadeOutMillis = 150
private const val ReminderRowResizeMillis = 220

/** Formats a day as a short month and day, such as "Dec 16". */
private fun shortDateLabel(date: LocalDate): String = formatDate(date, DateTextStyle.SHORT_MONTH_DAY)

/** Moves the reminder to the day of the new timestamp, keeping an all-day reminder's hour and minute. */
private fun CheckboxBlock.reminderTimestampOnNewDate(newTimestamp: Long): Long {
    val currentTime = reminderDateTime()
    if (allDay == null || currentTime == null) return newTimestamp
    val newDate = localDateTimeOf(newTimestamp).date
    return reminderTimestampAt(newDate, currentTime.hour, currentTime.minute)
}

/** Puts the reminder at the given time on its current day, or on the page's day when it has none. */
private fun CheckboxBlock.reminderTimestampAtTime(dailyPageDate: LocalDate?, hour: Int, minute: Int): Long =
    reminderTimestampAt(reminderDateOrDefault(dailyPageDate), hour, minute)

/** The reminder's day as text, such as "2026-12-16", for opening the right repeat of the task. */
private fun CheckboxBlock.reminderDayString(): String? {
    val reminderTime = reminderDateTime() ?: return null
    return reminderTime.date.toString()
}

/** True when the to-do is unfinished and the last day of its reminder has passed. */
private fun CheckboxBlock.isOverdue(): Boolean {
    if (isChecked) return false
    val reminderDate = reminderDateTime()?.date ?: return false
    val allDaySpan = allDay
    val lastReminderDate = if (allDaySpan == null) reminderDate else allDaySpan.lastDate(reminderDate)
    return lastReminderDate < Clock.System.todayIn(TimeZone.currentSystemDefault())
}

/** Turns the to-do's all-day reminder on at the usual all-day hour, or off so it keeps its time on the same day. */
private fun toggleAllDay(block: CheckboxBlock, actions: EditorActions) {
    if (block.allDay != null) {
        actions.onUpdateReminder(block.id, block.reminderTimestamp, null)
        return
    }
    val allDayTimestamp = block.reminderTimestampAtTime(actions.dailyPageDate, DEFAULT_ALL_DAY_REMINDER_HOUR, 0)
    actions.onUpdateReminder(block.id, allDayTimestamp, AllDaySpan())
}

/** Which of a to-do's menus and pickers are open. */
@Stable
internal class ReminderPickerState {
    var showPresetMenu by mutableStateOf(false)
    var showDatePicker by mutableStateOf(false)
    var showTimePicker by mutableStateOf(false)
    var isReminderPickerOpening by mutableStateOf(false)
    var showRepeatMenu by mutableStateOf(false)
    var showPriorityMenu by mutableStateOf(false)
}

/** The faded color for the date and repeat text under a to-do. */
@Composable
private fun fadedTextColor(): Color = MaterialTheme.colorScheme.onBackground.copy(alpha = FadedTextAlpha)

/** A small rounded button in the to-do row that opens a menu on tap, or on hold on phones. */
@Composable
private fun ReminderRowIconButton(
    menuAnchor: MobileMenuAnchor,
    label: String,
    icon: Painter,
    iconSize: Dp,
    isSet: Boolean,
    onOpenMenu: () -> Unit,
    setTint: Color = MaterialTheme.colorScheme.onBackground,
    content: @Composable RowScope.() -> Unit = {}
) {
    IconTooltip(text = label) {
        Row(
            modifier = Modifier
                .mobileMenuTrigger(menuAnchor)
                .then(if (isDesktopPlatform) Modifier else Modifier.opensMobileMenuOnHold(menuAnchor, onOpen = onOpenMenu))
                .clip(RoundedCornerShape(ReminderRowButtonCorner))
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onOpenMenu)
                .heightIn(min = ReminderRowButtonHeight)
                .padding(horizontal = ReminderRowButtonHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(ReminderRowButtonContentGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon, label,
                modifier = Modifier.size(iconSize),
                tint = if (isSet) setTint else MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

/** What the row under a to-do shows. */
private enum class ReminderRowContent { Buttons, DateText, Nothing }

/** Shows the to-do's date as text, or the date button and priority flag while the to-do is being edited, cross-fading between them. */
@Composable
internal fun CheckboxReminderRow(
    block: CheckboxBlock,
    actions: EditorActions,
    isActiveBlock: Boolean,
    pickerState: ReminderPickerState,
    afterKeyboardCloses: (action: () -> Unit) -> Unit
) {
    val hasReminder = block.reminderTimestamp != null
    val isPickerOpen = pickerState.showPresetMenu || pickerState.showDatePicker ||
        pickerState.showTimePicker || pickerState.isReminderPickerOpening || pickerState.showRepeatMenu || pickerState.showPriorityMenu
    val isBeingEdited = isActiveBlock || isPickerOpen
    val showsButtons = isBeingEdited && (!block.isShownFromAnotherNote || hasReminder)
    val showsPriorityMarks = actions.showsPriorityMarks && block.priority != TaskPriority.NONE
    val hasDateText = hasReminder || block.recurrenceRule != null || showsPriorityMarks
    val content = when {
        showsButtons -> ReminderRowContent.Buttons
        hasDateText -> ReminderRowContent.DateText
        else -> ReminderRowContent.Nothing
    }
    AnimatedContent(
        targetState = content,
        transitionSpec = { reminderRowTransition() },
        label = "reminderRowContent"
    ) { shownContent ->
        when (shownContent) {
            ReminderRowContent.Buttons -> TaskButtons(block, actions, pickerState, afterKeyboardCloses)
            ReminderRowContent.DateText -> TaskDateText(block, actions.dailyPageDate, showsPriorityMarks)
            ReminderRowContent.Nothing -> Box(modifier = Modifier)
        }
    }
}

/** A calm cross-fade between the row's contents while its height eases to the new size. */
private fun AnimatedContentTransitionScope<ReminderRowContent>.reminderRowTransition(): ContentTransform =
    fadeIn(tween(ReminderRowFadeInMillis)) togetherWith fadeOut(tween(ReminderRowFadeOutMillis)) using
        SizeTransform { _, _ -> tween(ReminderRowResizeMillis, easing = FastOutSlowInEasing) }

/** The date button and the priority flag, shown while the to-do is being edited. */
@Composable
private fun TaskButtons(
    block: CheckboxBlock,
    actions: EditorActions,
    pickerState: ReminderPickerState,
    afterKeyboardCloses: (action: () -> Unit) -> Unit
) {
    Row(
        modifier = Modifier.padding(top = ReminderRowButtonsTopPadding, bottom = ReminderRowBottomPadding),
        horizontalArrangement = Arrangement.spacedBy(ReminderRowButtonGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TaskDateButton(block, actions, pickerState, afterKeyboardCloses)
        if (!block.isShownFromAnotherNote && actions.canSetPriority) {
            TaskPriorityButton(block, actions, pickerState)
        }
    }
}

/** The date button, labelled with the reminder; it opens the date menu, or the task details for a to-do from another note. */
@Composable
private fun TaskDateButton(
    block: CheckboxBlock,
    actions: EditorActions,
    pickerState: ReminderPickerState,
    afterKeyboardCloses: (action: () -> Unit) -> Unit
) {
    val hasReminder = block.reminderTimestamp != null
    val openDetails = {
        afterKeyboardCloses { actions.onOpenTaskOptions(block.id, block.reminderDayString()) }
    }
    val openDateMenu = { pickerState.showPresetMenu = true }
    val dateMenuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.mobileMenuArea(dateMenuAnchor)) {
        ReminderRowIconButton(
            menuAnchor = dateMenuAnchor,
            label = stringResource(Res.string.editor_date),
            icon = painterResource(Res.drawable.calendar_add),
            iconSize = ReminderRowIconSize,
            isSet = hasReminder,
            onOpenMenu = if (block.isShownFromAnotherNote) openDetails else openDateMenu
        ) {
            TaskDateButtonLabel(block)
        }
        if (!block.isShownFromAnotherNote) {
            TaskDateMenus(block, actions, pickerState, dateMenuAnchor, openDetails)
        }
    }
}

/** The date menu, with Time and Repeat as submenus on desktop; on phones Repeat opens its menu in the same place. */
@Composable
private fun BoxScope.TaskDateMenus(
    block: CheckboxBlock,
    actions: EditorActions,
    pickerState: ReminderPickerState,
    dateMenuAnchor: MobileMenuAnchor,
    openDetails: () -> Unit
) {
    val hasReminder = block.reminderTimestamp != null
    val repeatRule = block.recurrenceRule
    val detailsOption = if (hasReminder) {
        ReminderMenuExtraOption(label = stringResource(Res.string.editor_more_details), icon = Res.drawable.info, onClick = openDetails)
    } else null
    val timeOption = ReminderMenuExtraOption(
        label = stringResource(Res.string.editor_time),
        icon = Res.drawable.clock_circle,
        value = reminderTimeText(block),
        desktopSubmenu = ReminderMenuDesktopSubmenu(widthEstimate = DesktopTimePickerMenuWidth) { isOpen, closeSubmenu, _ ->
            MinimalTimePickerDialog(
                expanded = isOpen,
                initialTimestamp = block.reminderTimestamp,
                onDismiss = closeSubmenu,
                onConfirm = { hour, minute ->
                    actions.onUpdateReminder(block.id, block.reminderTimestampAtTime(actions.dailyPageDate, hour, minute), null)
                }
            )
        },
        onClick = { pickerState.showTimePicker = true }
    )
    val allDayOption = ReminderMenuExtraOption(
        label = stringResource(Res.string.components_reminder_all_day),
        icon = Res.drawable.calendar_day,
        isSelected = block.allDay != null,
        onClick = { toggleAllDay(block, actions) }
    )
    val repeatAnchorDate = block.reminderDateOrDefault(actions.dailyPageDate)
    val repeatSummary = if (repeatRule == null) null else formatRecurrenceSummary(repeatRule, repeatAnchorDate)
    val repeatOption = ReminderMenuExtraOption(
        label = stringResource(Res.string.editor_repeat),
        icon = Res.drawable.refresh_cw,
        value = repeatSummary,
        hasDividerAbove = true,
        desktopSubmenu = ReminderMenuDesktopSubmenu(widthEstimate = RowMenuMaxWidth) { isOpen, closeSubmenu, closeAllMenus ->
            RepeatDesktopMenu(
                expanded = isOpen,
                initialRule = repeatRule,
                anchorDate = repeatAnchorDate,
                showsNever = repeatRule != null,
                onDismiss = closeSubmenu,
                onConfirm = { rule ->
                    actions.onUpdateRepeat(block.id, rule)
                    closeAllMenus()
                },
                onRuleChange = { rule -> actions.onUpdateRepeat(block.id, rule) }
            )
        },
        onClick = { pickerState.showRepeatMenu = true }
    )
    ReminderPresetMenu(
        anchor = dateMenuAnchor,
        expanded = pickerState.showPresetMenu,
        onDismiss = { pickerState.showPresetMenu = false },
        onPresetSelected = {
            actions.onUpdateReminder(block.id, block.reminderTimestampOnNewDate(it), block.allDay)
        },
        onCustomSelected = { pickerState.showDatePicker = true },
        customDateInitialTimestamp = block.reminderTimestamp,
        onCustomDateChosen = { timestamp ->
            actions.onUpdateReminder(block.id, block.reminderTimestampOnNewDate(timestamp), block.allDay)
        },
        onRemove = if (hasReminder) {
            { actions.onUpdateReminder(block.id, null, null) }
        } else null,
        detailsOption = detailsOption,
        extraOptions = if (actions.canSetRepeat) listOf(timeOption, allDayOption, repeatOption) else listOf(timeOption, allDayOption)
    )
    if (actions.canSetRepeat) {
        RepeatOptionsMenu(
            anchor = dateMenuAnchor,
            expanded = pickerState.showRepeatMenu,
            initialRule = repeatRule,
            anchorDate = repeatAnchorDate,
            onDismiss = { pickerState.showRepeatMenu = false },
            onConfirm = { rule ->
                actions.onUpdateRepeat(block.id, rule)
                pickerState.showRepeatMenu = false
            },
            onRuleChange = { rule -> actions.onUpdateRepeat(block.id, rule) },
            showsNever = repeatRule != null
        )
    }
}

/** The small faded repeat arrows shown next to a to-do's date. */
@Composable
private fun RepeatIcon() {
    Icon(
        painterResource(Res.drawable.refresh_cw), null,
        modifier = Modifier.size(ReminderRowRepeatIconSize),
        tint = fadedTextColor()
    )
}

/** The reminder text and repeat icon shown inside the date button after its calendar icon. */
@Composable
private fun RowScope.TaskDateButtonLabel(block: CheckboxBlock) {
    val reminderText = reminderText(block)
    if (reminderText != null) {
        Text(
            text = reminderText,
            style = MaterialTheme.typography.labelSmall,
            color = reminderTextColor(block),
            maxLines = 1
        )
    }
    if (block.recurrenceRule != null) {
        RepeatIcon()
    }
}

/** The priority flag button, with the priority's exclamation marks, and its menu. */
@Composable
private fun TaskPriorityButton(block: CheckboxBlock, actions: EditorActions, pickerState: ReminderPickerState) {
    val priorityMenuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.mobileMenuArea(priorityMenuAnchor)) {
        ReminderRowIconButton(
            menuAnchor = priorityMenuAnchor,
            label = stringResource(Res.string.editor_priority),
            icon = painterResource(Res.drawable.flag),
            iconSize = ReminderRowIconSize,
            isSet = block.priority != TaskPriority.NONE,
            onOpenMenu = { pickerState.showPriorityMenu = true },
            setTint = block.priority.markerColor() ?: MaterialTheme.colorScheme.onBackground
        ) {
            PriorityMarks(block.priority)
        }
        TaskPriorityMenu(
            anchor = priorityMenuAnchor,
            expanded = pickerState.showPriorityMenu,
            chosenPriority = block.priority,
            onDismiss = { pickerState.showPriorityMenu = false },
            onChoose = { priority -> actions.onUpdatePriority(block.id, priority) }
        )
    }
}

/** The to-do's reminder, repeat and optional priority marks as plain text, shown while it isn't being edited. */
@Composable
internal fun TaskDateText(block: CheckboxBlock, dailyPageDate: LocalDate?, showsPriorityMarks: Boolean) {
    Row(
        modifier = Modifier.padding(top = TaskDateTextTopPadding, bottom = ReminderRowBottomPadding),
        horizontalArrangement = Arrangement.spacedBy(TaskDateTextGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val reminderText = reminderText(block)
        if (reminderText != null) {
            Text(
                text = reminderText,
                style = MaterialTheme.typography.labelSmall,
                color = reminderTextColor(block)
            )
        }
        val repeatRule = block.recurrenceRule
        if (repeatRule != null) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(RepeatSummaryIconGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RepeatIcon()
                Text(
                    text = formatRecurrenceSummary(repeatRule, block.reminderDateOrDefault(dailyPageDate)),
                    style = MaterialTheme.typography.labelSmall,
                    color = fadedTextColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showsPriorityMarks) {
            PriorityMarks(block.priority)
        }
    }
}

/** The reminder as short text, such as "Dec 16, 9:00 AM" or "Dec 16, All day", or null when there is none. */
@Composable
private fun reminderText(block: CheckboxBlock): String? {
    val dateTime = block.reminderDateTime() ?: return null
    val day = shortDateLabel(dateTime.date)
    val allDay = block.allDay
    if (allDay == null) {
        val time = formatTimeOfDay(dateTime.hour, dateTime.minute, LocalUsesTwentyFourHourClock.current)
        return stringResource(Res.string.editor_reminder_date_and_time, day, time)
    }
    if (allDay.lengthInDays > 1) {
        val lastDay = shortDateLabel(allDay.lastDate(dateTime.date))
        return stringResource(Res.string.editor_reminder_all_day_range, day, lastDay)
    }
    return stringResource(Res.string.editor_reminder_all_day, day)
}

/** The reminder's time of day, shown beside Time in the date menu; null without a reminder or for an all-day one. */
@Composable
private fun reminderTimeText(block: CheckboxBlock): String? {
    if (block.allDay != null) return null
    val dateTime = block.reminderDateTime() ?: return null
    return formatTimeOfDay(dateTime.hour, dateTime.minute, LocalUsesTwentyFourHourClock.current)
}

/** Red when the to-do is overdue, otherwise faded. */
@Composable
private fun reminderTextColor(block: CheckboxBlock): Color {
    if (block.isOverdue()) return MaterialTheme.colorScheme.error
    return fadedTextColor()
}

/** The date and time pickers that the date menu opens on phones. */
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
            }
        )
    }
}
