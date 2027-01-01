// The big lines of the sign-up, login and forgotten-password steps, in the order they glide past.
package com.emberr.presentation.account.signedout

import androidx.compose.runtime.Composable
import com.emberr.presentation.onboarding.OnboardingStep
import com.emberr.presentation.account.CloudAccountStep
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_code_sent_to
import emberr.shared.generated.resources.cloud_email_headline
import emberr.shared.generated.resources.cloud_enter_words_headline
import emberr.shared.generated.resources.cloud_log_in_headline
import emberr.shared.generated.resources.cloud_log_in_lead
import emberr.shared.generated.resources.cloud_new_password_headline
import emberr.shared.generated.resources.cloud_new_password_lead
import emberr.shared.generated.resources.cloud_password_headline
import emberr.shared.generated.resources.cloud_reset_headline
import emberr.shared.generated.resources.cloud_reset_lead
import emberr.shared.generated.resources.cloud_save_words_headline
import emberr.shared.generated.resources.cloud_save_words_lead
import emberr.shared.generated.resources.cloud_sign_up_lead
import emberr.shared.generated.resources.cloud_welcome_headline
import emberr.shared.generated.resources.cloud_welcome_lead
import emberr.shared.generated.resources.lock
import emberr.shared.generated.resources.lock_password
import emberr.shared.generated.resources.mail
import emberr.shared.generated.resources.transfer_h
import emberr.shared.generated.resources.user2
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The two ways through the steps; both lists are equally long because the statement stack measures a fixed number of lines. */
internal enum class SignedOutPath(val steps: List<CloudAccountStep>) {
    SIGN_UP(
        listOf(
            CloudAccountStep.WELCOME,
            CloudAccountStep.SIGN_UP_EMAIL,
            CloudAccountStep.SIGN_UP_DETAILS,
            CloudAccountStep.SIGN_UP_RECOVERY_WORDS,
            CloudAccountStep.SIGN_UP_RECOVERY_WORDS
        )
    ),
    LOG_IN(
        listOf(
            CloudAccountStep.WELCOME,
            CloudAccountStep.LOG_IN,
            CloudAccountStep.RECOVERY_EMAIL,
            CloudAccountStep.RECOVERY_WORDS,
            CloudAccountStep.RECOVERY_NEW_PASSWORD
        )
    )
}

/** The path a step belongs to, or null for the welcome step that both paths share. */
internal fun signedOutPathOf(step: CloudAccountStep): SignedOutPath? {
    if (step == CloudAccountStep.WELCOME) return null
    return SignedOutPath.entries.firstOrNull { path -> step in path.steps }
}

/** The statements of every step on the path. */
@Composable
internal fun signedOutStatements(path: SignedOutPath, email: String): List<OnboardingStep> =
    path.steps.map { step -> signedOutStatement(step, email) }

/** The icon, the small line and the headline of one step. */
@Composable
private fun signedOutStatement(step: CloudAccountStep, email: String): OnboardingStep = when (step) {
    CloudAccountStep.SIGN_UP_EMAIL ->
        statement(Res.drawable.mail, stringResource(Res.string.cloud_sign_up_lead), Res.string.cloud_email_headline)
    CloudAccountStep.SIGN_UP_DETAILS ->
        statement(Res.drawable.lock, stringResource(Res.string.cloud_code_sent_to, email), Res.string.cloud_password_headline)
    CloudAccountStep.SIGN_UP_RECOVERY_WORDS ->
        statement(Res.drawable.lock_password, stringResource(Res.string.cloud_save_words_lead), Res.string.cloud_save_words_headline)
    CloudAccountStep.LOG_IN ->
        statement(Res.drawable.user2, stringResource(Res.string.cloud_log_in_lead), Res.string.cloud_log_in_headline)
    CloudAccountStep.RECOVERY_EMAIL ->
        statement(Res.drawable.mail, stringResource(Res.string.cloud_reset_lead), Res.string.cloud_reset_headline)
    CloudAccountStep.RECOVERY_WORDS ->
        statement(Res.drawable.lock_password, stringResource(Res.string.cloud_code_sent_to, email), Res.string.cloud_enter_words_headline)
    CloudAccountStep.RECOVERY_NEW_PASSWORD ->
        statement(Res.drawable.lock, stringResource(Res.string.cloud_new_password_lead), Res.string.cloud_new_password_headline)
    else ->
        statement(Res.drawable.transfer_h, stringResource(Res.string.cloud_welcome_lead), Res.string.cloud_welcome_headline)
}

/** Builds one statement from its parts. */
@Composable
private fun statement(icon: DrawableResource, lead: String, headline: StringResource): OnboardingStep =
    OnboardingStep(icon = icon, lead = lead, headline = stringResource(headline))
