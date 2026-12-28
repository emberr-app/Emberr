// The state of the event and to-do sheet, and how it is read from and saved to a calendar item.
package com.emberr.presentation.calendar

import androidx.compose.runtime.Composable
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.MINUTES_BEFORE_WHEN_IT_STARTS
import com.emberr.domain.model.activeReminderMinutesBefore
import com.emberr.domain.model.lastDate
import com.emberr.domain.model.MonthlyRepeatKind
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.reminderMinutesKeptAfterAllDayChange
import emberr.shared.generated.resources.calendar_duration_hours
import emberr.shared.generated.resources.calendar_duration_hours_minutes
import emberr.shared.generated.resources.calendar_duration_minutes
import emberr.shared.generated.resources.calendar_repeat_daily
import emberr.shared.generated.resources.calendar_repeat_every_days
import emberr.shared.generated.resources.calendar_repeat_every_months
import emberr.shared.generated.resources.calendar_repeat_every_weeks
import emberr.shared.generated.resources.calendar_repeat_every_years
import emberr.shared.generated.resources.calendar_repeat_monthly
import emberr.shared.generated.resources.calendar_repeat_on_days
import emberr.shared.generated.resources.calendar_repeat_until
import emberr.shared.generated.resources.calendar_repeat_weekly
import emberr.shared.generated.resources.calendar_repeat_yearly
import kotlinx.datetime.isoDayNumber
import emberr.shared.generated.resources.Res
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.number
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.domain.util.time.shortWeekdayName

/** What the event and to-do sheet shows and edits. */
data class ItemEditorState(
    val original: CalendarItem?,
    val name: String,
    val date: LocalDate,
    val hour: Int,
    val minute: Int,
    val categoryId: String?,
    val durationMinutes: Int = 30,
    val url: String = "",
    val description: String = "",
    val location: String = "",
    val locationCoordinates: PlaceCoordinates? = null,
    val recurrenceRule: RecurrenceRule? = null,
    val allDay: AllDaySpan? = null,
    val reminderMinutesBefore: List<Int>? = null,
    val personNoteIds: List<String> = emptyList(),
    val editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_OCCURRENCES,
    val isEditing: Boolean = original == null
)

/** Turns a saved event or task into the editor state that the sheet shows and edits. */
fun CalendarItem.toEditorState(): ItemEditorState {
    val startedAt = Instant.fromEpochMilliseconds(startTimestamp)
        .toLocalDateTime(TimeZone.currentSystemDefault())

    return ItemEditorState(
        original = this,
        name = title,
        date = startedAt.date,
        hour = startedAt.hour,
        minute = startedAt.minute,
        categoryId = categoryId,
        durationMinutes = durationMinutes,
        url = url.orEmpty(),
        description = description.orEmpty(),
        location = location.orEmpty(),
        locationCoordinates = locationCoordinates,
        recurrenceRule = recurrenceRule,
        allDay = allDay,
        reminderMinutesBefore = reminderMinutesBefore,
        personNoteIds = personNoteIds
    )
}

/** Makes the item all day or timed; switching between the two puts its reminders back to the default. */
fun ItemEditorState.withAllDay(allDay: AllDaySpan?): ItemEditorState {
    val keptMinutesBefore = reminderMinutesKeptAfterAllDayChange(
        savedMinutesBefore = reminderMinutesBefore,
        wasAllDay = this.allDay != null,
        isAllDay = allDay != null
    )
    return copy(allDay = allDay, reminderMinutesBefore = keptMinutesBefore)
}

/** The minutes before its start that the item reminds at, smallest first; empty when it has no reminder. */
fun ItemEditorState.shownReminderMinutesBefore(): List<Int> =
    activeReminderMinutesBefore(reminderMinutesBefore, allDay).sorted()

/** Sets the item's reminders; an all-day item's reminder switch follows, because older app versions only read that switch. */
fun ItemEditorState.withReminders(minutesBefore: List<Int>): ItemEditorState {
    val pickedMinutesBefore = minutesBefore.distinct().sorted()
    val isDefault = pickedMinutesBefore == listOf(MINUTES_BEFORE_WHEN_IT_STARTS)
    return copy(
        reminderMinutesBefore = if (isDefault) null else pickedMinutesBefore,
        allDay = allDay?.copy(isReminderOn = pickedMinutesBefore.isNotEmpty())
    )
}

/** Returns the item's start date and time as milliseconds since 1970, in the device's time zone. */
fun ItemEditorState.toEpochMillis(): Long {
    val localDateTime = LocalDateTime(date.year, date.month.number, date.day, hour, minute)
    return localDateTime.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
}

/** Returns the item's end time as milliseconds since 1970, by adding the duration to the start. */
fun ItemEditorState.toEndEpochMillis(): Long = toEpochMillis() + durationMinutes * 60_000L

/** Returns the hour (0 to 23) when the item ends. */
fun ItemEditorState.endHour(): Int {
    val startTotal = hour * 60 + minute
    return ((startTotal + durationMinutes) / 60) % 24
}

/** Returns the minute (0 to 59) when the item ends. */
fun ItemEditorState.endMinute(): Int = (minute + durationMinutes) % 60

