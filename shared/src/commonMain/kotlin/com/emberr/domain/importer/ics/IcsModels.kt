package com.emberr.domain.importer.ics

import com.emberr.domain.model.PlaceCoordinates
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.time.Duration
import kotlin.time.Instant

data class IcsCalendar(
    val name: String?,
    val events: List<IcsEvent>
)

sealed interface IcsTime {
    data class AllDay(val date: LocalDate) : IcsTime
    data class Timed(val instant: Instant) : IcsTime
}

data class IcsEvent(
    val uid: String?,
    val summary: String?,
    val description: String?,
    val location: String?,
    val url: String?,
    val categories: List<String>,
    val coordinates: PlaceCoordinates?,
    val start: IcsTime,
    val end: IcsTime?,
    val duration: Duration?,
    val repeatRule: IcsRepeatRule?,
    val excludedStarts: List<IcsTime>,
    val recurrenceId: IcsTime?,
    val isCancelled: Boolean,
    val alarms: List<IcsAlarm> = emptyList()
)

sealed interface IcsAlarm {
    data class Relative(val offset: Duration, val isFromEnd: Boolean) : IcsAlarm
    data class AtTime(val time: IcsTime) : IcsAlarm
}

data class IcsWeekday(
    val day: DayOfWeek,
    val position: Int?
)

data class IcsRepeatRule(
    val frequency: String,
    val interval: Int,
    val count: Int?,
    val until: IcsTime?,
    val byDay: List<IcsWeekday>,
    val byMonthDay: List<Int>,
    val byMonth: List<Int>,
    val bySetPosition: List<Int>,
    val otherParts: Set<String>
)
