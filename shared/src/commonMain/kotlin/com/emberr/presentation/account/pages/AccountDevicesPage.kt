// The account's devices page: this device and the other signed-in ones, which can be signed out with a tap.
package com.emberr.presentation.account.pages

import com.emberr.presentation.settings.sync.formatDateAndTime
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.cloud.api.CloudSession
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsRowIcon
import com.emberr.presentation.settings.components.SettingsRowLayout
import com.emberr.presentation.settings.components.SettingsRowTitle
import com.emberr.presentation.settings.components.SettingsWarningNotice
import com.emberr.presentation.account.CloudAccountScreenState
import com.emberr.presentation.account.CloudAccountViewModel
import com.emberr.presentation.account.ConfirmActionDialog
import com.emberr.presentation.account.HintText
import com.emberr.presentation.account.PageMessages
import com.emberr.presentation.account.SignOutOfThisDeviceDialog
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_last_used
import emberr.shared.generated.resources.cloud_loading_devices
import emberr.shared.generated.resources.cloud_other_devices
import emberr.shared.generated.resources.cloud_sign_out
import emberr.shared.generated.resources.cloud_sign_out_device_message
import emberr.shared.generated.resources.cloud_sign_out_device_title
import emberr.shared.generated.resources.cloud_tap_device_to_sign_out
import emberr.shared.generated.resources.cloud_this_device
import emberr.shared.generated.resources.tablet
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val MICROSECONDS_PER_MILLISECOND = 1_000L

/** Lists the signed-in devices and asks before signing one out. */
@Composable
internal fun AccountDevicesPage(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    var sessionToSignOut by remember { mutableStateOf<CloudSession?>(null) }
    val sessions = state.sessions
    val askToSignOut: (CloudSession) -> Unit = { session -> sessionToSignOut = session }

    Column(modifier = Modifier.fillMaxWidth()) {
        PageMessages(state = state)
        state.sessionsError?.let { message -> SettingsWarningNotice(message = message) }
        when {
            sessions != null -> DeviceGroups(sessions = sessions, isEnabled = !state.isWorking, onDeviceClick = askToSignOut)
            state.sessionsError == null -> HintText(
                text = stringResource(Res.string.cloud_loading_devices),
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp)
            )
        }
    }

    sessionToSignOut?.let { session ->
        SignOutDeviceDialog(
            session = session,
            onDismiss = { sessionToSignOut = null },
            onConfirm = {
                sessionToSignOut = null
                viewModel.signOutSession(session)
            }
        )
    }
}

/** This device in one card and the other devices in another. */
@Composable
private fun DeviceGroups(sessions: List<CloudSession>, isEnabled: Boolean, onDeviceClick: (CloudSession) -> Unit) {
    val thisDevice = sessions.filter { session -> session.isCurrent }
    val otherDevices = sessions.filterNot { session -> session.isCurrent }

    DeviceGroup(
        title = stringResource(Res.string.cloud_this_device),
        sessions = thisDevice,
        isEnabled = isEnabled,
        onDeviceClick = onDeviceClick
    )
    DeviceGroup(
        title = stringResource(Res.string.cloud_other_devices),
        sessions = otherDevices,
        isEnabled = isEnabled,
        onDeviceClick = onDeviceClick,
        footnote = stringResource(Res.string.cloud_tap_device_to_sign_out)
    )
}

/** A titled card of devices, or nothing when there are none. */
@Composable
private fun DeviceGroup(
    title: String,
    sessions: List<CloudSession>,
    isEnabled: Boolean,
    onDeviceClick: (CloudSession) -> Unit,
    footnote: String? = null
) {
    if (sessions.isEmpty()) return

    SettingsGroup(title = title, footnote = footnote) {
        sessions.forEachIndexed { index, session ->
            if (index > 0) SettingsDivider()
            DeviceRow(session = session, isEnabled = isEnabled, onClick = { onDeviceClick(session) })
        }
    }
}

/** One device with the time it was last used. */
@Composable
private fun DeviceRow(session: CloudSession, isEnabled: Boolean, onClick: () -> Unit) {
    val lastUsedAt = formatDateAndTime(
        session.lastUsedAtMicroseconds / MICROSECONDS_PER_MILLISECOND,
        LocalUsesTwentyFourHourClock.current
    )

    SettingsRowLayout(modifier = Modifier.clickable(enabled = isEnabled, onClick = onClick)) {
        SettingsRowIcon(icon = painterResource(Res.drawable.tablet))
        Spacer(modifier = Modifier.width(16.dp))
        SettingsRowTitle(
            title = session.deviceName,
            subtitle = stringResource(Res.string.cloud_last_used, lastUsedAt),
            modifier = Modifier.weight(1f)
        )
    }
}

/** Asks before signing out the picked device. */
@Composable
private fun SignOutDeviceDialog(session: CloudSession, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    if (session.isCurrent) {
        SignOutOfThisDeviceDialog(onDismiss = onDismiss, onConfirm = onConfirm)
        return
    }
    ConfirmActionDialog(
        title = stringResource(Res.string.cloud_sign_out_device_title),
        message = stringResource(Res.string.cloud_sign_out_device_message, session.deviceName),
        confirmText = stringResource(Res.string.cloud_sign_out),
        onDismiss = onDismiss,
        onConfirm = onConfirm
    )
}
