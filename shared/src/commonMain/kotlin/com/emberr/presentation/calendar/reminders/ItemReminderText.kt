// The words that describe an item's reminders in the event and to-do sheet.
package com.emberr.presentation.calendar.reminders

import androidx.compose.runtime.Composable
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.MINUTES_BEFORE_WHEN_IT_STARTS
import com.emberr.domain.util.time.MINUTES_PER_DAY
import com.emberr.domain.util.time.MINUTES_PER_HOUR
import com.emberr.domain.util.time.MINUTES_PER_WEEK
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.presentation.calendar.itemeditor.ItemEditorState
import com.emberr.presentation.calendar.itemeditor.shownReminderMinutesBefore
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_no_reminder
import emberr.shared.generated.resources.calendar_reminder_at_start
import emberr.shared.generated.resources.calendar_reminder_count
import emberr.shared.generated.resources.calendar_reminder_days_before
import emberr.shared.generated.resources.calendar_reminder_hours_before
import emberr.shared.generated.resources.calendar_reminder_minutes_before
import emberr.shared.generated.resources.calendar_reminder_on_each_day
import emberr.shared.generated.resources.calendar_reminder_on_this_day
import emberr.shared.generated.resources.calendar_reminder_weeks_before
import emberr.shared.generated.resources.editor_reminder_date_and_time
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The reminder this many units ahead in words, always in that unit. */
@Composable
internal fun reminderUnitLabel(amount: Int, minutesPerUnit: Int): String {
    val phrase = when (minutesPerUnit) {
        MINUTES_PER_WEEK -> Res.plurals.calendar_reminder_weeks_before
        MINUTES_PER_DAY -> Res.plurals.calendar_reminder_days_before
        MINUTES_PER_HOUR -> Res.plurals.calendar_reminder_hours_before
        else -> Res.plurals.calendar_reminder_minutes_before
    }
    return pluralStringResource(phrase, amount, amount)
}

/** One reminder in words, like "At the time", "10 min before" or "1 day before", using the largest unit that fits exactly. */
@Composable
internal fun reminderLabel(minutesBefore: Int, allDay: AllDaySpan?): String = when {
    minutesBefore == MINUTES_BEFORE_WHEN_IT_STARTS && allDay == null -> stringResource(Res.string.calendar_reminder_at_start)
    minutesBefore == MINUTES_BEFORE_WHEN_IT_STARTS && allDay != null && allDay.lengthInDays > 1 -> stringResource(Res.string.calendar_reminder_on_each_day)
    minutesBefore == MINUTES_BEFORE_WHEN_IT_STARTS -> stringResource(Res.string.calendar_reminder_on_this_day)
    minutesBefore % MINUTES_PER_WEEK == 0 -> reminderUnitLabel(minutesBefore / MINUTES_PER_WEEK, MINUTES_PER_WEEK)
    minutesBefore % MINUTES_PER_DAY == 0 -> reminderUnitLabel(minutesBefore / MINUTES_PER_DAY, MINUTES_PER_DAY)
    minutesBefore % MINUTES_PER_HOUR == 0 -> reminderUnitLabel(minutesBefore / MINUTES_PER_HOUR, MINUTES_PER_HOUR)
    else -> reminderUnitLabel(minutesBefore, minutesPerUnit = 1)
}

/** The editor row's text: the reminder itself when there is one, else how many there are. */
@Composable
internal fun reminderRowLabel(state: ItemEditorState): String {
    val minutesBefore = state.shownReminderMinutesBefore()
    val label = remindersLabel(minutesBefore, state.allDay)
    return if (minutesBefore.size == 1) withAllDayReminderTime(label, state) else label
}

/** A list of reminders in a few words: "No reminder", the only reminder, or how many there are. */
@Composable
internal fun remindersLabel(minutesBefore: List<Int>, allDay: AllDaySpan?): String = when (minutesBefore.size) {
    0 -> stringResource(Res.string.calendar_no_reminder)
    1 -> reminderLabel(minutesBefore.single(), allDay)
    else -> pluralStringResource(Res.plurals.calendar_reminder_count, minutesBefore.size, minutesBefore.size)
}

/** Every reminder of the item in one line, for reading an item without editing it. */
@Composable
internal fun reminderListLabel(state: ItemEditorState): String {
    val minutesBefore = state.shownReminderMinutesBefore()
    if (minutesBefore.isEmpty()) return stringResource(Res.string.calendar_no_reminder)
    val labels = minutesBefore.map { minutes -> reminderLabel(minutes, state.allDay) }
    return withAllDayReminderTime(labels.joinToString(", "), state)
}

/** The time of day all-day reminders ring at, in the person's clock format. */
@Composable
internal fun reminderTimeOfDay(state: ItemEditorState): String =
    formatTimeOfDay(state.hour, state.minute, LocalUsesTwentyFourHourClock.current)

/** Adds the time of day for an all-day item, which has no start time shown anywhere else. */
@Composable
private fun withAllDayReminderTime(remindersText: String, state: ItemEditorState): String {
    if (state.allDay == null) return remindersText
    return stringResource(Res.string.editor_reminder_date_and_time, remindersText, reminderTimeOfDay(state))
}
