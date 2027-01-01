// The questions the account screens ask before signing devices out or deleting the account.
package com.emberr.presentation.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_do_not_sign_out
import emberr.shared.generated.resources.cloud_sign_out
import emberr.shared.generated.resources.cloud_sign_out_of_this_device_message
import emberr.shared.generated.resources.cloud_sign_out_of_this_device_title
import emberr.shared.generated.resources.cloud_sign_out_other_devices_button
import emberr.shared.generated.resources.cloud_sign_out_other_devices_message
import emberr.shared.generated.resources.cloud_sign_out_other_devices_title
import emberr.shared.generated.resources.common_cancel
import org.jetbrains.compose.resources.stringResource

/** Asks before this device signs out. */
@Composable
internal fun SignOutOfThisDeviceDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    ConfirmActionDialog(
        title = stringResource(Res.string.cloud_sign_out_of_this_device_title),
        message = stringResource(Res.string.cloud_sign_out_of_this_device_message),
        confirmText = stringResource(Res.string.cloud_sign_out),
        onDismiss = onDismiss,
        onConfirm = onConfirm
    )
}

/** Asks whether a reset password also signs out the other devices. */
@Composable
internal fun SignOutOtherDevicesDialog(onDismiss: () -> Unit, onAnswer: (signOutOtherDevices: Boolean) -> Unit) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.cloud_sign_out_other_devices_title)
    ) {
        DialogMessage(message = stringResource(Res.string.cloud_sign_out_other_devices_message))
        EmberrButtonPrimary(
            text = stringResource(Res.string.cloud_sign_out_other_devices_button),
            onClick = { onAnswer(true) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        EmberrButtonSecondary(
            text = stringResource(Res.string.cloud_do_not_sign_out),
            onClick = { onAnswer(false) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** A question with a cancel button and a confirm button. */
@Composable
internal fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    EmberrAlertDialog(onDismissRequest = onDismiss, title = title) {
        DialogMessage(message = message)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonPrimary(
                text = confirmText,
                onClick = onConfirm,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** The text of a dialog, with the gap above its buttons. */
@Composable
private fun DialogMessage(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
    )
    Spacer(Modifier.height(20.dp))
}
