package com.emberr.domain.importer.ics

import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.DEFAULT_ALL_DAY_REMINDER_HOUR
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceEngine
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.monthlyRepeatKindMatching
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

private const val DEFAULT_EVENT_MINUTES = 30
private const val LAST_WEEKDAY_POSITION = -1

data class ImportedCalendarEvent(
    val uid: String,
    val text: String,
    val startDate: LocalDate,
    val reminderTimestamp: Long,
    val durationMinutes: Int,
    val allDay: AllDaySpan?,
    val recurrenceRule: RecurrenceRule?,
    val url: String?,
    val description: String?,
    val location: String?,
    val locationCoordinates: PlaceCoordinates?,
    val categoryName: String,
    val cancelledOccurrenceDates: List<LocalDate>,
    val changedOccurrences: List<ImportedOccurrenceChange>
)

data class ImportedOccurrenceChange(
    val occurrenceDate: LocalDate,
    val text: String,
    val reminderTimestamp: Long,
    val durationMinutes: Int,
    val allDay: AllDaySpan?,
    val url: String?,
    val description: String?,
    val location: String?,
    val locationCoordinates: PlaceCoordinates?
)

private class EventTiming(
    val startDate: LocalDate,
    val reminderTimestamp: Long,
    val durationMinutes: Int,
    val allDay: AllDaySpan?
)

object IcsEventMapper {

    fun map(
        calendar: IcsCalendar,
        fallbackCategoryName: String,
        unsupportedRepeatNote: String,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): List<ImportedCalendarEvent> {
        val changesByUid = calendar.events.filter(::isSeriesChange).groupBy { it.uid }
        return importableEventsOf(calendar).map { event ->
            val ownChanges = if (event.recurrenceId == null) changesByUid[event.uid].orEmpty() else emptyList()
            importedEventOf(event, ownChanges, fallbackCategoryName, unsupportedRepeatNote, timeZone)
        }
    }

    fun importableEventsOf(calendar: IcsCalendar): List<IcsEvent> {
        val (seriesChanges, mainEvents) = calendar.events.partition(::isSeriesChange)
        val mainEventUids = mainEvents.mapNotNull { it.uid }.toSet()
        val changesWithoutTheirSeries = seriesChanges.filter { it.uid !in mainEventUids }
        return (mainEvents + changesWithoutTheirSeries).filterNot { it.isCancelled }
    }

    private fun isSeriesChange(event: IcsEvent): Boolean = event.uid != null && event.recurrenceId != null

    private fun importedEventOf(
        event: IcsEvent,
        seriesChanges: List<IcsEvent>,
        fallbackCategoryName: String,
        unsupportedRepeatNote: String,
        timeZone: TimeZone
    ): ImportedCalendarEvent {
        val timing = timingOf(event, timeZone)
        val recurrenceRule = event.repeatRule?.let { repeatRule ->
            if (event.recurrenceId != null) null else recurrenceRuleOf(repeatRule, timing.startDate, timeZone)
        }
        val hasUnsupportedRepeat = event.repeatRule != null && event.recurrenceId == null && recurrenceRule == null

        return ImportedCalendarEvent(
            uid = uidOf(event),
            text = event.summary.orEmpty(),
            startDate = timing.startDate,
            reminderTimestamp = timing.reminderTimestamp,
            durationMinutes = timing.durationMinutes,
            allDay = timing.allDay,
            recurrenceRule = recurrenceRule,
            url = event.url,
            description = listOfNotNull(event.description, unsupportedRepeatNote.takeIf { hasUnsupportedRepeat })
                .joinToString("\n\n")
                .takeIf { it.isNotEmpty() },
            location = event.location,
            locationCoordinates = event.coordinates,
            categoryName = event.categories.firstOrNull() ?: fallbackCategoryName,
            cancelledOccurrenceDates = if (recurrenceRule == null) {
                emptyList()
            } else {
                (event.excludedStarts.map { localDateOf(it, timeZone) } + seriesChanges.filter { it.isCancelled }.mapNotNull { change ->
                    change.recurrenceId?.let { localDateOf(it, timeZone) }
                }).distinct().sorted()
            },
            changedOccurrences = if (recurrenceRule == null) {
                emptyList()
            } else {
                seriesChanges.filterNot { it.isCancelled }.mapNotNull { change -> occurrenceChangeOf(change, timeZone) }
            }
        )
    }

