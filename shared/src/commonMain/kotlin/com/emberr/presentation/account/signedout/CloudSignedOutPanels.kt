// The fields between the statement and the button of each sign-up, login and forgotten-password step.
package com.emberr.presentation.account.signedout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emberr.presentation.account.CheckboxRow
import com.emberr.presentation.account.CloudAccountScreenState
import com.emberr.presentation.account.CloudAccountStep
import com.emberr.presentation.account.CloudAccountViewModel
import com.emberr.presentation.account.CodeField
import com.emberr.presentation.account.EmailField
import com.emberr.presentation.account.ErrorText
import com.emberr.presentation.account.NewPasswordFields
import com.emberr.presentation.account.PasswordField
import com.emberr.presentation.account.RecoveryWords
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.controls.EmberrTextField
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_forgot_password
import emberr.shared.generated.resources.cloud_password
import emberr.shared.generated.resources.cloud_recovery_words_placeholder
import emberr.shared.generated.resources.cloud_recovery_words_saved_checkbox
import emberr.shared.generated.resources.cloud_send_new_code
import emberr.shared.generated.resources.cloud_server_address
import emberr.shared.generated.resources.common_save
import org.jetbrains.compose.resources.stringResource

private val RecoveryWordsFieldMinHeight = 140.dp

/** Shows the fields of the given step, scrolling when they don't fit. */
@Composable
internal fun SignedOutPanel(
    step: CloudAccountStep,
    state: CloudAccountScreenState,
    viewModel: CloudAccountViewModel,
    onSubmitNewPassword: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (step) {
            CloudAccountStep.WELCOME -> if (state.isServerAddressShown) ServerAddressPanel(state, viewModel)
            CloudAccountStep.SIGN_UP_EMAIL -> EmailField(
                email = state.email,
                onEmailChanged = viewModel::onEmailChanged,
                onSubmit = viewModel::sendSignupCode
            )
            CloudAccountStep.SIGN_UP_DETAILS -> SignUpDetailsPanel(state, viewModel)
            CloudAccountStep.SIGN_UP_RECOVERY_WORDS -> SignUpRecoveryWordsPanel(state, viewModel)
            CloudAccountStep.LOG_IN -> LogInPanel(state, viewModel)
            CloudAccountStep.RECOVERY_EMAIL -> EmailField(
                email = state.email,
                onEmailChanged = viewModel::onEmailChanged,
                onSubmit = viewModel::sendRecoveryCode
            )
            CloudAccountStep.RECOVERY_WORDS -> EnterRecoveryWordsPanel(state, viewModel)
            CloudAccountStep.RECOVERY_NEW_PASSWORD -> NewPasswordFields(
                state = state,
                viewModel = viewModel,
                onSubmit = onSubmitNewPassword
            )
            CloudAccountStep.LOADING,
            CloudAccountStep.SIGNED_IN,
            CloudAccountStep.SYNC,
            CloudAccountStep.DEVICES,
            CloudAccountStep.SECURITY,
            CloudAccountStep.CHANGE_PASSWORD,
            CloudAccountStep.CHANGE_PASSWORD_CODE,
            CloudAccountStep.CHANGE_EMAIL,
            CloudAccountStep.CHANGE_EMAIL_CODE,
            CloudAccountStep.RECOVERY_WORDS_PASSWORD,
            CloudAccountStep.SHOW_RECOVERY_WORDS,
            CloudAccountStep.DELETE_ACCOUNT -> Unit
        }
    }
}

/** The server to use, for debug builds. */
@Composable
private fun ServerAddressPanel(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    EmberrTextField(
        value = state.serverAddressInput,
        onValueChange = viewModel::onServerAddressChanged,
        placeholder = stringResource(Res.string.cloud_server_address),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth(),
        onSubmit = viewModel::saveServerAddress
    )
    state.serverAddressError?.let { message -> ErrorText(message = stringResource(message)) }
    EmberrButtonSecondary(
        text = stringResource(Res.string.common_save),
        onClick = viewModel::saveServerAddress,
        enabled = !state.isWorking,
        modifier = Modifier.fillMaxWidth()
    )
}

/** The email code and the password of the new account. */
@Composable
private fun ColumnScope.SignUpDetailsPanel(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    CodeField(code = state.code, onCodeChanged = viewModel::onCodeChanged)
    NewPasswordFields(state = state, viewModel = viewModel, onSubmit = viewModel::createAccount)
    StepLink(
        text = stringResource(Res.string.cloud_send_new_code),
        isEnabled = !state.isWorking,
        onClick = viewModel::sendSignupCode
    )
}

/** The recovery words of the new account, with the tick that says they are saved. */
@Composable
private fun SignUpRecoveryWordsPanel(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    RecoveryWords(words = state.newRecoveryWords)
    CheckboxRow(
        text = stringResource(Res.string.cloud_recovery_words_saved_checkbox),
        isChecked = state.hasSavedRecoveryWords,
        onCheckedChange = viewModel::onSavedRecoveryWordsChanged
    )
}

/** The email and the password of the account. */
@Composable
private fun ColumnScope.LogInPanel(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    EmailField(email = state.email, onEmailChanged = viewModel::onEmailChanged, onSubmit = viewModel::logIn)
    PasswordField(
        password = state.password,
        onPasswordChanged = viewModel::onPasswordChanged,
        placeholder = stringResource(Res.string.cloud_password),
        onSubmit = viewModel::logIn
    )
    StepLink(
        text = stringResource(Res.string.cloud_forgot_password),
        isEnabled = !state.isWorking,
        onClick = viewModel::startRecovery
    )
}

/** The email code and the saved recovery words. */
@Composable
private fun ColumnScope.EnterRecoveryWordsPanel(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    CodeField(code = state.code, onCodeChanged = viewModel::onCodeChanged)
    EmberrTextField(
        value = state.recoveryWordsInput,
        onValueChange = viewModel::onRecoveryWordsChanged,
        placeholder = stringResource(Res.string.cloud_recovery_words_placeholder),
        singleLine = false,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().heightIn(min = RecoveryWordsFieldMinHeight)
    )
    StepLink(
        text = stringResource(Res.string.cloud_send_new_code),
        isEnabled = !state.isWorking,
        onClick = viewModel::sendRecoveryCode
    )
}

/** A small text button under the fields. */
@Composable
private fun ColumnScope.StepLink(text: String, isEnabled: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = isEnabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}