/** Returns the last day of an all-day item, or the start day if it is not all-day. */
fun ItemEditorState.allDayLastDate(): LocalDate = allDay?.lastDate(date) ?: date

/** Returns true when the sheet should stay open after saving, which is false for new items and for edits that split a repeating series. */
fun ItemEditorState.keepsSheetOpenAfterSave(): Boolean {
    val original = original ?: return false
    val splitsSeries = original.recurrenceRule != null &&
        (editScope == RecurrenceEditScope.ALL_FUTURE_OCCURRENCES || editScope == RecurrenceEditScope.ALL_PAST_OCCURRENCES)
    return !splitsSeries
}

/** Collects the sheet's fields into the changes to save, trimming the link, notes and location, leaving out the blank ones, and adding https to a link that has no scheme. */
fun ItemEditorState.toItemChanges(): CalendarItemChanges {
    val trimmedLocation = location.trim().takeIf { it.isNotEmpty() }
    return CalendarItemChanges(
        dateString = date.toString(),
        timestamp = toEpochMillis(),
        title = name,
        categoryId = categoryId,
        durationMinutes = durationMinutes,
        url = url.trim().takeIf { it.isNotEmpty() }?.let(::normalizeItemUrl),
        description = description.trim().takeIf { it.isNotEmpty() },
        location = trimmedLocation,
        locationCoordinates = locationCoordinates.takeIf { trimmedLocation != null },
        allDay = allDay,
        reminderMinutesBefore = reminderMinutesBefore,
        personNoteIds = personNoteIds,
        recurrenceRule = recurrenceRule
    )
}

/** Builds the view-mode state the sheet shows right after saving, or null when the sheet should close. */
fun ItemEditorState.viewAfterSaving(): ItemEditorState? {
    val original = original
    if (original == null || !keepsSheetOpenAfterSave()) return null
    val changes = toItemChanges()
    val savedItem = original.copy(
        title = changes.title,
        dateString = changes.dateString,
        occurrenceDateString = if (editScope == RecurrenceEditScope.THIS_OCCURRENCE) original.occurrenceDateString else changes.dateString,
        startTimestamp = changes.timestamp,
        categoryId = changes.categoryId,
        durationMinutes = changes.durationMinutes,
        url = changes.url,
        description = changes.description,
        location = changes.location,
        locationCoordinates = changes.locationCoordinates,
        recurrenceRule = changes.recurrenceRule,
        allDay = changes.allDay,
        reminderMinutesBefore = changes.reminderMinutesBefore,
        personNoteIds = changes.personNoteIds
    )
    return savedItem.toEditorState()
}

/** Returns this day at the given hour and minute as milliseconds since 1970, in the device's time zone. */
internal fun LocalDate.atTimeInEpochMillis(hour: Int, minute: Int): Long =
    LocalDateTime(year, month.number, day, hour, minute).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

/** Builds the sentence that describes how an event or task repeats, like "Weekly on Mon, Wed". */
@Composable
fun formatRecurrenceSummary(rule: RecurrenceRule, anchorDate: LocalDate): String {
    val interval = rule.interval
    val base = when (rule.frequency) {
        RecurrenceFrequency.DAILY -> if (interval == 1) stringResource(Res.string.calendar_repeat_daily) else pluralStringResource(Res.plurals.calendar_repeat_every_days, interval, interval)
        RecurrenceFrequency.WEEKLY -> {
            val weekly = if (interval == 1) stringResource(Res.string.calendar_repeat_weekly) else pluralStringResource(Res.plurals.calendar_repeat_every_weeks, interval, interval)
            val dayNames = rule.daysOfWeek.takeIf { it.isNotEmpty() }
                ?.sortedBy { it.isoDayNumber }
                ?.joinToString(", ") { shortWeekdayName(it) }
            if (dayNames == null) weekly else stringResource(Res.string.calendar_repeat_on_days, weekly, dayNames)
        }
        RecurrenceFrequency.MONTHLY -> {
            val monthly = if (interval == 1) stringResource(Res.string.calendar_repeat_monthly) else pluralStringResource(Res.plurals.calendar_repeat_every_months, interval, interval)
            if (rule.monthlyKind == MonthlyRepeatKind.DAY_OF_MONTH) monthly else monthlyRepeatSentence(monthly, rule.monthlyKind, anchorDate)
        }
        RecurrenceFrequency.YEARLY -> if (interval == 1) stringResource(Res.string.calendar_repeat_yearly) else pluralStringResource(Res.plurals.calendar_repeat_every_years, interval, interval)
    }
    val untilDateString = rule.untilDateString ?: return base
    return stringResource(Res.string.calendar_repeat_until, base, formatFullDate(LocalDate.parse(untilDateString)))
}

/** Turns a number of minutes into text like "45 min", "2 hr" or "1 hr 30 min". */
@Composable
fun formatDuration(minutes: Int): String {
    val hours = minutes / 60
    val mins = minutes % 60
    return when {
        hours == 0 -> stringResource(Res.string.calendar_duration_minutes, mins)
        mins == 0 -> stringResource(Res.string.calendar_duration_hours, hours)
        else -> stringResource(Res.string.calendar_duration_hours_minutes, hours, mins)
    }
}
