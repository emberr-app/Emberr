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
import com.emberr.domain.model.lastDate
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

enum class CalendarItemKind { Event, Task, Birthday }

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
    val isDone: Boolean = false,
    val taskNoteId: String? = null,
    val taskSource: TaskSource? = null,
    val taskSpaceId: String? = null,
    val birthdayPersonNoteId: String? = null
)

val CalendarItem.isEvent: Boolean
    get() = kind == CalendarItemKind.Event

val CalendarItem.isTask: Boolean
    get() = kind == CalendarItemKind.Task

val CalendarItem.isBirthday: Boolean
    get() = kind == CalendarItemKind.Birthday

fun CalendarItem.lastShownDate(): LocalDate {
    val startDate = LocalDate.parse(dateString)
    return allDay?.lastDate(startDate) ?: startDate
}

fun CalendarItem.datesShownOn(): List<LocalDate> {
    val lastDate = lastShownDate()
    return generateSequence(LocalDate.parse(dateString)) { it.plus(1, DateTimeUnit.DAY) }.takeWhile { it <= lastDate }.toList()
}

fun CalendarItem.isShownWithin(firstDate: LocalDate, lastDate: LocalDate): Boolean =
    LocalDate.parse(dateString) <= lastDate && lastShownDate() >= firstDate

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
        isDone = isChecked,
        taskNoteId = noteId,
        taskSource = sourceType,
        taskSpaceId = spaceId
    )
}
