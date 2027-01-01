// The fields, small texts and recovery words that the account pages and the sign-up and login steps share.
package com.emberr.presentation.account

import com.emberr.presentation.settings.components.SettingsWarningNotice
import com.emberr.ui.theme.StrongPasswordColor
import com.emberr.ui.theme.ModeratePasswordColor
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.domain.cloud.account.CloudPasswordStrength
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.components.controls.EmberrSwitch
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.controls.EmberrTextFieldIconButton
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_code_placeholder
import emberr.shared.generated.resources.cloud_confirm_password
import emberr.shared.generated.resources.cloud_copy_words
import emberr.shared.generated.resources.cloud_email
import emberr.shared.generated.resources.cloud_hide_password
import emberr.shared.generated.resources.cloud_password
import emberr.shared.generated.resources.cloud_password_strength_moderate
import emberr.shared.generated.resources.cloud_password_strength_strong
import emberr.shared.generated.resources.cloud_password_strength_weak
import emberr.shared.generated.resources.cloud_passwords_do_not_match
import emberr.shared.generated.resources.cloud_please_wait
import emberr.shared.generated.resources.cloud_recovery_words_copied
import emberr.shared.generated.resources.cloud_show_password
import emberr.shared.generated.resources.eye_closed
import emberr.shared.generated.resources.eye_open
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val PasswordStatusLineHeight = 24.sp

/** The field for an email address. */
@Composable
internal fun EmailField(email: String, onEmailChanged: (String) -> Unit, onSubmit: () -> Unit) {
    EmberrTextField(
        value = email,
        onValueChange = onEmailChanged,
        placeholder = stringResource(Res.string.cloud_email),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
        onSubmit = onSubmit
    )
}

/** The field for the code from the email. */
@Composable
internal fun CodeField(code: String, onCodeChanged: (String) -> Unit, onSubmit: (() -> Unit)? = null) {
    EmberrTextField(
        value = code,
        onValueChange = onCodeChanged,
        placeholder = stringResource(Res.string.cloud_code_placeholder),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
        onSubmit = onSubmit
    )
}

/** The fields for a new password and its repetition, with the strength and a note when they differ. */
@Composable
internal fun NewPasswordFields(state: CloudAccountScreenState, viewModel: CloudAccountViewModel, onSubmit: () -> Unit) {
    PasswordField(
        password = state.password,
        onPasswordChanged = viewModel::onPasswordChanged,
        placeholder = stringResource(Res.string.cloud_password),
        onSubmit = onSubmit
    )
    PasswordField(
        password = state.passwordAgain,
        onPasswordChanged = viewModel::onPasswordAgainChanged,
        placeholder = stringResource(Res.string.cloud_confirm_password),
        onSubmit = onSubmit
    )
    NewPasswordStatus(state = state)
}

/** A password field with an eye button that shows what was typed. */
@Composable
internal fun PasswordField(
    password: String,
    onPasswordChanged: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit
) {
    var isPasswordVisible by remember { mutableStateOf(false) }
    val passwordVisibilityLabel =
        if (isPasswordVisible) stringResource(Res.string.cloud_hide_password) else stringResource(Res.string.cloud_show_password)

    EmberrTextField(
        value = password,
        onValueChange = onPasswordChanged,
        placeholder = placeholder,
        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconTooltip(text = passwordVisibilityLabel) {
                EmberrTextFieldIconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                    Icon(
                        painter = painterResource(if (isPasswordVisible) Res.drawable.eye_closed else Res.drawable.eye_open),
                        contentDescription = passwordVisibilityLabel,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        onSubmit = onSubmit
    )
}

/** One line for the strength or a mismatch; it keeps its height while empty, so typing moves nothing. */
@Composable
private fun NewPasswordStatus(state: CloudAccountScreenState) {
    val isMismatchShown = state.passwordAgain.isNotEmpty() && !state.doPasswordsMatch
    val text = when {
        isMismatchShown -> stringResource(Res.string.cloud_passwords_do_not_match)
        state.isPasswordStrengthShown -> passwordStrengthText(state.passwordStrength)
        else -> ""
    }
    val statusHeight = with(LocalDensity.current) { PasswordStatusLineHeight.toDp() }
    val color = if (isMismatchShown) MaterialTheme.colorScheme.error else passwordStrengthColor(state.passwordStrength)

    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = color,
        maxLines = 1,
        autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall),
        modifier = Modifier.fillMaxWidth().heightIn(min = statusHeight)
    )
}

/** Names the strength of a password. */
@Composable
private fun passwordStrengthText(strength: CloudPasswordStrength): String = when (strength) {
    CloudPasswordStrength.WEAK -> stringResource(Res.string.cloud_password_strength_weak)
    CloudPasswordStrength.MODERATE -> stringResource(Res.string.cloud_password_strength_moderate)
    CloudPasswordStrength.STRONG -> stringResource(Res.string.cloud_password_strength_strong)
}

/** The color that goes with the strength of a password. */
@Composable
private fun passwordStrengthColor(strength: CloudPasswordStrength): Color = when (strength) {
    CloudPasswordStrength.WEAK -> MaterialTheme.colorScheme.error
    CloudPasswordStrength.MODERATE -> ModeratePasswordColor
    CloudPasswordStrength.STRONG -> StrongPasswordColor
}

/** The recovery words as one paragraph, with a copy button below. */
@Composable
internal fun RecoveryWords(words: String) {
    Text(
        text = words,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth()
    )
    CopyRecoveryWordsButton(words = words)
}

/** Copies the recovery words and says so. */
@Composable
private fun CopyRecoveryWordsButton(words: String) {
    val clipboardManager = LocalClipboardManager.current
    val copiedMessage = stringResource(Res.string.cloud_recovery_words_copied)

    EmberrButtonSecondary(
        text = stringResource(Res.string.cloud_copy_words),
        onClick = {
            clipboardManager.setText(AnnotatedString(words))
            showNativeToast(copiedMessage)
        },
        modifier = Modifier.fillMaxWidth()
    )
}

/** A checkbox with its text; the whole row can be tapped. */
@Composable
internal fun CheckboxRow(text: String, isChecked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!isChecked) }.padding(vertical = 4.dp)
    ) {
        EmberrCheckbox(checked = isChecked, onCheckedChange = onCheckedChange)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** A switch with its text; the whole row can be tapped. */
@Composable
internal fun SwitchRow(text: String, isOn: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onChange(!isOn) }.padding(vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        EmberrSwitch(isOn = isOn)
    }
}

/** A small faded line. */
@Composable
internal fun HintText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = modifier
    )
}

/** A small red line for something that went wrong. */
@Composable
internal fun ErrorText(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error
    )
}

/** A small spinner that says an action is running. */
@Composable
internal fun WorkingIndicator(modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        HintText(text = stringResource(Res.string.cloud_please_wait))
    }
}

/** The error of the last action and the sign that one is running, above the cards of a page. */
@Composable
internal fun PageMessages(state: CloudAccountScreenState) {
    state.errorMessage?.let { message -> SettingsWarningNotice(message = message) }
    if (state.isWorking) WorkingIndicator(modifier = Modifier.padding(start = 32.dp, top = 12.dp))
}
