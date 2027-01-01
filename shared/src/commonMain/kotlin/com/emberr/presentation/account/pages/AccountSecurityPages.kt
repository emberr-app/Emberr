// The account's security page, and the pages that change the password or email, show the recovery words and delete the account.
package com.emberr.presentation.account.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.DeviceLockConfirmation
import com.emberr.domain.util.system.rememberDeviceLockPrompt
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.account.CheckboxRow
import com.emberr.presentation.account.CloudAccountScreenState
import com.emberr.presentation.account.CloudAccountViewModel
import com.emberr.presentation.account.CodeField
import com.emberr.presentation.account.ConfirmActionDialog
import com.emberr.presentation.account.EmailField
import com.emberr.presentation.account.ErrorText
import com.emberr.presentation.account.HintText
import com.emberr.presentation.account.NewPasswordFields
import com.emberr.presentation.account.PageMessages
import com.emberr.presentation.account.PasswordField
import com.emberr.presentation.account.RecoveryWords
import com.emberr.presentation.account.SwitchRow
import com.emberr.presentation.account.WorkingIndicator
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_change_email
import emberr.shared.generated.resources.cloud_change_email_hint
import emberr.shared.generated.resources.cloud_change_password
import emberr.shared.generated.resources.cloud_change_password_code_hint
import emberr.shared.generated.resources.cloud_clear_notes_on_this_device
import emberr.shared.generated.resources.cloud_code_sent_to
import emberr.shared.generated.resources.cloud_continue
import emberr.shared.generated.resources.cloud_delete_account
import emberr.shared.generated.resources.cloud_delete_account_message
import emberr.shared.generated.resources.cloud_delete_account_title
import emberr.shared.generated.resources.cloud_delete_account_warning
import emberr.shared.generated.resources.cloud_done
import emberr.shared.generated.resources.cloud_password
import emberr.shared.generated.resources.cloud_recovery_words
import emberr.shared.generated.resources.cloud_recovery_words_lock_description
import emberr.shared.generated.resources.cloud_recovery_words_password_hint
import emberr.shared.generated.resources.cloud_save_words_lead
import emberr.shared.generated.resources.cloud_send_code
import emberr.shared.generated.resources.cloud_send_new_code
import emberr.shared.generated.resources.cloud_sign_out_of_other_devices
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Lists the changes to the sign-in, the recovery words and deleting the account. */
@Composable
internal fun AccountSecurityPage(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    var isConfirmingDeletion by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        PageMessages(state = state)
        SettingsGroup(title = null) {
            SettingsActionRow(
                title = stringResource(Res.string.cloud_change_password),
                isEnabled = !state.isWorking,
                onClick = viewModel::startChangePassword
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(Res.string.cloud_change_email),
                isEnabled = !state.isWorking,
                onClick = viewModel::startChangeEmail
            )
        }
        SettingsGroup(title = null) {
            RecoveryWordsRow(isEnabled = !state.isWorking, viewModel = viewModel)
        }
        SettingsGroup(title = null) {
            SettingsActionRow(
                title = stringResource(Res.string.cloud_delete_account),
                isDestructive = true,
                isEnabled = !state.isWorking,
                onClick = { isConfirmingDeletion = true }
            )
        }
    }

    if (isConfirmingDeletion) {
        ConfirmActionDialog(
            title = stringResource(Res.string.cloud_delete_account_title),
            message = stringResource(Res.string.cloud_delete_account_message, state.signedInEmail),
            confirmText = stringResource(Res.string.cloud_send_code),
            onDismiss = { isConfirmingDeletion = false },
            onConfirm = {
                isConfirmingDeletion = false
                viewModel.sendDeleteAccountCode()
            }
        )
    }
}

/** Opens the recovery words after the screen lock, or after the password on devices without one. */
@Composable
private fun RecoveryWordsRow(isEnabled: Boolean, viewModel: CloudAccountViewModel) {
    val deviceLockPrompt = rememberDeviceLockPrompt()
    val coroutineScope = rememberCoroutineScope()
    val title = stringResource(Res.string.cloud_recovery_words)
    val lockDescription = stringResource(Res.string.cloud_recovery_words_lock_description)

    SettingsActionRow(
        title = title,
        isEnabled = isEnabled,
        onClick = {
            // Waits for the screen lock before showing the words.
            coroutineScope.launch {
                when (deviceLockPrompt.confirm(title = title, description = lockDescription)) {
                    DeviceLockConfirmation.CONFIRMED -> viewModel.showRecoveryWords()
                    DeviceLockConfirmation.NO_DEVICE_LOCK -> viewModel.askPasswordForRecoveryWords()
                    DeviceLockConfirmation.NOT_CONFIRMED -> Unit
                }
            }
        }
    )
}

/** Explains that a code is needed and sends it. */
@Composable
internal fun ChangePasswordPage(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    FormCard {
        HintText(text = stringResource(Res.string.cloud_change_password_code_hint, state.signedInEmail))
        FormActions(
            state = state,
            primaryText = stringResource(Res.string.cloud_send_code),
            isPrimaryEnabled = !state.isWorking,
            onPrimaryClick = viewModel::sendPasswordChangeCode
        )
    }
}

