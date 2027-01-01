// Writes moments such as the last sync as text in the language of the app.
package com.emberr.presentation.settings.sync

import androidx.compose.runtime.Composable
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.formatTimeOfDay
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.selfhost_last_synced
import emberr.shared.generated.resources.selfhost_never_synced
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** Says when the last sync was, or that there was none. */
@Composable
fun formatLastSynced(epochMillis: Long?, usesTwentyFourHourClock: Boolean): String {
    if (epochMillis == null || epochMillis == 0L) return stringResource(Res.string.selfhost_never_synced)
    val local = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    return stringResource(
        Res.string.selfhost_last_synced,
        "${formatDate(local.date, DateTextStyle.SHORT_MONTH_DAY)}, ${formatTimeOfDay(local.hour, local.minute, usesTwentyFourHourClock)}"
    )
}

/** Writes a moment as a date and a time in the language of the app. */
internal fun formatDateAndTime(epochMillis: Long, usesTwentyFourHourClock: Boolean): String {
    val local = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${formatDate(local.date, DateTextStyle.SHORT_MONTH_DAY_YEAR)}, ${formatTimeOfDay(local.hour, local.minute, usesTwentyFourHourClock)}"
}
