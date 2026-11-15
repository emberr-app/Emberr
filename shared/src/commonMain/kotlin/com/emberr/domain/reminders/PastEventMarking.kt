package com.emberr.domain.reminders

import com.emberr.data.local.room.entity.CalendarEventExceptionEntity
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.shownOnDateString
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.domain.model.RecurrenceEngine
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class PastEventMarks(
    val singleEvents: List<CalendarTaskEntity>,
    val repeatingDays: List<Pair<CalendarTaskEntity, LocalDate>>
) {
    val count: Int get() = singleEvents.size + repeatingDays.size
}

object PastEventMarking {

    fun plan(
        tasks: List<CalendarTaskEntity>,
        exceptions: List<CalendarEventExceptionEntity>,
        markAsDone: Boolean,
        now: Instant,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): PastEventMarks {
        val exceptionsByBlockAndDate = exceptions.associateBy { it.blockId to it.occurrenceDate }
        val events = tasks.filter { it.reminderTimestamp != null }
        val (repeatingEvents, singleEvents) = events.partition { it.recurrenceFrequency != null }

        val singleEventsToMark = singleEvents.filter { task ->
            val startTimestamp = task.reminderTimestamp ?: return@filter false
            val ends = endOf(
                task = task,
                startTimestamp = startTimestamp,
                isAllDay = task.isAllDay,
                allDayLengthInDays = task.allDayLengthInDays,
                durationMinutes = task.durationMinutes,
                timeZone = timeZone
            )
            task.isChecked != markAsDone && ends < now
        }

        val today = now.toLocalDateTime(timeZone).date
        val repeatingDaysToMark = repeatingEvents.flatMap { task ->
            val firstStartTimestamp = task.reminderTimestamp ?: return@flatMap emptyList()
            val rule = task.toRecurrenceRule() ?: return@flatMap emptyList()
            val anchor = task.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@flatMap emptyList()
            val until = rule.untilDateString?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val lastDate = if (until != null && until < today) until else today
            RecurrenceEngine.occurrenceDatesInRange(rule, anchor, anchor, lastDate).mapNotNull { date ->
                val exception = exceptionsByBlockAndDate[task.blockId to date.toString()]
                if (exception?.isCancelled == true) return@mapNotNull null
                val isDone = exception?.isChecked ?: (date == anchor && task.isChecked)
                if (isDone == markAsDone) return@mapNotNull null
                val start = exception?.overrideTimestamp ?: RecurrenceEngine.retargetTimestampToDate(firstStartTimestamp, date, timeZone)
                val ends = endOf(
                    task = task,
                    startTimestamp = start,
                    isAllDay = exception?.overrideIsAllDay ?: task.isAllDay,
                    allDayLengthInDays = exception?.overrideAllDayLengthInDays ?: task.allDayLengthInDays,
                    durationMinutes = exception?.overrideDurationMinutes ?: task.durationMinutes,
                    timeZone = timeZone,
                    shownOnDate = date
                )
                if (ends < now) task to date else null
            }
        }

        return PastEventMarks(singleEventsToMark, repeatingDaysToMark)
    }

    private fun endOf(
        task: CalendarTaskEntity,
        startTimestamp: Long,
        isAllDay: Boolean,
        allDayLengthInDays: Int,
        durationMinutes: Int,
        timeZone: TimeZone,
        shownOnDate: LocalDate? = null
    ): Instant {
        if (!isAllDay) return Instant.fromEpochMilliseconds(startTimestamp) + durationMinutes.minutes
        val firstDay = shownOnDate
            ?: task.shownOnDateString()?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: Instant.fromEpochMilliseconds(startTimestamp).toLocalDateTime(timeZone).date
        return firstDay.plus(allDayLengthInDays.coerceAtLeast(1), DateTimeUnit.DAY).atStartOfDayIn(timeZone)
    }
}
