// Showing a day as Today, Tomorrow or Yesterday when it is close, else as a short date.
package com.emberr.domain.util.time

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** The words for today, tomorrow and yesterday in the current language. */
data class RelativeDayLabels(val today: String, val tomorrow: String, val yesterday: String)

/** A day like "2026-12-16" as Today, Tomorrow, Yesterday or a short weekday and date; text that isn't a day comes back unchanged. */
fun relativeDayLabel(dateString: String, labels: RelativeDayLabels): String {
    val date = dayOrNull(dateString) ?: return dateString
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    return when (date) {
        today -> labels.today
        today.plus(DatePeriod(days = 1)) -> labels.tomorrow
        today.minus(DatePeriod(days = 1)) -> labels.yesterday
        else -> formatDate(date, DateTextStyle.SHORT_WEEKDAY_SHORT_MONTH_DAY)
    }
}
