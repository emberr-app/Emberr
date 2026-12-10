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

@Composable
fun formatLastSynced(epochMillis: Long?, usesTwentyFourHourClock: Boolean): String {
    if (epochMillis == null || epochMillis == 0L) return stringResource(Res.string.selfhost_never_synced)
    val local = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    return stringResource(
        Res.string.selfhost_last_synced,
        "${formatDate(local.date, DateTextStyle.SHORT_MONTH_DAY)}, ${formatTimeOfDay(local.hour, local.minute, usesTwentyFourHourClock)}"
    )
}
