// The state of the event and to-do sheet, and how it is read from and saved to a calendar item.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.runtime.Composable
import com.emberr.data.local.room.entity.DEFAULT_EVENT_DURATION_MINUTES
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.DEFAULT_ALL_DAY_REMINDER_HOUR
import com.emberr.domain.model.MonthlyRepeatKind
import com.emberr.domain.model.NewItemDefaults
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.activeReminderMinutesBefore
import com.emberr.domain.model.isAllDaySwitched
import com.emberr.domain.model.lastDate
import com.emberr.domain.model.reminderMinutesToSave
import com.emberr.domain.util.time.MILLIS_PER_MINUTE
import com.emberr.domain.util.time.MINUTES_PER_DAY
import com.emberr.domain.util.time.MINUTES_PER_HOUR
import com.emberr.domain.util.time.shortWeekdayName
import com.emberr.presentation.calendar.CalendarItemChanges
import com.emberr.presentation.calendar.formatFullDate
import com.emberr.presentation.calendar.monthlyRepeatSentence
import com.emberr.presentation.calendar.normalizeItemUrl
import emberr.shared.generated.resources.Res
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
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val SHORTEST_DURATION_IN_MINUTES = 5

/** What the event and to-do sheet shows and edits. */
data class ItemEditorState(
    val original: CalendarItem?,
    val name: String,
    val date: LocalDate,
    val hour: Int,
    val minute: Int,
    val categoryId: String?,
    val durationMinutes: Int = DEFAULT_EVENT_DURATION_MINUTES,
    val url: String = "",
    val description: String = "",
    val location: String = "",
    val locationCoordinates: PlaceCoordinates? = null,
    val recurrenceRule: RecurrenceRule? = null,
    val allDay: AllDaySpan? = null,
    val reminderMinutesBefore: List<Int>? = null,
    val personNoteIds: List<String> = emptyList(),
    val editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_OCCURRENCES,
    val isEditing: Boolean = original == null,
    val scheduleBeforeAllDaySwitch: ItemSchedule? = null
)

