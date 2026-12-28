// Writes the times shown in the home screen widgets.
package com.emberr.presentation.widget

import com.emberr.domain.util.time.ClockFormatProvider
import com.emberr.domain.util.time.formatTimeOfDay
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Writes times for the widgets in the person's clock format. */
class WidgetClockFormat(private val clockFormatProvider: ClockFormatProvider) {
    /** The time of day of a timestamp in the device's time zone. */
    fun clockTimeOf(timestamp: Long): String =
        clockTimeOf(Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(TimeZone.currentSystemDefault()))

    /** The time of day of a moment, in lowercase. */
    fun clockTimeOf(moment: LocalDateTime): String =
        formatTimeOfDay(moment.hour, moment.minute, clockFormatProvider.usesTwentyFourHourClock()).lowercase()
}
