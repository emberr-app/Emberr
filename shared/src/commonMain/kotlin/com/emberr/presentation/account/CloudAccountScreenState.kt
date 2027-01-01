// The steps of the account screens, and everything those screens show.
package com.emberr.presentation.account

import com.emberr.domain.cloud.account.CloudPasswordStrength
import com.emberr.domain.cloud.api.CloudAccountDetails
import com.emberr.domain.cloud.api.CloudSession
import com.emberr.domain.cloud.sync.CloudMediaPassDetails
import com.emberr.domain.cloud.sync.CloudSyncStatus
import com.emberr.domain.selfhost.sync.SelfHostSyncNetwork
import com.emberr.domain.selfhost.sync.SelfHostSyncProgress
import com.emberr.domain.util.system.isDebugBuild
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import org.jetbrains.compose.resources.StringResource

/** The pages of the Emberr Cloud account screens. */
enum class CloudAccountStep {
    LOADING,
    WELCOME,
    SIGN_UP_EMAIL,
    SIGN_UP_DETAILS,
    SIGN_UP_RECOVERY_WORDS,
    LOG_IN,
    RECOVERY_EMAIL,
    RECOVERY_WORDS,
    RECOVERY_NEW_PASSWORD,
    SIGNED_IN,
    SYNC,
    DEVICES,
    SECURITY,
    CHANGE_PASSWORD,
    CHANGE_PASSWORD_CODE,
    CHANGE_EMAIL,
    CHANGE_EMAIL_CODE,
    RECOVERY_WORDS_PASSWORD,
    SHOW_RECOVERY_WORDS,
    DELETE_ACCOUNT
}

/** Everything the Emberr Cloud account screens show. */
data class CloudAccountScreenState(
    val step: CloudAccountStep = CloudAccountStep.LOADING,
    val serverAddressInput: String = "",
    val serverAddressError: StringResource? = null,
    val email: String = "",
    val code: String = "",
    val password: String = "",
    val passwordAgain: String = "",
    val passwordStrength: CloudPasswordStrength = CloudPasswordStrength.WEAK,
    val passwordStrengthCheckedFor: String = "",
    val recoveryWordsInput: String = "",
    val newRecoveryWords: String = "",
    val hasSavedRecoveryWords: Boolean = false,
    val signedInEmail: String = "",
    val accountDetails: CloudAccountDetails? = null,
    val accountDetailsError: String? = null,
    val sessions: List<CloudSession>? = null,
    val sessionsError: String? = null,
    val logOutOtherDevices: Boolean = true,
    val recoveryWordsToShow: String = "",
    val clearNotesOnThisDevice: Boolean = false,
    val isWorking: Boolean = false,
    val errorMessage: String? = null,
    val newCodeSentMessage: String? = null,
    val syncStatus: CloudSyncStatus = CloudSyncStatus(),
    val syncNetwork: SelfHostSyncNetwork = SelfHostSyncNetwork.WIFI_AND_MOBILE_DATA,
    val mediaSyncProgress: SelfHostSyncProgress? = null,
    val mediaPassDetails: CloudMediaPassDetails? = null,
    val otherSyncMethodMessage: String? = null
) {
    val syncProblemMessage: CloudText?
        get() = syncStatus.lastProblem?.let { problem -> cloudSyncResultMessage(problem, syncNetwork, accountDetails) }

    val isSyncUpToDate: Boolean
        get() = !syncStatus.isSyncing && syncStatus.lastProblem == null && syncStatus.lastSyncedAtMillis != null

    val planText: CloudText?
        get() = accountDetails?.subscription?.let { subscription ->
            cloudPlanText(subscription, Clock.System.now(), TimeZone.currentSystemDefault())
        }

    val canStartSignIn: Boolean
        get() = !isWorking && otherSyncMethodMessage == null

    val isServerAddressShown: Boolean
        get() = isDebugBuild && step == CloudAccountStep.WELCOME

    val isInSignedOutFlow: Boolean
        get() = step != CloudAccountStep.LOADING && step !in signedInSteps

    val canGoBack: Boolean
        get() = previousStepOf(step) != null

    val canSendCode: Boolean
        get() = email.isNotBlank() && !isWorking

    val isPasswordStrengthUpToDate: Boolean
        get() = password.isNotEmpty() && passwordStrengthCheckedFor == password

    val isPasswordStrengthShown: Boolean
        get() = password.isNotEmpty() && passwordStrengthCheckedFor.isNotEmpty()

    val doPasswordsMatch: Boolean
        get() = password.isNotEmpty() && password == passwordAgain

    val canCreateAccount: Boolean
        get() = code.length == EMAIL_CODE_LENGTH && isNewPasswordAccepted && !isWorking

    val canLogIn: Boolean
        get() = email.isNotBlank() && password.isNotEmpty() && !isWorking

    val canCheckRecoveryWords: Boolean
        get() = code.length == EMAIL_CODE_LENGTH && recoveryWordsInput.isNotBlank() && !isWorking

    val canSetNewPassword: Boolean
        get() = isNewPasswordAccepted && !isWorking

    val canFinishSignUp: Boolean
        get() = hasSavedRecoveryWords && !isWorking

    val canChangePassword: Boolean
        get() = code.length == EMAIL_CODE_LENGTH && isNewPasswordAccepted && !isWorking

    val canChangeEmail: Boolean
        get() = code.length == EMAIL_CODE_LENGTH && !isWorking

    val canCheckPassword: Boolean
        get() = password.isNotEmpty() && !isWorking

    val canDeleteAccount: Boolean
        get() = code.length == EMAIL_CODE_LENGTH && password.isNotEmpty() && !isWorking

    private val isNewPasswordAccepted: Boolean
        get() = doPasswordsMatch && isPasswordStrengthUpToDate && passwordStrength != CloudPasswordStrength.WEAK
}

