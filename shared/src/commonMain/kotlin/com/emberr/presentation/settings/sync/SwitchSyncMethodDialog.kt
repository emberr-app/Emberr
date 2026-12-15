package com.emberr.presentation.settings.sync

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_sign_out
import emberr.shared.generated.resources.cloud_sign_out_of_this_device_message
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.selfhost_disconnect
import emberr.shared.generated.resources.selfhost_disconnect_message
import emberr.shared.generated.resources.settings_switch_sync_title
import emberr.shared.generated.resources.settings_unpair
import emberr.shared.generated.resources.settings_unpair_dialog_message_desktop
import emberr.shared.generated.resources.settings_unpair_dialog_message_phone
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SwitchSyncMethodDialog(
    currentMethod: SyncMethod,
    newMethod: SyncMethod,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_switch_sync_title, stringResource(newMethod.titleResource))
    ) {
        Text(
            text = when (currentMethod) {
                SyncMethod.LAN_SYNC -> if (isDesktopPlatform) {
                    stringResource(Res.string.settings_unpair_dialog_message_desktop)
                } else {
                    stringResource(Res.string.settings_unpair_dialog_message_phone)
                }
                SyncMethod.SELF_HOST -> stringResource(Res.string.selfhost_disconnect_message)
                SyncMethod.EMBERR_CLOUD -> stringResource(Res.string.cloud_sign_out_of_this_device_message)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonPrimary(
                text = when (currentMethod) {
                    SyncMethod.LAN_SYNC -> stringResource(Res.string.settings_unpair)
                    SyncMethod.SELF_HOST -> stringResource(Res.string.selfhost_disconnect)
                    SyncMethod.EMBERR_CLOUD -> stringResource(Res.string.cloud_sign_out)
                },
                onClick = onConfirm,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
