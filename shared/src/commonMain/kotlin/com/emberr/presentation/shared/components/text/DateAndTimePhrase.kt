// Fills a phrase like "Last edited\n%1$s at %2$s" with a moment's date and time, as menus show when something was edited or created.
package com.emberr.presentation.shared.components.text

import androidx.compose.runtime.Composable
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** Returns a phrase like "Last edited" over "Dec 2, 2026 at 3:04 PM" on the next line for [timeMillis], in the device's time zone and clock style. */
@Composable
fun dateAndTimePhrase(phrase: StringResource, timeMillis: Long): String {
    val dateTime = Instant.fromEpochMilliseconds(timeMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    val dateText = formatDate(dateTime.date, DateTextStyle.SHORT_MONTH_DAY_YEAR)
    val timeText = formatTimeOfDay(dateTime.hour, dateTime.minute, LocalUsesTwentyFourHourClock.current)
    return stringResource(phrase, dateText, timeText)
}
