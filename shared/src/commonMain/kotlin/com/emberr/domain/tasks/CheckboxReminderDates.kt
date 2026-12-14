package com.emberr.domain.tasks

import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.shiftRecurringSeries
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Instant

fun CheckboxBlock.reminderDateOrDefault(dailyPageDate: LocalDate?): LocalDate {
    val timeZone = TimeZone.currentSystemDefault()
    return reminderTimestamp?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(timeZone).date }
        ?: dailyPageDate
        ?: Clock.System.todayIn(timeZone)
}

fun reminderTimestampAt(date: LocalDate, hour: Int, minute: Int): Long =
    LocalDateTime(date, LocalTime(hour, minute)).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

fun CheckboxBlock.recurrenceRuleForReminderAt(newTimestamp: Long?): RecurrenceRule? {
    val rule = recurrenceRule ?: return null
    if (newTimestamp == null) return null
    val oldTimestamp = reminderTimestamp ?: return rule
    val timeZone = TimeZone.currentSystemDefault()
    val oldDate = Instant.fromEpochMilliseconds(oldTimestamp).toLocalDateTime(timeZone).date
    val newDate = Instant.fromEpochMilliseconds(newTimestamp).toLocalDateTime(timeZone).date
    if (oldDate == newDate) return rule
    return shiftRecurringSeries(rule, anchor = oldDate, draggedOccurrence = oldDate, targetDate = newDate).rule
}