/** The part of an item that changes when all day is switched on or off. */
data class ItemSchedule(
    val allDay: AllDaySpan?,
    val hour: Int,
    val minute: Int,
    val reminderMinutesBefore: List<Int>?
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

/** The editor state for a new event at this day and time, with the default duration and reminders. */
fun newItemEditorState(
    date: LocalDate,
    hour: Int,
    minute: Int,
    newItemDefaults: NewItemDefaults,
    allDay: AllDaySpan? = null,
    personNoteIds: List<String> = emptyList()
): ItemEditorState = ItemEditorState(
    original = null,
    name = "",
    date = date,
    hour = hour,
    minute = minute,
    categoryId = null,
    durationMinutes = newItemDefaults.durationMinutes,
    allDay = newItemDefaults.withReminderSwitch(allDay),
    reminderMinutesBefore = newItemDefaults.minutesToSaveFor(allDay),
    personNoteIds = personNoteIds
)

/** Makes the item all day or timed; switching brings back what it had before the last switch, or else the default reminders. */
fun ItemEditorState.withAllDay(allDay: AllDaySpan?, newItemDefaults: NewItemDefaults): ItemEditorState {
    if (!isAllDaySwitched(from = this.allDay, to = allDay)) return copy(allDay = allDay)
    val newSchedule = scheduleBeforeAllDaySwitch ?: firstScheduleAfterAllDaySwitch(allDay, newItemDefaults)
    return copy(
        allDay = newSchedule.allDay,
        hour = newSchedule.hour,
        minute = newSchedule.minute,
        reminderMinutesBefore = newSchedule.reminderMinutesBefore,
        scheduleBeforeAllDaySwitch = ItemSchedule(this.allDay, hour, minute, reminderMinutesBefore)
    )
}

/** The schedule after all day is switched for the first time: the default reminders, at 9:00 when the item becomes all day. */
private fun ItemEditorState.firstScheduleAfterAllDaySwitch(allDay: AllDaySpan?, newItemDefaults: NewItemDefaults): ItemSchedule {
    val becomesAllDay = allDay != null
    return ItemSchedule(
        allDay = newItemDefaults.withReminderSwitch(allDay),
        hour = if (becomesAllDay) DEFAULT_ALL_DAY_REMINDER_HOUR else hour,
        minute = if (becomesAllDay) 0 else minute,
        reminderMinutesBefore = newItemDefaults.minutesToSaveFor(allDay)
    )
}

/** The minutes before its start that the item reminds at, smallest first; empty when it has no reminder. */
fun ItemEditorState.shownReminderMinutesBefore(): List<Int> =
    activeReminderMinutesBefore(reminderMinutesBefore, allDay).sorted()

/** Sets the item's reminders; an all-day item's reminder switch follows, because older app versions only read that switch. */
fun ItemEditorState.withReminders(minutesBefore: List<Int>): ItemEditorState {
    return copy(
        reminderMinutesBefore = reminderMinutesToSave(minutesBefore),
        allDay = allDay?.copy(isReminderOn = minutesBefore.isNotEmpty())
    )
}

/** Returns the item's start date and time as milliseconds since 1970, in the device's time zone. */
fun ItemEditorState.toEpochMillis(): Long {
    val localDateTime = LocalDateTime(date.year, date.month.number, date.day, hour, minute)
    return localDateTime.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
}

/** Returns the item's end time as milliseconds since 1970, by adding the duration to the start. */
fun ItemEditorState.toEndEpochMillis(): Long = toEpochMillis() + durationMinutes * MILLIS_PER_MINUTE

/** Returns the hour (0 to 23) when the item ends. */
fun ItemEditorState.endHour(): Int {
    val endMinuteFromStartOfDay = hour * MINUTES_PER_HOUR + minute + durationMinutes
    return (endMinuteFromStartOfDay % MINUTES_PER_DAY) / MINUTES_PER_HOUR
}

/** Returns the minute (0 to 59) when the item ends. */
fun ItemEditorState.endMinute(): Int = (minute + durationMinutes) % MINUTES_PER_HOUR

/** Returns the day a timed item ends on, which is a later day when it runs past midnight. */
fun ItemEditorState.endDate(): LocalDate {
    val endMinuteFromStartOfDay = hour * MINUTES_PER_HOUR + minute + durationMinutes
    return date.plus(endMinuteFromStartOfDay / MINUTES_PER_DAY, DateTimeUnit.DAY)
}

/** Returns how long the item lasts when it ends at this time of day; at least 5 minutes, and a time at or before the start means the next day. */
fun ItemEditorState.durationUntil(endHour: Int, endMinute: Int): Int {
    val startMinuteOfDay = hour * MINUTES_PER_HOUR + minute
    val endMinuteOfDay = endHour * MINUTES_PER_HOUR + endMinute
    val endsOnNextDay = endMinuteOfDay <= startMinuteOfDay
    val durationMinutes = endMinuteOfDay - startMinuteOfDay + if (endsOnNextDay) MINUTES_PER_DAY else 0
    return durationMinutes.coerceAtLeast(SHORTEST_DURATION_IN_MINUTES)
}

/** Returns the last day of an all-day item, or the start day if it is not all-day. */
fun ItemEditorState.allDayLastDate(): LocalDate = allDay?.lastDate(date) ?: date

/** Returns how many days an all-day item lasts when it ends on this day; a day before the first day counts as one day. */
fun ItemEditorState.lengthInDaysUntil(lastDay: LocalDate): Int = (date.daysUntil(lastDay) + 1).coerceAtLeast(1)

/** Returns true when the sheet should stay open after saving, which is false for new items and for edits that split a repeating series. */
fun ItemEditorState.keepsSheetOpenAfterSave(): Boolean {
    val original = original ?: return false
    val splitsSeries = original.recurrenceRule != null &&
        (editScope == RecurrenceEditScope.ALL_FUTURE_OCCURRENCES || editScope == RecurrenceEditScope.ALL_PAST_OCCURRENCES)
    return !splitsSeries
}

/** Collects the sheet's fields into the changes to save, trimming the link, notes and location, leaving out the blank ones, and adding https to a link that has no scheme. */
fun ItemEditorState.toItemChanges(): CalendarItemChanges {
    val trimmedLocation = location.trimmedOrNull()
    val trimmedUrl = url.trimmedOrNull()
    return CalendarItemChanges(
        dateString = date.toString(),
        timestamp = toEpochMillis(),
        title = name,
        categoryId = categoryId,
        durationMinutes = durationMinutes,
        url = if (trimmedUrl == null) null else normalizeItemUrl(trimmedUrl),
        description = description.trimmedOrNull(),
        location = trimmedLocation,
        locationCoordinates = if (trimmedLocation == null) null else locationCoordinates,
        allDay = allDay,
        reminderMinutesBefore = reminderMinutesBefore,
        personNoteIds = personNoteIds,
        recurrenceRule = recurrenceRule
    )
}

/** Returns the text without spaces around it, or null when nothing is left. */
private fun String.trimmedOrNull(): String? {
    val trimmedText = trim()
    return if (trimmedText.isEmpty()) null else trimmedText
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
            if (rule.daysOfWeek.isEmpty()) {
                weekly
            } else {
                val sortedDays = rule.daysOfWeek.sortedBy { day -> day.isoDayNumber }
                val dayNames = sortedDays.map { day -> shortWeekdayName(day) }.joinToString(", ")
                stringResource(Res.string.calendar_repeat_on_days, weekly, dayNames)
            }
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
    val hours = minutes / MINUTES_PER_HOUR
    val remainingMinutes = minutes % MINUTES_PER_HOUR
    return when {
        hours == 0 -> stringResource(Res.string.calendar_duration_minutes, remainingMinutes)
        remainingMinutes == 0 -> stringResource(Res.string.calendar_duration_hours, hours)
        else -> stringResource(Res.string.calendar_duration_hours_minutes, hours, remainingMinutes)
    }
}
