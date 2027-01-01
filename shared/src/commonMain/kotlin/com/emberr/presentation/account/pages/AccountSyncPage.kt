// The account's sync page: how the last sync went, the photos and files, and which network is used.
package com.emberr.presentation.account.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.sync.SyncNetworkSettings
import com.emberr.presentation.account.CloudAccountScreenState
import com.emberr.presentation.account.CloudAccountViewModel
import com.emberr.presentation.account.ErrorText
import com.emberr.presentation.account.HintText
import com.emberr.presentation.account.asText
import com.emberr.presentation.account.text
import com.emberr.presentation.settings.sync.formatLastSynced
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.check
import emberr.shared.generated.resources.cloud_sync_explanation
import emberr.shared.generated.resources.cloud_sync_now
import emberr.shared.generated.resources.cloud_syncing
import emberr.shared.generated.resources.cloud_up_to_date
import emberr.shared.generated.resources.transfer_h
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Shows the sync status with its button, the media files and the network choice. */
@Composable
internal fun AccountSyncPage(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsGroup(title = null) {
            SyncCardContent {
                SyncStatusLine(state = state)
                state.syncProblemMessage?.let { message -> ErrorText(message = message.asText()) }
                EmberrButtonPrimary(
                    text = stringResource(Res.string.cloud_sync_now),
                    onClick = viewModel::syncNow,
                    enabled = !state.syncStatus.isSyncing,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (state.hasMediaDetails) {
            SettingsGroup(title = null) {
                SyncCardContent { MediaDetails(state = state) }
            }
        }
        SyncNetworkSettings(
            syncNetwork = state.syncNetwork,
            onSyncNetworkSelected = viewModel::setSyncNetwork,
            footnote = null
        )
    }
}

/** Stacks the lines of a card with even gaps. */
@Composable
private fun SyncCardContent(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

/** Says whether everything is synced and when that was. */
@Composable
private fun SyncStatusLine(state: CloudAccountScreenState) {
    val lastSyncedAtMillis = state.syncStatus.lastSyncedAtMillis
    val lastSyncedText = formatLastSynced(lastSyncedAtMillis, LocalUsesTwentyFourHourClock.current)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(if (state.isSyncUpToDate) Res.drawable.check else Res.drawable.transfer_h),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            when {
                state.syncStatus.isSyncing -> StatusTitle(text = stringResource(Res.string.cloud_syncing))
                state.isSyncUpToDate -> {
                    StatusTitle(text = stringResource(Res.string.cloud_up_to_date))
                    HintText(text = lastSyncedText)
                }
                else -> {
                    StatusTitle(text = lastSyncedText)
                    if (lastSyncedAtMillis == null) HintText(text = stringResource(Res.string.cloud_sync_explanation))
                }
            }
        }
    }
}

/** The larger line of the sync status. */
@Composable
private fun StatusTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
}