internal const val EMAIL_CODE_LENGTH = 6

internal val stepsThatPickANewPassword = setOf(
    CloudAccountStep.SIGN_UP_DETAILS,
    CloudAccountStep.RECOVERY_NEW_PASSWORD,
    CloudAccountStep.CHANGE_PASSWORD_CODE
)

internal val stepsThatSendAPasswordChange = setOf(
    CloudAccountStep.RECOVERY_NEW_PASSWORD,
    CloudAccountStep.CHANGE_PASSWORD_CODE
)

internal val signedInSteps = setOf(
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
    CloudAccountStep.DELETE_ACCOUNT
)

internal val accountPages = setOf(
    CloudAccountStep.SIGNED_IN,
    CloudAccountStep.SYNC,
    CloudAccountStep.DEVICES,
    CloudAccountStep.SECURITY
)

/** Empties every field and message but the email, as each step starts without what was typed before. */
internal fun CloudAccountScreenState.withClearedInput(): CloudAccountScreenState = copy(
    code = "",
    password = "",
    passwordAgain = "",
    recoveryWordsInput = "",
    recoveryWordsToShow = "",
    logOutOtherDevices = true,
    clearNotesOnThisDevice = false,
    errorMessage = null,
    newCodeSentMessage = null
)

/** Starts over on the given step, and keeps only what does not belong to a sign-in step. */
internal fun CloudAccountScreenState.startedOverOn(step: CloudAccountStep): CloudAccountScreenState = CloudAccountScreenState(
    step = step,
    serverAddressInput = serverAddressInput,
    isWorking = isWorking,
    syncStatus = syncStatus,
    syncNetwork = syncNetwork,
    accountDetails = accountDetails,
    mediaSyncProgress = mediaSyncProgress,
    mediaPassDetails = mediaPassDetails,
    otherSyncMethodMessage = otherSyncMethodMessage
)

/** The step that Back leads to, or null when Back leaves the account screens. */
internal fun previousStepOf(step: CloudAccountStep): CloudAccountStep? = when (step) {
    CloudAccountStep.SIGN_UP_EMAIL -> CloudAccountStep.WELCOME
    CloudAccountStep.SIGN_UP_DETAILS -> CloudAccountStep.SIGN_UP_EMAIL
    CloudAccountStep.LOG_IN -> CloudAccountStep.WELCOME
    CloudAccountStep.RECOVERY_EMAIL -> CloudAccountStep.LOG_IN
    CloudAccountStep.RECOVERY_WORDS -> CloudAccountStep.RECOVERY_EMAIL
    CloudAccountStep.RECOVERY_NEW_PASSWORD -> CloudAccountStep.RECOVERY_WORDS
    CloudAccountStep.SYNC,
    CloudAccountStep.DEVICES,
    CloudAccountStep.SECURITY -> CloudAccountStep.SIGNED_IN
    CloudAccountStep.CHANGE_PASSWORD,
    CloudAccountStep.CHANGE_EMAIL,
    CloudAccountStep.RECOVERY_WORDS_PASSWORD,
    CloudAccountStep.SHOW_RECOVERY_WORDS,
    CloudAccountStep.DELETE_ACCOUNT -> CloudAccountStep.SECURITY
    CloudAccountStep.CHANGE_PASSWORD_CODE -> CloudAccountStep.CHANGE_PASSWORD
    CloudAccountStep.CHANGE_EMAIL_CODE -> CloudAccountStep.CHANGE_EMAIL
    CloudAccountStep.LOADING,
    CloudAccountStep.WELCOME,
    CloudAccountStep.SIGN_UP_RECOVERY_WORDS,
    CloudAccountStep.SIGNED_IN -> null
}
