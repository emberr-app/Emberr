package com.emberr.domain.calendar

import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import com.emberr.domain.people.BirthdayOnDate
import com.emberr.domain.people.PersonWithDetails
import com.emberr.domain.people.birthdaysInRange
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_birthday_title
import emberr.shared.generated.resources.calendar_birthday_title_turning
import emberr.shared.generated.resources.common_untitled
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.getString

suspend fun nextBirthdayItems(people: List<PersonWithDetails>, today: LocalDate): List<CalendarItem> =
    birthdaysInRange(people, today, today.plus(1, DateTimeUnit.YEAR))
        .distinctBy { birthday -> birthday.personNoteId }
        .map { birthday -> birthday.toCalendarItem() }

suspend fun BirthdayOnDate.toCalendarItem(): CalendarItem {
    val name = personName.trim().ifEmpty { getString(Res.string.common_untitled) }
    val title = if (turningAge == null) {
        getString(Res.string.calendar_birthday_title, name)
    } else {
        getString(Res.string.calendar_birthday_title_turning, name, turningAge)
    }
    return CalendarItem(
        kind = CalendarItemKind.Birthday,
        id = "birthday_${personNoteId}_${date.year}",
        title = title,
        dateString = date.toString(),
        occurrenceDateString = date.toString(),
        startTimestamp = date.atStartOfDayIn(TimeZone.currentSystemDefault()).toEpochMilliseconds(),
        durationMinutes = 0,
        allDay = AllDaySpan(lengthInDays = 1, isReminderOn = false),
        recurrenceRule = null,
        categoryId = BIRTHDAYS_CATEGORY_ID,
        birthdayPersonNoteId = personNoteId
    )
}
