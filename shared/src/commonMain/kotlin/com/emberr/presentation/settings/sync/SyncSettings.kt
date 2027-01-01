// Sync settings section: picking the sync method, the network LAN sync uses, and the LAN sync rows.
package com.emberr.presentation.settings.sync

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emberr.domain.selfhost.sync.SelfHostSyncNetwork
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.controls.EmberrTextField
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.check
import emberr.shared.generated.resources.cloud_account
import emberr.shared.generated.resources.settings_cloud_log_in
import emberr.shared.generated.resources.settings_emberr_cloud
import emberr.shared.generated.resources.settings_group_advanced
import emberr.shared.generated.resources.settings_group_lan_sync
import emberr.shared.generated.resources.settings_group_network
import emberr.shared.generated.resources.settings_lan_sync_paired_desktop
import emberr.shared.generated.resources.settings_pair_mobile_device
import emberr.shared.generated.resources.settings_pair_with_desktop
import emberr.shared.generated.resources.settings_self_host
import emberr.shared.generated.resources.settings_self_host_server_settings
import emberr.shared.generated.resources.settings_self_host_set_up
import emberr.shared.generated.resources.settings_sync_network_both
import emberr.shared.generated.resources.settings_sync_network_data_only
import emberr.shared.generated.resources.settings_sync_network_hint
import emberr.shared.generated.resources.settings_sync_network_wifi_only
import emberr.shared.generated.resources.settings_sync_now
import emberr.shared.generated.resources.settings_sync_port
import emberr.shared.generated.resources.settings_sync_port_hint
import emberr.shared.generated.resources.settings_sync_with
import emberr.shared.generated.resources.settings_sync_with_footnote
import emberr.shared.generated.resources.settings_unpair_from_desktop
import emberr.shared.generated.resources.settings_unpair_from_mobile_device
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsCardCornerRadius
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsRowLayout
import com.emberr.presentation.settings.components.SettingsRowMinHeight
import com.emberr.presentation.settings.components.SettingsRowTitle
import com.emberr.presentation.settings.components.SettingsSegmentedOptions
import com.emberr.presentation.settings.components.SettingsWarningNotice
import com.emberr.presentation.settings.components.settingsCardColor

private val SyncNetworkLabels = listOf(
    SelfHostSyncNetwork.WIFI_AND_MOBILE_DATA to Res.string.settings_sync_network_both,
    SelfHostSyncNetwork.WIFI_ONLY to Res.string.settings_sync_network_wifi_only,
    SelfHostSyncNetwork.MOBILE_DATA_ONLY to Res.string.settings_sync_network_data_only
)

/** The ways a device can sync, in the order Settings lists them. */
internal enum class SyncMethod(val titleResource: StringResource) {
    LAN_SYNC(Res.string.settings_group_lan_sync),
    SELF_HOST(Res.string.settings_self_host),
    EMBERR_CLOUD(Res.string.settings_emberr_cloud)
}

/** Lets the user pick a sync method and shows the rows of the picked one; Emberr Cloud is listed only where it is available. */
@Composable
internal fun SyncSettingsSection(
    isCloudAvailable: Boolean,
    shownSyncMethod: SyncMethod,
    onSyncMethodPicked: (SyncMethod) -> Unit,
    isPaired: Boolean,
    isSelfHostConnected: Boolean,
    isSignedInToCloud: Boolean,
    syncNetwork: SelfHostSyncNetwork,
    onSyncNetworkSelected: (SelfHostSyncNetwork) -> Unit,
    syncStatus: String,
    lastSyncSummary: String,
    serverUnavailableReason: String?,
    syncPortInput: String,
    onSyncPortChange: (String) -> Unit,
    onOpenSelfHostSetup: () -> Unit,
    onOpenEmberrCloud: () -> Unit,
    onSyncNow: () -> Unit,
    onPairMobileDevice: () -> Unit,
    onPairWithDesktop: () -> Unit,
    onUnpair: () -> Unit
) {
    val shownSyncMethods = SyncMethod.entries.filter { method -> isCloudAvailable || method != SyncMethod.EMBERR_CLOUD }

    SettingsGroup(
        title = stringResource(Res.string.settings_sync_with),
        footnote = stringResource(Res.string.settings_sync_with_footnote)
    ) {
        shownSyncMethods.forEachIndexed { index, method ->
            if (index > 0) SettingsDivider()
            SyncMethodRow(
                title = stringResource(method.titleResource),
                isSelected = method == shownSyncMethod,
                onClick = { onSyncMethodPicked(method) }
            )
        }
    }

    when (shownSyncMethod) {
        SyncMethod.LAN_SYNC -> LanSyncSettings(
            isPaired = isPaired,
            syncStatus = syncStatus,
            lastSyncSummary = lastSyncSummary,
            serverUnavailableReason = serverUnavailableReason,
            syncPortInput = syncPortInput,
            onSyncPortChange = onSyncPortChange,
            onSyncNow = onSyncNow,
            onPairMobileDevice = onPairMobileDevice,
            onPairWithDesktop = onPairWithDesktop,
            onUnpair = onUnpair
        )

        SyncMethod.SELF_HOST -> SyncServiceSettings(
            actionTitle = if (isSelfHostConnected) {
                stringResource(Res.string.settings_self_host_server_settings)
            } else {
                stringResource(Res.string.settings_self_host_set_up)
            },
            onActionClick = onOpenSelfHostSetup,
            syncNetwork = syncNetwork,
            onSyncNetworkSelected = onSyncNetworkSelected
        )

        SyncMethod.EMBERR_CLOUD -> SyncServiceSettings(
            actionTitle = if (isSignedInToCloud) {
                stringResource(Res.string.cloud_account)
            } else {
                stringResource(Res.string.settings_cloud_log_in)
            },
            onActionClick = onOpenEmberrCloud,
            syncNetwork = syncNetwork,
            onSyncNetworkSelected = onSyncNetworkSelected
        )
    }
}

