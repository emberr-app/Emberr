// The single shape the calendar draws for events, to-dos and birthdays, and how to-dos become calendar items.
package com.emberr.domain.calendar

import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.data.local.room.entity.locationCoordinates
import com.emberr.data.local.room.entity.personNoteIdList
import com.emberr.data.local.room.entity.shownOnDateString
import com.emberr.data.local.room.entity.toAllDaySpan
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.TaskPriority
import com.emberr.domain.model.lastDate
import com.emberr.domain.model.reminderMinutesBeforeFromColumn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** Whether a calendar item is an event, a to-do with a date, or a person's birthday. */
enum class CalendarItemKind { Event, Task, Birthday }

/** One event, to-do or birthday as the calendar shows it on one day, with everything the editor sheet needs. */
data class CalendarItem(
    val kind: CalendarItemKind,
    val id: String,
    val title: String,
    val dateString: String,
    val occurrenceDateString: String,
    val startTimestamp: Long,
    val durationMinutes: Int,
    val allDay: AllDaySpan?,
    val recurrenceRule: RecurrenceRule?,
    val categoryId: String?,
    val url: String? = null,
    val description: String? = null,
    val location: String? = null,
    val locationCoordinates: PlaceCoordinates? = null,
    val personNoteIds: List<String> = emptyList(),
    val reminderMinutesBefore: List<Int>? = null,
    val isDone: Boolean = false,
    val taskNoteId: String? = null,
    val taskSource: TaskSource? = null,
    val taskSpaceId: String? = null,
    val taskPriority: TaskPriority = TaskPriority.NONE,
    val taskIsInProgress: Boolean = false,
    val birthdayPersonNoteId: String? = null
)

/** True when the item is an event. */
val CalendarItem.isEvent: Boolean
    get() = kind == CalendarItemKind.Event

/** True when the item is a to-do from a note. */
val CalendarItem.isTask: Boolean
    get() = kind == CalendarItemKind.Task

/** True when the item is a person's birthday. */
val CalendarItem.isBirthday: Boolean
    get() = kind == CalendarItemKind.Birthday

/** The last day the item covers, which is its start day unless it spans several all-day days. */
fun CalendarItem.lastShownDate(): LocalDate {
    val startDate = LocalDate.parse(dateString)
    return allDay?.lastDate(startDate) ?: startDate
}

/** Every day from the item's start day to its last day. */
fun CalendarItem.datesShownOn(): List<LocalDate> {
    val lastDate = lastShownDate()
    return generateSequence(LocalDate.parse(dateString)) { it.plus(1, DateTimeUnit.DAY) }.takeWhile { it <= lastDate }.toList()
}

/** True when any day the item covers falls between the two dates. */
fun CalendarItem.isShownWithin(firstDate: LocalDate, lastDate: LocalDate): Boolean =
    LocalDate.parse(dateString) <= lastDate && lastShownDate() >= firstDate

/** This to-do shown done or not done; done ends "in progress", like CheckboxBlock.withChecked. */
fun CalendarItem.withDone(isDone: Boolean): CalendarItem = copy(isDone = isDone, taskIsInProgress = taskIsInProgress && !isDone)

/** This to-do shown in progress or not started; in progress unchecks it, like CheckboxBlock.withInProgress. */
fun CalendarItem.withInProgress(isInProgress: Boolean): CalendarItem = copy(taskIsInProgress = isInProgress, isDone = isDone && !isInProgress)

/** Turns a saved to-do into a calendar item, or null when it has no date. */
fun CalendarTaskEntity.toCalendarItem(): CalendarItem? {
    val timestamp = reminderTimestamp ?: return null
    val occurrenceDate = targetDate ?: return null
    val shownOnDate = shownOnDateString() ?: return null
    return CalendarItem(
        kind = CalendarItemKind.Task,
        id = blockId,
        title = text,
        dateString = shownOnDate,
        occurrenceDateString = occurrenceDate,
        startTimestamp = timestamp,
        durationMinutes = durationMinutes,
        allDay = toAllDaySpan(),
        recurrenceRule = toRecurrenceRule(),
        categoryId = categoryId,
        url = url,
        description = description,
        location = location,
        locationCoordinates = locationCoordinates(),
        personNoteIds = personNoteIdList(),
        reminderMinutesBefore = reminderMinutesBeforeFromColumn(reminderMinutesBefore),
        isDone = isChecked,
        taskNoteId = noteId,
        taskSource = sourceType,
        taskSpaceId = spaceId,
        taskPriority = priority,
        taskIsInProgress = isInProgress
    )
}
