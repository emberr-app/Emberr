// Sign-up, login and the forgotten password as full-screen steps that look like the onboarding.
package com.emberr.presentation.account.signedout

import com.emberr.presentation.onboarding.FormMessageHeight
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.emberr.presentation.onboarding.OnboardingFlowBottomBar
import com.emberr.presentation.onboarding.OnboardingFlowScaffold
import com.emberr.presentation.onboarding.OnboardingLogoPlacement
import com.emberr.presentation.onboarding.OnboardingPanelTransition
import com.emberr.presentation.onboarding.OnboardingSecondaryButton
import com.emberr.presentation.account.CloudAccountScreenState
import com.emberr.presentation.account.CloudAccountStep
import com.emberr.presentation.account.CloudAccountViewModel
import com.emberr.presentation.account.SignOutOtherDevicesDialog
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_continue
import emberr.shared.generated.resources.cloud_create_account
import emberr.shared.generated.resources.cloud_log_in
import emberr.shared.generated.resources.cloud_not_now
import emberr.shared.generated.resources.cloud_please_wait
import emberr.shared.generated.resources.cloud_reset_password
import emberr.shared.generated.resources.cloud_send_code
import org.jetbrains.compose.resources.stringResource

/** What the main button of a step says and does. */
private class MainButton(val label: String, val isEnabled: Boolean, val onClick: () -> Unit)

/** Shows the current signed-out step with its statement, its fields and its button. */
@Composable
internal fun CloudSignedOutFlow(state: CloudAccountScreenState, viewModel: CloudAccountViewModel, onLeave: () -> Unit) {
    var lastPath by remember { mutableStateOf(SignedOutPath.SIGN_UP) }
    val path = signedOutPathOf(state.step) ?: lastPath
    var isAskingAboutOtherDevices by remember { mutableStateOf(false) }
    val askAboutOtherDevices: () -> Unit = { if (state.canSetNewPassword) isAskingAboutOtherDevices = true }

    // Remembers the path, so going back to the welcome step glides past the same lines.
    SideEffect { lastPath = path }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        OnboardingFlowScaffold(
            statements = signedOutStatements(path = path, email = state.email),
            currentStepIndex = path.steps.indexOf(state.step),
            showSkip = state.step == CloudAccountStep.WELCOME,
            onSkip = onLeave,
            skipLabel = stringResource(Res.string.cloud_not_now),
            onSwipeForward = null,
            onSwipeBackward = null,
            isPanelAForm = true,
            panel = {
                OnboardingPanelTransition(targetState = state.step, modifier = Modifier.fillMaxWidth()) { shownStep ->
                    SignedOutPanel(
                        step = shownStep,
                        state = state,
                        viewModel = viewModel,
                        onSubmitNewPassword = askAboutOtherDevices
                    )
                }
            },
            bottomBar = {
                SignedOutBottomBar(
                    state = state,
                    viewModel = viewModel,
                    mainButton = mainButtonOf(state, viewModel, onSubmitNewPassword = askAboutOtherDevices)
                )
            },
            logoPlacement = OnboardingLogoPlacement.BesideSkipOnDesktop
        )
    }

    if (isAskingAboutOtherDevices) {
        SignOutOtherDevicesDialog(
            onDismiss = { isAskingAboutOtherDevices = false },
            onAnswer = { signOutOtherDevices ->
                isAskingAboutOtherDevices = false
                viewModel.setNewPassword(logOutOtherDevices = signOutOtherDevices)
            }
        )
    }
}

/** The message of the step above its buttons; the welcome step also offers to log in. */
@Composable
private fun SignedOutBottomBar(state: CloudAccountScreenState, viewModel: CloudAccountViewModel, mainButton: MainButton) {
    Column(modifier = Modifier.fillMaxWidth()) {
        StepMessage(state = state)
        OnboardingFlowBottomBar(
            label = if (state.isWorking) stringResource(Res.string.cloud_please_wait) else mainButton.label,
            showBack = state.canGoBack,
            onBack = viewModel::goBack,
            onNext = mainButton.onClick,
            isEnabled = mainButton.isEnabled
        )
        AnimatedVisibility(visible = state.step == CloudAccountStep.WELCOME) {
            OnboardingSecondaryButton(
                label = stringResource(Res.string.cloud_log_in),
                isEnabled = state.canStartSignIn,
                onClick = viewModel::startLogIn
            )
        }
    }
}

/** Shows the step's message in a space that is always kept free. */
@Composable
private fun StepMessage(state: CloudAccountScreenState) {
    val otherSyncMethodMessage = if (state.step == CloudAccountStep.WELCOME) state.otherSyncMethodMessage else null
    val message = state.errorMessage ?: state.newCodeSentMessage ?: otherSyncMethodMessage
    val messageColor = if (state.errorMessage != null) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
    }

    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = FormMessageHeight).padding(bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = messageColor,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Picks the label and the action of the main button for the current step. */
@Composable
private fun mainButtonOf(
    state: CloudAccountScreenState,
    viewModel: CloudAccountViewModel,
    onSubmitNewPassword: () -> Unit
): MainButton = when (state.step) {
    CloudAccountStep.SIGN_UP_EMAIL ->
        MainButton(stringResource(Res.string.cloud_send_code), state.canSendCode, viewModel::sendSignupCode)
    CloudAccountStep.SIGN_UP_DETAILS ->
        MainButton(stringResource(Res.string.cloud_create_account), state.canCreateAccount, viewModel::createAccount)
    CloudAccountStep.SIGN_UP_RECOVERY_WORDS ->
        MainButton(stringResource(Res.string.cloud_continue), state.canFinishSignUp, viewModel::finishSignUp)
    CloudAccountStep.LOG_IN ->
        MainButton(stringResource(Res.string.cloud_log_in), state.canLogIn, viewModel::logIn)
    CloudAccountStep.RECOVERY_EMAIL ->
        MainButton(stringResource(Res.string.cloud_send_code), state.canSendCode, viewModel::sendRecoveryCode)
    CloudAccountStep.RECOVERY_WORDS ->
        MainButton(stringResource(Res.string.cloud_continue), state.canCheckRecoveryWords, viewModel::checkRecoveryWords)
    CloudAccountStep.RECOVERY_NEW_PASSWORD ->
        MainButton(stringResource(Res.string.cloud_reset_password), state.canSetNewPassword, onSubmitNewPassword)
    CloudAccountStep.WELCOME,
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
    CloudAccountStep.DELETE_ACCOUNT ->
        MainButton(stringResource(Res.string.cloud_create_account), state.canStartSignIn, viewModel::startSignUp)
}
