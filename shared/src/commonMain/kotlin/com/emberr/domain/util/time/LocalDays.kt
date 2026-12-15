// Turning saved timestamps and day text into days and times in the device's time zone.
package com.emberr.domain.util.time

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Reads a day like "2026-12-16", or null when the text isn't a day. */
fun dayOrNull(dateString: String): LocalDate? =
    try {
        LocalDate.parse(dateString)
    } catch (e: IllegalArgumentException) {
        null
    }

/** A saved moment, in milliseconds since 1970, as a day and time in the device's time zone. */
fun localDateTimeOf(timestamp: Long): LocalDateTime =
    Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(TimeZone.currentSystemDefault())