@Composable
private fun SyncServiceSettings(
    actionTitle: String,
    onActionClick: () -> Unit,
    syncNetwork: SelfHostSyncNetwork,
    onSyncNetworkSelected: (SelfHostSyncNetwork) -> Unit
) {
    SettingsGroup(title = null) {
        SettingsActionRow(title = actionTitle, onClick = onActionClick)
    }
    SyncNetworkSettings(syncNetwork = syncNetwork, onSyncNetworkSelected = onSyncNetworkSelected)
}

@Composable
private fun SyncMethodRow(title: String, isSelected: Boolean, onClick: () -> Unit) {
    SettingsRowLayout(
        modifier = Modifier.selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
    ) {
        SettingsRowTitle(title = title, subtitle = null, modifier = Modifier.weight(1f))
        if (isSelected) {
            Icon(
                painterResource(Res.drawable.check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SyncNetworkSettings(
    syncNetwork: SelfHostSyncNetwork,
    onSyncNetworkSelected: (SelfHostSyncNetwork) -> Unit
) {
    if (isDesktopPlatform) return

    SettingsGroup(
        title = stringResource(Res.string.settings_group_network),
        cardColor = Color.Transparent,
        footnote = stringResource(Res.string.settings_sync_network_hint)
    ) {
        SettingsSegmentedOptions(
            options = SyncNetworkLabels.map { it.first },
            selectedOption = syncNetwork,
            optionLabel = { network -> stringResource(SyncNetworkLabels.first { it.first == network }.second) },
            onOptionSelected = onSyncNetworkSelected,
            containerColor = settingsCardColor(),
            cornerRadius = SettingsCardCornerRadius,
            modifier = Modifier.height(SettingsRowMinHeight)
        )
    }
}

@Composable
private fun LanSyncSettings(
    isPaired: Boolean,
    syncStatus: String,
    lastSyncSummary: String,
    serverUnavailableReason: String?,
    syncPortInput: String,
    onSyncPortChange: (String) -> Unit,
    onSyncNow: () -> Unit,
    onPairMobileDevice: () -> Unit,
    onPairWithDesktop: () -> Unit,
    onUnpair: () -> Unit
) {
    when {
        isPaired && isDesktopPlatform -> SettingsGroup(title = null) {
            if (serverUnavailableReason != null) {
                SettingsWarningNotice(message = serverUnavailableReason)
            }
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
                Text(
                    text = stringResource(Res.string.settings_lan_sync_paired_desktop),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                )
                Text(
                    text = lastSyncSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(Res.string.settings_unpair_from_mobile_device),
                isDestructive = true,
                onClick = onUnpair
            )
        }

        isPaired -> {
            SettingsGroup(title = null, footnote = lastSyncSummary) {
                SettingsActionRow(
                    title = stringResource(Res.string.settings_sync_now),
                    trailingLabel = syncStatus,
                    onClick = onSyncNow
                )
            }
            SettingsGroup(title = null) {
                SettingsActionRow(
                    title = stringResource(Res.string.settings_unpair_from_desktop),
                    isDestructive = true,
                    onClick = onUnpair
                )
            }
        }

        isDesktopPlatform -> {
            SettingsGroup(title = null) {
                if (serverUnavailableReason != null) {
                    SettingsWarningNotice(message = serverUnavailableReason)
                }
                SettingsActionRow(
                    title = stringResource(Res.string.settings_pair_mobile_device),
                    onClick = onPairMobileDevice
                )
            }
            SettingsGroup(
                title = stringResource(Res.string.settings_group_advanced),
                footnote = stringResource(Res.string.settings_sync_port_hint)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = stringResource(Res.string.settings_sync_port),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.height(8.dp))
                    EmberrTextField(
                        value = syncPortInput,
                        onValueChange = onSyncPortChange,
                        placeholder = "8080",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        else -> SettingsGroup(title = null) {
            SettingsActionRow(
                title = stringResource(Res.string.settings_pair_with_desktop),
                onClick = onPairWithDesktop
            )
        }
    }
}
