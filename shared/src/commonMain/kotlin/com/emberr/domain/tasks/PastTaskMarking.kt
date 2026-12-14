package com.emberr.domain.tasks

import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.isOccurrenceDone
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

data class PastTaskMarks(
    val singleTasks: List<CalendarTaskEntity>,
    val repeatingDays: List<Pair<CalendarTaskEntity, LocalDate>>
) {
    val count: Int get() = singleTasks.size + repeatingDays.size
}

object PastTaskMarking {

    fun plan(
        tasks: List<CalendarTaskEntity>,
        occurrenceChanges: List<TaskOccurrenceChangeEntity>,
        markAsDone: Boolean,
        now: Instant,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): PastTaskMarks {
        val changesByOccurrence = occurrenceChanges.associateBy { it.blockId to it.occurrenceDate }
        val timedTasks = tasks.filter { it.reminderTimestamp != null }
        val (repeatingTasks, singleTasks) = timedTasks.partition { it.recurrenceFrequency != null }

        val singleTasksToMark = singleTasks.filter { task ->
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
        val repeatingDaysToMark = repeatingTasks.flatMap { task ->
            val firstStartTimestamp = task.reminderTimestamp ?: return@flatMap emptyList()
            val rule = task.toRecurrenceRule() ?: return@flatMap emptyList()
            val anchor = task.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@flatMap emptyList()
            val until = rule.untilDateString?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val lastDate = if (until != null && until < today) until else today
            RecurrenceEngine.occurrenceDatesInRange(rule, anchor, anchor, lastDate).mapNotNull { date ->
                val occurrenceChange = changesByOccurrence[task.blockId to date.toString()]
                if (occurrenceChange?.isCancelled == true) return@mapNotNull null
                val isDone = task.isOccurrenceDone(anchor, date, occurrenceChange)
                if (isDone == markAsDone) return@mapNotNull null
                val start = occurrenceChange?.overrideTimestamp ?: RecurrenceEngine.retargetTimestampToDate(firstStartTimestamp, date, timeZone)
                val ends = endOf(
                    task = task,
                    startTimestamp = start,
                    isAllDay = occurrenceChange?.overrideIsAllDay ?: task.isAllDay,
                    allDayLengthInDays = occurrenceChange?.overrideAllDayLengthInDays ?: task.allDayLengthInDays,
                    durationMinutes = occurrenceChange?.overrideDurationMinutes ?: task.durationMinutes,
                    timeZone = timeZone,
                    shownOnDate = date
                )
                if (ends < now) task to date else null
            }
        }

        return PastTaskMarks(singleTasksToMark, repeatingDaysToMark)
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