    private fun occurrenceChangeOf(change: IcsEvent, timeZone: TimeZone): ImportedOccurrenceChange? {
        val recurrenceId = change.recurrenceId ?: return null
        val timing = timingOf(change, timeZone)
        return ImportedOccurrenceChange(
            occurrenceDate = localDateOf(recurrenceId, timeZone),
            text = change.summary.orEmpty(),
            reminderTimestamp = timing.reminderTimestamp,
            durationMinutes = timing.durationMinutes,
            allDay = timing.allDay,
            url = change.url,
            description = change.description,
            location = change.location,
            locationCoordinates = change.coordinates
        )
    }

    private fun uidOf(event: IcsEvent): String {
        val baseUid = event.uid ?: "${event.summary.orEmpty()}|${idTextOf(event.start)}"
        val recurrenceId = event.recurrenceId ?: return baseUid
        return "$baseUid|${idTextOf(recurrenceId)}"
    }

    private fun idTextOf(time: IcsTime): String = when (time) {
        is IcsTime.AllDay -> time.date.toString()
        is IcsTime.Timed -> time.instant.toString()
    }

    private fun timingOf(event: IcsEvent, timeZone: TimeZone): EventTiming =
        when (val start = event.start) {
            is IcsTime.AllDay -> {
                val endDate = (event.end as? IcsTime.AllDay)?.date
                val lengthInDays = when {
                    endDate != null -> start.date.daysUntil(endDate)
                    event.duration != null -> event.duration.inWholeDays.toInt()
                    else -> 1
                }.coerceAtLeast(1)
                val alarmTime = event.alarms.firstOrNull()?.let { alarm ->
                    allDayAlarmTimeOf(alarm, start.date, start.date.plus(lengthInDays, DateTimeUnit.DAY), timeZone)
                }
                val reminderTime = alarmTime ?: LocalTime(DEFAULT_ALL_DAY_REMINDER_HOUR, 0)
                EventTiming(
                    startDate = start.date,
                    reminderTimestamp = LocalDateTime(start.date, reminderTime).toInstant(timeZone).toEpochMilliseconds(),
                    durationMinutes = DEFAULT_EVENT_MINUTES,
                    allDay = AllDaySpan(lengthInDays = lengthInDays, isReminderOn = event.alarms.isNotEmpty())
                )
            }
            is IcsTime.Timed -> {
                val length = (event.end as? IcsTime.Timed)?.let { it.instant - start.instant } ?: event.duration
                val durationMinutes = length?.inWholeMinutes?.toInt()?.takeIf { it > 0 } ?: DEFAULT_EVENT_MINUTES
                EventTiming(
                    startDate = start.instant.toLocalDateTime(timeZone).date,
                    reminderTimestamp = start.instant.toEpochMilliseconds(),
                    durationMinutes = durationMinutes,
                    allDay = null
                )
            }
        }

    private fun allDayAlarmTimeOf(alarm: IcsAlarm, startDate: LocalDate, endDate: LocalDate, timeZone: TimeZone): LocalTime? {
        val alarmMoment = when (alarm) {
            is IcsAlarm.AtTime -> when (val time = alarm.time) {
                is IcsTime.AllDay -> return null
                is IcsTime.Timed -> time.instant
            }
            is IcsAlarm.Relative -> (if (alarm.isFromEnd) endDate else startDate).atStartOfDayIn(timeZone) + alarm.offset
        }
        val alarmDateTime = alarmMoment.toLocalDateTime(timeZone)
        return alarmDateTime.time.takeIf { alarmDateTime.date == startDate }
    }

