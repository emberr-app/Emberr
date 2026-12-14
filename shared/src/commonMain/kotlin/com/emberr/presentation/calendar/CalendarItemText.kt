package com.emberr.presentation.calendar

import androidx.compose.runtime.Composable
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.isTask
import com.emberr.domain.util.time.formatTimeOfDay
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_all_day
import emberr.shared.generated.resources.calendar_untitled_event
import emberr.shared.generated.resources.calendar_untitled_task
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

@Composable
fun CalendarItem.timeOfDayLabel(usesTwentyFourHourClock: Boolean): String {
    if (allDay != null) return stringResource(Res.string.calendar_all_day)
    val startTime = Instant.fromEpochMilliseconds(startTimestamp).toLocalDateTime(TimeZone.currentSystemDefault())
    return formatTimeOfDay(startTime.hour, startTime.minute, usesTwentyFourHourClock)
}

@Composable
fun CalendarItem.titleOrUntitled(): String = title.ifBlank { untitledItemTitle(isTask) }

@Composable
internal fun untitledItemTitle(isTask: Boolean): String =
    stringResource(if (isTask) Res.string.calendar_untitled_task else Res.string.calendar_untitled_event)
