package com.emberr.presentation.inbox

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.emberr.domain.inbox.InboxSyncStatus
import com.emberr.domain.inbox.SyncConnection
import com.emberr.domain.selfhost.sync.SelfHostSyncResult
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.sync.text
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.inbox_self_host_sync_did_not_finish
import emberr.shared.generated.resources.inbox_sync_changes_waiting
import emberr.shared.generated.resources.inbox_sync_not_connected
import emberr.shared.generated.resources.inbox_sync_up_to_date
import emberr.shared.generated.resources.lan_sync_status_syncing
import emberr.shared.generated.resources.message_notes_not_synced
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.router2
import emberr.shared.generated.resources.selfhost_never_synced
import emberr.shared.generated.resources.server
import emberr.shared.generated.resources.settings_group_lan_sync
import emberr.shared.generated.resources.settings_self_host
import emberr.shared.generated.resources.settings_sync_now
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

private val SYNC_BUTTON_SIZE = 28.dp
private val SYNC_BUTTON_ICON_SIZE = 18.dp
private val SYNC_BUTTON_EDGE_OFFSET = 5.dp
private const val SYNC_SPIN_MILLIS = 1000
private val SyncUpToDateColor = Color(0xFF34C759)
private val SyncChangesWaitingColor = Color(0xFFF5B400)

@Composable
internal fun SyncStatusRow(status: InboxSyncStatus, showsSyncNowButton: Boolean, onSyncNow: () -> Unit, onClick: () -> Unit) {
    val title = when (status) {
        is InboxSyncStatus.OfLanSync -> stringResource(Res.string.settings_group_lan_sync)
        is InboxSyncStatus.OfSelfHost -> stringResource(Res.string.settings_self_host)
    }
    val icon = when (status) {
        is InboxSyncStatus.OfLanSync -> Res.drawable.router2
        is InboxSyncStatus.OfSelfHost -> Res.drawable.server
    }
    val problemText = when (status) {
        is InboxSyncStatus.OfLanSync -> status.problem?.text()
        is InboxSyncStatus.OfSelfHost -> status.problem?.let { problem -> selfHostProblemText(problem) }
    }
    val syncTimeText = if (status.isSyncing) {
        stringResource(Res.string.lan_sync_status_syncing)
    } else {
        shortLastSyncedText(status.lastSyncedAtMillis, LocalUsesTwentyFourHourClock.current)
    }
    val connectionLabel = stringResource(
        when (status.connection) {
            SyncConnection.UP_TO_DATE -> Res.string.inbox_sync_up_to_date
            SyncConnection.CHANGES_WAITING -> Res.string.inbox_sync_changes_waiting
            SyncConnection.NOT_CONNECTED -> Res.string.inbox_sync_not_connected
        }
    )
    val connectionColor = status.connection.dotColor()
    InboxRowLayout(
        icon = icon,
        title = title,
        isTitleEmphasized = false,
        onClick = onClick,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(UNREAD_DOT_SIZE)
                            .background(connectionColor, CircleShape)
                            .semantics { contentDescription = connectionLabel }
                    )
                    Text(
                        text = syncTimeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        maxLines = 1
                    )
                }
                if (showsSyncNowButton) SyncNowButton(isSyncing = status.isSyncing, onClick = onSyncNow)
            }
        }
    ) {
        problemText?.let { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = if (status.connection == SyncConnection.NOT_CONNECTED) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                },
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
internal fun SyncConnection.dotColor(): Color = when (this) {
    SyncConnection.UP_TO_DATE -> SyncUpToDateColor
    SyncConnection.CHANGES_WAITING -> SyncChangesWaitingColor
    SyncConnection.NOT_CONNECTED -> MaterialTheme.colorScheme.error
}

@Composable
private fun shortLastSyncedText(epochMillis: Long?, usesTwentyFourHourClock: Boolean): String {
    if (epochMillis == null) return stringResource(Res.string.selfhost_never_synced)
    val timeZone = TimeZone.currentSystemDefault()
    val synced = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone)
    return if (synced.date == Clock.System.todayIn(timeZone)) {
        formatTimeOfDay(synced.hour, synced.minute, usesTwentyFourHourClock)
    } else {
        formatDate(synced.date, DateTextStyle.SHORT_MONTH_DAY)
    }
}

@Composable
private fun SyncNowButton(isSyncing: Boolean, onClick: () -> Unit) {
    val label = stringResource(Res.string.settings_sync_now)
    val rotationDegrees = if (isSyncing) {
        val spin by rememberInfiniteTransition().animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(durationMillis = SYNC_SPIN_MILLIS, easing = LinearEasing))
        )
        spin
    } else {
        0f
    }
    IconTooltip(text = label) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(x = SYNC_BUTTON_EDGE_OFFSET)
                .size(SYNC_BUTTON_SIZE)
                .clickable(
                    enabled = !isSyncing,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
        ) {
            Icon(
                painter = painterResource(Res.drawable.refresh_cw),
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(SYNC_BUTTON_ICON_SIZE)
                    .graphicsLayer { rotationZ = rotationDegrees }
            )
        }
    }
}

internal fun InboxSyncStatus.canSyncNowFromHere(): Boolean = when (this) {
    is InboxSyncStatus.OfLanSync -> !isDesktopPlatform
    is InboxSyncStatus.OfSelfHost -> true
}

@Composable
private fun selfHostProblemText(result: SelfHostSyncResult): String? = when (result) {
    is SelfHostSyncResult.Failure -> result.cause.message ?: stringResource(Res.string.inbox_self_host_sync_did_not_finish)
    is SelfHostSyncResult.Success -> pluralStringResource(Res.plurals.message_notes_not_synced, result.notesNotSynced, result.notesNotSynced)
    else -> null
}

internal fun syncStatusKey(status: InboxSyncStatus): String = when (status) {
    is InboxSyncStatus.OfLanSync -> "sync|lan"
    is InboxSyncStatus.OfSelfHost -> "sync|self_host"
}
