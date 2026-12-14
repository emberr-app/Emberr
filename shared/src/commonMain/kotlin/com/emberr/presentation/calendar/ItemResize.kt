package com.emberr.presentation.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.util.time.formatTimeOfDay
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

const val ItemResizeSnapMinutes = 5
const val MinimumItemDurationMinutes = 15
private const val MinutesInDay = 24 * 60

enum class ItemResizeEdge { TOP, BOTTOM }

data class ItemTimeRange(val startMinuteOfDay: Int, val durationMinutes: Int) {
    val endMinuteOfDay: Int get() = startMinuteOfDay + durationMinutes
}

data class ItemResizePreview(val item: CalendarItem, val timeRange: ItemTimeRange)

class ItemResizeState {
    var itemInResizeMode by mutableStateOf<CalendarItem?>(null)
    var preview by mutableStateOf<ItemResizePreview?>(null)
}

fun CalendarItem.isSameOccurrenceAs(other: CalendarItem?): Boolean =
    other != null && kind == other.kind && id == other.id && occurrenceDateString == other.occurrenceDateString

fun resizeItemTimeRange(original: ItemTimeRange, edge: ItemResizeEdge, draggedMinutes: Float): ItemTimeRange =
    when (edge) {
        ItemResizeEdge.TOP -> {
            val latestStart = (original.endMinuteOfDay - MinimumItemDurationMinutes)
                .coerceIn(0, MinutesInDay - MinimumItemDurationMinutes)
            val newStart = snapToResizeStep(original.startMinuteOfDay + draggedMinutes).coerceIn(0, latestStart)
            ItemTimeRange(startMinuteOfDay = newStart, durationMinutes = original.endMinuteOfDay - newStart)
        }
        ItemResizeEdge.BOTTOM -> {
            val earliestEnd = original.startMinuteOfDay + MinimumItemDurationMinutes
            val latestEnd = maxOf(MinutesInDay, earliestEnd)
            val newEnd = snapToResizeStep(original.endMinuteOfDay + draggedMinutes).coerceIn(earliestEnd, latestEnd)
            original.copy(durationMinutes = newEnd - original.startMinuteOfDay)
        }
    }

fun moveItemTimeRange(original: ItemTimeRange, draggedMinutes: Float): ItemTimeRange {
    val latestStart = maxOf(MinutesInDay - original.durationMinutes, original.startMinuteOfDay).coerceAtLeast(0)
    val newStart = snapToResizeStep(original.startMinuteOfDay + draggedMinutes).coerceIn(0, latestStart)
    return original.copy(startMinuteOfDay = newStart)
}

private fun snapToResizeStep(minuteOfDay: Float): Int =
    (minuteOfDay / ItemResizeSnapMinutes).roundToInt() * ItemResizeSnapMinutes

fun CalendarItem.timeRange(): ItemTimeRange {
    val start = Instant.fromEpochMilliseconds(startTimestamp).toLocalDateTime(TimeZone.currentSystemDefault())
    return ItemTimeRange(startMinuteOfDay = start.hour * 60 + start.minute, durationMinutes = durationMinutes)
}

val ItemTimeRange.crossesMidnight: Boolean get() = endMinuteOfDay > MinutesInDay

fun ItemTimeRange.partOnDay(daysAfterStart: Int): ItemTimeRange = when {
    daysAfterStart > 0 -> ItemTimeRange(startMinuteOfDay = 0, durationMinutes = (endMinuteOfDay - MinutesInDay).coerceAtLeast(0))
    crossesMidnight -> copy(durationMinutes = MinutesInDay - startMinuteOfDay)
    else -> this
}

fun CalendarItem.crossesMidnight(): Boolean = allDay == null && timeRange().crossesMidnight

fun CalendarItem.continuesInto(date: LocalDate): Boolean =
    crossesMidnight() && LocalDate.parse(dateString).plus(1, DateTimeUnit.DAY) == date

fun CalendarItem.daysAfterStart(date: LocalDate): Int = if (continuesInto(date)) 1 else 0

fun resizeOvernightItemEnd(original: ItemTimeRange, draggedMinutes: Float): ItemTimeRange {
    val endOnNextDay = original.endMinuteOfDay - MinutesInDay
    val latestEndOnNextDay = maxOf(MinimumItemDurationMinutes, original.startMinuteOfDay)
    val newEndOnNextDay = snapToResizeStep(endOnNextDay + draggedMinutes).coerceIn(MinimumItemDurationMinutes, latestEndOnNextDay)
    return original.copy(durationMinutes = MinutesInDay + newEndOnNextDay - original.startMinuteOfDay)
}

data class MovedOvernightItem(val daysLater: Int, val timeRange: ItemTimeRange)

fun moveOvernightItem(original: ItemTimeRange, draggedMinutes: Float): MovedOvernightItem {
    val newStart = snapToResizeStep(original.startMinuteOfDay + draggedMinutes)
        .coerceIn(0, MinutesInDay * 2 - ItemResizeSnapMinutes)
    return MovedOvernightItem(
        daysLater = newStart / MinutesInDay,
        timeRange = original.copy(startMinuteOfDay = newStart % MinutesInDay)
    )
}

fun timestampOnDate(dateString: String, minuteOfDay: Int): Long =
    LocalDateTime(LocalDate.parse(dateString), LocalTime(minuteOfDay / 60, minuteOfDay % 60))
        .toInstant(TimeZone.currentSystemDefault())
        .toEpochMilliseconds()

fun formatItemTimeRange(timeRange: ItemTimeRange, usesTwentyFourHourClock: Boolean): String {
    val start = timeRange.startMinuteOfDay
    val end = timeRange.endMinuteOfDay % MinutesInDay
    val startText = formatTimeOfDay(start / 60, start % 60, usesTwentyFourHourClock)
    val endText = formatTimeOfDay(end / 60, end % 60, usesTwentyFourHourClock)
    return "$startText - $endText".lowercase()
}