/** Asks for the code and the new password. */
@Composable
internal fun ChangePasswordCodePage(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    FormCard {
        HintText(text = stringResource(Res.string.cloud_code_sent_to, state.email))
        CodeField(code = state.code, onCodeChanged = viewModel::onCodeChanged)
        NewPasswordFields(state = state, viewModel = viewModel, onSubmit = viewModel::changePassword)
        SwitchRow(
            text = stringResource(Res.string.cloud_sign_out_of_other_devices),
            isOn = state.logOutOtherDevices,
            onChange = viewModel::onLogOutOtherDevicesChanged
        )
        FormActions(
            state = state,
            primaryText = stringResource(Res.string.cloud_change_password),
            isPrimaryEnabled = state.canChangePassword,
            onPrimaryClick = viewModel::changePassword,
            onSendNewCode = viewModel::sendPasswordChangeCode
        )
    }
}

/** Asks for the new email. */
@Composable
internal fun ChangeEmailPage(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    FormCard {
        HintText(text = stringResource(Res.string.cloud_change_email_hint))
        EmailField(email = state.email, onEmailChanged = viewModel::onEmailChanged, onSubmit = viewModel::sendChangeEmailCode)
        FormActions(
            state = state,
            primaryText = stringResource(Res.string.cloud_send_code),
            isPrimaryEnabled = state.canSendCode,
            onPrimaryClick = viewModel::sendChangeEmailCode
        )
    }
}

/** Asks for the code sent to the new email. */
@Composable
internal fun ChangeEmailCodePage(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    FormCard {
        HintText(text = stringResource(Res.string.cloud_code_sent_to, state.email))
        CodeField(code = state.code, onCodeChanged = viewModel::onCodeChanged, onSubmit = viewModel::changeEmail)
        FormActions(
            state = state,
            primaryText = stringResource(Res.string.cloud_change_email),
            isPrimaryEnabled = state.canChangeEmail,
            onPrimaryClick = viewModel::changeEmail,
            onSendNewCode = viewModel::sendChangeEmailCode
        )
    }
}

/** Asks for the password before showing the recovery words. */
@Composable
internal fun RecoveryWordsPasswordPage(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    FormCard {
        HintText(text = stringResource(Res.string.cloud_recovery_words_password_hint))
        PasswordField(
            password = state.password,
            onPasswordChanged = viewModel::onPasswordChanged,
            placeholder = stringResource(Res.string.cloud_password),
            onSubmit = viewModel::showRecoveryWordsAfterPasswordCheck
        )
        FormActions(
            state = state,
            primaryText = stringResource(Res.string.cloud_continue),
            isPrimaryEnabled = state.canCheckPassword,
            onPrimaryClick = viewModel::showRecoveryWordsAfterPasswordCheck
        )
    }
}

/** Shows the recovery words. */
@Composable
internal fun ShowRecoveryWordsPage(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    FormCard {
        HintText(text = stringResource(Res.string.cloud_save_words_lead))
        RecoveryWords(words = state.recoveryWordsToShow)
        EmberrButtonPrimary(
            text = stringResource(Res.string.cloud_done),
            onClick = viewModel::goBack,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Asks for the code and the password before the account is deleted. */
@Composable
internal fun DeleteAccountPage(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    FormCard {
        HintText(text = stringResource(Res.string.cloud_code_sent_to, state.email))
        CodeField(code = state.code, onCodeChanged = viewModel::onCodeChanged)
        PasswordField(
            password = state.password,
            onPasswordChanged = viewModel::onPasswordChanged,
            placeholder = stringResource(Res.string.cloud_password),
            onSubmit = viewModel::deleteAccount
        )
        CheckboxRow(
            text = stringResource(Res.string.cloud_clear_notes_on_this_device),
            isChecked = state.clearNotesOnThisDevice,
            onCheckedChange = viewModel::onClearNotesOnThisDeviceChanged
        )
        ErrorText(message = stringResource(Res.string.cloud_delete_account_warning))
        FormActions(
            state = state,
            primaryText = stringResource(Res.string.cloud_delete_account),
            isPrimaryEnabled = state.canDeleteAccount,
            onPrimaryClick = viewModel::deleteAccount,
            onSendNewCode = viewModel::sendDeleteAccountCode
        )
    }
}

/** A card that stacks fields and buttons with even gaps. */
@Composable
private fun FormCard(content: @Composable ColumnScope.() -> Unit) {
    SettingsGroup(title = null) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/** The message of the last action, the main button, and a button for another code where one was sent. */
@Composable
private fun FormActions(
    state: CloudAccountScreenState,
    primaryText: String,
    isPrimaryEnabled: Boolean,
    onPrimaryClick: () -> Unit,
    onSendNewCode: (() -> Unit)? = null
) {
    state.errorMessage?.let { message -> ErrorText(message = message) }
    state.newCodeSentMessage?.let { message -> HintText(text = message) }
    EmberrButtonPrimary(
        text = primaryText,
        onClick = onPrimaryClick,
        enabled = isPrimaryEnabled,
        modifier = Modifier.fillMaxWidth()
    )
    if (state.isWorking) WorkingIndicator()
    if (onSendNewCode != null) {
        EmberrButtonSecondary(
            text = stringResource(Res.string.cloud_send_new_code),
            onClick = onSendNewCode,
            enabled = !state.isWorking,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