    private fun recurrenceRuleOf(repeatRule: IcsRepeatRule, startDate: LocalDate, timeZone: TimeZone): RecurrenceRule? {
        if (repeatRule.otherParts.isNotEmpty()) return null
        val baseRule = when (repeatRule.frequency) {
            "DAILY" -> dailyRuleOf(repeatRule)
            "WEEKLY" -> weeklyRuleOf(repeatRule)
            "MONTHLY" -> monthlyRuleOf(repeatRule, startDate)
            "YEARLY" -> yearlyRuleOf(repeatRule, startDate)
            else -> null
        } ?: return null

        val untilDate = repeatRule.until?.let { localDateOf(it, timeZone) }
            ?: repeatRule.count?.let { count -> lastDateOfCount(baseRule, startDate, count) }
        return baseRule.copy(untilDateString = untilDate?.toString())
    }

    private fun dailyRuleOf(repeatRule: IcsRepeatRule): RecurrenceRule? {
        if (repeatRule.byMonthDay.isNotEmpty() || repeatRule.byMonth.isNotEmpty() || repeatRule.bySetPosition.isNotEmpty()) return null
        if (repeatRule.byDay.isEmpty()) return RecurrenceRule(RecurrenceFrequency.DAILY, repeatRule.interval)
        if (repeatRule.interval != 1 || repeatRule.byDay.any { it.position != null }) return null
        return RecurrenceRule(RecurrenceFrequency.WEEKLY, daysOfWeek = repeatRule.byDay.map { it.day }.toSet())
    }

    private fun weeklyRuleOf(repeatRule: IcsRepeatRule): RecurrenceRule? {
        if (repeatRule.byMonthDay.isNotEmpty() || repeatRule.byMonth.isNotEmpty() || repeatRule.bySetPosition.isNotEmpty()) return null
        if (repeatRule.byDay.any { it.position != null }) return null
        return RecurrenceRule(RecurrenceFrequency.WEEKLY, repeatRule.interval, repeatRule.byDay.map { it.day }.toSet())
    }

    private fun monthlyRuleOf(repeatRule: IcsRepeatRule, startDate: LocalDate): RecurrenceRule? {
        if (repeatRule.byMonth.isNotEmpty()) return null
        if (repeatRule.byDay.isEmpty()) {
            if (repeatRule.bySetPosition.isNotEmpty() || repeatRule.byMonthDay.any { it != startDate.day }) return null
            return RecurrenceRule(RecurrenceFrequency.MONTHLY, repeatRule.interval)
        }

        val weekday = repeatRule.byDay.singleOrNull() ?: return null
        if (repeatRule.byMonthDay.isNotEmpty() || weekday.day != startDate.dayOfWeek) return null
        val position = weekday.position ?: repeatRule.bySetPosition.singleOrNull() ?: return null
        if (weekday.position != null && repeatRule.bySetPosition.isNotEmpty()) return null
        val monthlyKind = monthlyRepeatKindMatching(
            weekdayPosition = position.takeIf { it > 0 },
            isLastWeekday = position == LAST_WEEKDAY_POSITION,
            startDate = startDate
        ) ?: return null
        return RecurrenceRule(RecurrenceFrequency.MONTHLY, repeatRule.interval, monthlyKind = monthlyKind)
    }

    private fun yearlyRuleOf(repeatRule: IcsRepeatRule, startDate: LocalDate): RecurrenceRule? {
        if (repeatRule.byDay.isNotEmpty() || repeatRule.bySetPosition.isNotEmpty()) return null
        if (repeatRule.byMonth.any { it != startDate.month.number }) return null
        if (repeatRule.byMonthDay.any { it != startDate.day }) return null
        return RecurrenceRule(RecurrenceFrequency.YEARLY, repeatRule.interval)
    }

    private fun lastDateOfCount(rule: RecurrenceRule, startDate: LocalDate, count: Int): LocalDate? {
        var lastDate = startDate
        repeat(count - 1) {
            lastDate = RecurrenceEngine.nextOccurrence(rule, startDate, lastDate) ?: return lastDate
        }
        return lastDate
    }

    private fun localDateOf(time: IcsTime, timeZone: TimeZone): LocalDate = when (time) {
        is IcsTime.AllDay -> time.date
        is IcsTime.Timed -> time.instant.toLocalDateTime(timeZone).date
    }
}
