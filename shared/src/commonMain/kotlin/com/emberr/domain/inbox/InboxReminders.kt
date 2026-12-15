package com.emberr.domain.inbox

import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.CalendarItemKind
import com.emberr.domain.calendar.datesShownOn
import com.emberr.domain.calendar.isBirthday
import com.emberr.domain.calendar.isTask
import com.emberr.domain.calendar.lastShownDate
import com.emberr.domain.model.RecurrenceEngine
import com.emberr.domain.people.BirthdayOnDate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

const val INBOX_SHOWS_PAST_DAYS = 14
private const val MILLIS_PER_MINUTE = 60_000L

sealed interface InboxReminder {
    val key: String
    val shownDate: LocalDate
    val timestamp: Long

    data class OfCalendarItem(
        override val key: String,
        override val shownDate: LocalDate,
        override val timestamp: Long,
        val item: CalendarItem
    ) : InboxReminder

    data class OfBirthday(
        override val key: String,
        override val shownDate: LocalDate,
        override val timestamp: Long,
        val birthday: BirthdayOnDate
    ) : InboxReminder
}

fun remindersThatWentOff(
    calendarItems: List<CalendarItem>,
    birthdays: List<BirthdayOnDate>,
    birthdayReminderMinuteOfDay: Int?,
    afterMillis: Long,
    nowMillis: Long,
    timeZone: TimeZone
): List<InboxReminder> {
    val calendarItemReminders = calendarItems.flatMap { item -> remindersOf(item, timeZone) }.filter { reminder -> reminder.ringsAtItsTime }
    val birthdayReminders = if (birthdayReminderMinuteOfDay == null) {
        emptyList()
    } else {
        birthdays.map { birthday -> birthdayReminderOf(birthday, birthdayReminderMinuteOfDay, timeZone) }
    }
    return (calendarItemReminders + birthdayReminders)
        .filter { reminder -> reminder.timestamp > afterMillis && reminder.timestamp <= nowMillis }
        .sortedByDescending { reminder -> reminder.timestamp }
}

fun remindersComingUpToday(calendarItems: List<CalendarItem>, today: LocalDate, nowMillis: Long, timeZone: TimeZone): List<InboxReminder.OfCalendarItem> =
    calendarItems
        .flatMap { item -> remindersOf(item, timeZone) }
        .filter { reminder -> reminder.shownDate == today && reminder.hasNotRungBy(nowMillis) }
        .sortedWith(allDayFirstThenByTime)

private val allDayFirstThenByTime: Comparator<InboxReminder.OfCalendarItem> =
    compareBy<InboxReminder.OfCalendarItem> { reminder -> if (reminder.item.allDay != null) 0 else 1 }
        .thenBy { reminder -> reminder.timestamp }

private fun InboxReminder.OfCalendarItem.hasNotRungBy(nowMillis: Long): Boolean =
    !ringsAtItsTime || timestamp > nowMillis

fun CalendarItem.isPastDue(nowMillis: Long, today: LocalDate): Boolean = when {
    allDay != null -> lastShownDate() < today
    kind == CalendarItemKind.Task -> startTimestamp <= nowMillis
    else -> startTimestamp + durationMinutes * MILLIS_PER_MINUTE <= nowMillis
}

private val InboxReminder.OfCalendarItem.ringsAtItsTime: Boolean
    get() = item.allDay == null || item.allDay.isReminderOn

private fun remindersOf(item: CalendarItem, timeZone: TimeZone): List<InboxReminder.OfCalendarItem> {
    if (item.isBirthday || (item.isTask && item.isDone)) return emptyList()
    val kindName = if (item.isTask) "task" else "event"
    val keyStart = "$kindName|${item.id}|${item.occurrenceDateString}"
    if (item.allDay == null) {
        return listOf(InboxReminder.OfCalendarItem(keyStart, LocalDate.parse(item.dateString), item.startTimestamp, item))
    }
    return item.datesShownOn().map { date ->
        InboxReminder.OfCalendarItem(
            key = "$keyStart|$date",
            shownDate = date,
            timestamp = RecurrenceEngine.retargetTimestampToDate(item.startTimestamp, date, timeZone),
            item = item
        )
    }
}

private fun birthdayReminderOf(birthday: BirthdayOnDate, minuteOfDay: Int, timeZone: TimeZone): InboxReminder =
    InboxReminder.OfBirthday(
        key = "birthday|${birthday.personNoteId}|${birthday.date}",
        shownDate = birthday.date,
        timestamp = birthday.date.atTime(LocalTime(minuteOfDay / 60, minuteOfDay % 60)).toInstant(timeZone).toEpochMilliseconds(),
        birthday = birthday
    )
