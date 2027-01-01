// Runs the account actions behind the account screens and keeps what the screens show up to date.
package com.emberr.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.cloud.account.CloudAccountRepository
import com.emberr.domain.cloud.account.CloudPendingRecovery
import com.emberr.domain.cloud.account.CloudSignInState
import com.emberr.domain.cloud.account.estimateCloudPasswordStrength
import com.emberr.domain.cloud.api.CloudSession
import com.emberr.domain.cloud.api.normalizedCloudServerAddress
import com.emberr.domain.cloud.sync.CloudSyncEngine
import com.emberr.domain.cloud.sync.CloudSyncScheduler
import com.emberr.domain.cloud.sync.CloudSyncStatus
import com.emberr.domain.selfhost.sync.SelfHostConnectionState
import com.emberr.domain.selfhost.sync.SelfHostSyncNetwork
import com.emberr.domain.sync.SyncNetworkRule
import com.emberr.domain.sync.SyncPairingState
import com.emberr.domain.util.system.eraseAllAppData
import com.emberr.domain.util.system.showNativeToast
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_account_deleted_notes_not_cleared
import emberr.shared.generated.resources.cloud_disconnect_self_host_first
import emberr.shared.generated.resources.cloud_email_changed
import emberr.shared.generated.resources.cloud_error_signed_out
import emberr.shared.generated.resources.cloud_new_code_sent
import emberr.shared.generated.resources.cloud_password_changed
import emberr.shared.generated.resources.cloud_server_address_invalid
import emberr.shared.generated.resources.cloud_server_address_saved
import emberr.shared.generated.resources.cloud_unpair_lan_sync_first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import org.jetbrains.compose.resources.getString

/** Tells whether a note or media pass ended between the two statuses. */
private fun aSyncFinished(previous: CloudSyncStatus, current: CloudSyncStatus): Boolean {
    val notePassFinished = previous.isSyncing && !current.isSyncing
    val mediaPassFinished = current.lastMediaPass != null &&
        current.lastMediaPass.finishedAtMillis != previous.lastMediaPass?.finishedAtMillis
    return notePassFinished || mediaPassFinished
}

/** Runs sign-up, login, recovery and account changes, and keeps the account screens up to date. */
class CloudAccountViewModel(
    private val cloudAccountRepository: CloudAccountRepository,
    private val cloudSyncEngine: CloudSyncEngine,
    private val cloudSyncScheduler: CloudSyncScheduler,
    private val selfHostConnectionState: SelfHostConnectionState,
    private val syncPairingState: SyncPairingState,
    private val settingsManager: SettingsManager,
    private val syncNetworkRule: SyncNetworkRule
) : ViewModel() {

    private val _screenState = MutableStateFlow(
        CloudAccountScreenState(serverAddressInput = settingsManager.getCloudServerAddress())
    )
    val screenState: StateFlow<CloudAccountScreenState> = _screenState.asStateFlow()

    private var pendingRecovery: CloudPendingRecovery? = null
    private var passwordStrengthJob: Job? = null
    private var accountOverviewJob: Job? = null
    private var isSigningOutOnPurpose = false
    private var isScreenShown = false

    init {
        // Follows the sign-in state, so a sign-out elsewhere closes the account pages.
        viewModelScope.launch {
            cloudAccountRepository.signInState.collect { signInState -> onSignInStateChanged(signInState) }
        }
        // Shows the sync status and refreshes the account details after each finished sync.
        viewModelScope.launch {
            var previousSyncStatus: CloudSyncStatus? = null
            cloudSyncEngine.status.collect { syncStatus ->
                _screenState.update { it.copy(syncStatus = syncStatus) }
                val finishedSince = previousSyncStatus?.let { previous -> aSyncFinished(previous, syncStatus) } == true
                if (isScreenShown && finishedSince) {
                    // Updates the used storage without holding up the next status.
                    launch { cloudAccountRepository.refreshAccountDetails() }
                }
                previousSyncStatus = syncStatus
            }
        }
        // Shows the network picked for sync.
        viewModelScope.launch {
            syncNetworkRule.chosenNetworkState.collect { network -> _screenState.update { it.copy(syncNetwork = network) } }
        }
        // Shows the latest account details.
        viewModelScope.launch {
            cloudAccountRepository.accountDetails.collect { details -> _screenState.update { it.copy(accountDetails = details) } }
        }
        // Shows how far the media sync is.
        viewModelScope.launch {
            cloudSyncEngine.mediaSyncProgress.collect { progress -> _screenState.update { it.copy(mediaSyncProgress = progress) } }
        }
        // Shows what the last media sync did.
        viewModelScope.launch {
            cloudSyncEngine.mediaPassDetails.collect { details -> _screenState.update { it.copy(mediaPassDetails = details) } }
        }
        // Explains which other sync method has to be turned off before signing in.
        viewModelScope.launch {
            combine(selfHostConnectionState.isConnected, syncPairingState.isPaired) { isSelfHostConnected, isPaired ->
                when {
                    isSelfHostConnected -> getString(Res.string.cloud_disconnect_self_host_first)
                    isPaired -> getString(Res.string.cloud_unpair_lan_sync_first)
                    else -> null
                }
            }.collect { message -> _screenState.update { it.copy(otherSyncMethodMessage = message) } }
        }
        runAccountTask {
            try {
                cloudAccountRepository.loadSignedInState()
            } finally {
                showSignInState()
            }
        }
    }

    /** Keeps the typed server address and clears its error. */
    fun onServerAddressChanged(input: String) {
        _screenState.update { it.copy(serverAddressInput = input, serverAddressError = null) }
    }

    /** Saves the typed server address when it is a valid one. */
    fun saveServerAddress() {
        if (_screenState.value.isWorking) return
        val address = normalizedCloudServerAddress(_screenState.value.serverAddressInput)
        if (address == null) {
            _screenState.update {
                it.copy(serverAddressError = Res.string.cloud_server_address_invalid)
            }
            return
        }
        settingsManager.saveCloudServerAddress(address)
        _screenState.update { it.copy(serverAddressInput = address, serverAddressError = null) }
        // Confirms that the address was saved.
        viewModelScope.launch { showNativeToast(getString(Res.string.cloud_server_address_saved)) }
    }

    /** Keeps the typed email. */
    fun onEmailChanged(email: String) {
        _screenState.update { it.copy(email = email, errorMessage = null) }
    }

    /** Keeps the digits of the typed email code. */
    fun onCodeChanged(input: String) {
        _screenState.update { it.copy(code = input.filter(Char::isDigit).take(EMAIL_CODE_LENGTH), errorMessage = null) }
    }

    /** Keeps the typed password and rates it where a new one is picked. */
    fun onPasswordChanged(password: String) {
        _screenState.update { it.copy(password = password, errorMessage = null) }
        if (_screenState.value.step in stepsThatPickANewPassword) checkPasswordStrength(password)
    }

    /** Keeps the repeated password. */
    fun onPasswordAgainChanged(passwordAgain: String) {
        _screenState.update { it.copy(passwordAgain = passwordAgain, errorMessage = null) }
    }

    /** Keeps the typed recovery words. */
    fun onRecoveryWordsChanged(words: String) {
        _screenState.update { it.copy(recoveryWordsInput = words, errorMessage = null) }
    }

    /** Keeps whether the user ticked that the recovery words are saved. */
    fun onSavedRecoveryWordsChanged(hasSaved: Boolean) {
        _screenState.update { it.copy(hasSavedRecoveryWords = hasSaved) }
    }

    /** Keeps whether a password change signs out the other devices. */
    fun onLogOutOtherDevicesChanged(logOutOtherDevices: Boolean) {
        _screenState.update { it.copy(logOutOtherDevices = logOutOtherDevices) }
    }

    /** Keeps whether deleting the account also clears this device. */
    fun onClearNotesOnThisDeviceChanged(clearNotes: Boolean) {
        _screenState.update { it.copy(clearNotesOnThisDevice = clearNotes) }
    }

    /** Opens the first sign-up step. */
    fun startSignUp() = openStep(CloudAccountStep.SIGN_UP_EMAIL)

    /** Opens the login step. */
    fun startLogIn() = openStep(CloudAccountStep.LOG_IN)

    /** Opens the first step of a forgotten password. */
    fun startRecovery() = openStep(CloudAccountStep.RECOVERY_EMAIL)

    /** Opens the page with the sync status. */
    fun openSyncPage() = openSignedInStep(CloudAccountStep.SYNC)

    /** Opens the page with the signed-in devices. */
    fun openDevicesPage() = openSignedInStep(CloudAccountStep.DEVICES)

    /** Opens the page with the password, email and recovery words. */
    fun openSecurityPage() = openSignedInStep(CloudAccountStep.SECURITY)

    /** Opens the first step of a password change. */
    fun startChangePassword() = openSignedInStep(CloudAccountStep.CHANGE_PASSWORD)

    /** Opens the first step of an email change. */
    fun startChangeEmail() = openSignedInStep(CloudAccountStep.CHANGE_EMAIL)

    /** Asks for the password before showing the recovery words, for devices without a screen lock. */
    fun askPasswordForRecoveryWords() = openSignedInStep(CloudAccountStep.RECOVERY_WORDS_PASSWORD)

    /** Goes one step back and clears what was typed on the step it leaves. */
    fun goBack() {
        val current = _screenState.value
        if (current.isWorking) return
        val previousStep = previousStepOf(current.step) ?: return
        if (previousStep in accountPages) {
            showAccountPage(previousStep)
            return
        }
        if (current.step == CloudAccountStep.RECOVERY_NEW_PASSWORD) pendingRecovery = null
        val passwordToKeep = if (previousStep == CloudAccountStep.LOG_IN) current.password else ""
        _screenState.update { it.withClearedInput().copy(step = previousStep, password = passwordToKeep) }
    }

    /** Emails a sign-up code and opens the step that asks for it. */
    fun sendSignupCode() {
        if (!_screenState.value.canSendCode) return
        runAccountTask {
            val email = _screenState.value.email.trim()
            cloudAccountRepository.sendSignupCode(email)
            showCodeSent(email, codeStep = CloudAccountStep.SIGN_UP_DETAILS)
        }
    }

    /** Creates the account and shows its recovery words. */
    fun createAccount() {
        if (!_screenState.value.canCreateAccount) return
        runAccountTask {
            val current = _screenState.value
            val words = cloudAccountRepository.signUp(current.email, current.code, current.password)
            _screenState.update {
                it.copy(
                    step = CloudAccountStep.SIGN_UP_RECOVERY_WORDS,
                    code = "",
                    password = "",
                    passwordAgain = "",
                    newRecoveryWords = words,
                    hasSavedRecoveryWords = false
                )
            }
        }
    }

    /** Opens the account once the recovery words are saved. */
    fun finishSignUp() {
        val current = _screenState.value
        if (!current.canFinishSignUp) return
        showSignedIn(current.email)
    }

    /** Logs in with the typed email and password. */
    fun logIn() {
        if (!_screenState.value.canLogIn) return
        runAccountTask {
            val current = _screenState.value
            val email = current.email.trim()
            cloudAccountRepository.logIn(email, current.password)
            showSignedIn(email)
        }
    }

    /** Emails a recovery code and opens the step that asks for it. */
    fun sendRecoveryCode() {
        if (!_screenState.value.canSendCode) return
        runAccountTask {
            val email = _screenState.value.email.trim()
            cloudAccountRepository.sendRecoveryCode(email)
            showCodeSent(email, codeStep = CloudAccountStep.RECOVERY_WORDS)
        }
    }

    /** Checks the code with the recovery words and asks for a new password. */
    fun checkRecoveryWords() {
        if (!_screenState.value.canCheckRecoveryWords) return
        runAccountTask {
            val current = _screenState.value
            pendingRecovery = cloudAccountRepository.recover(current.email, current.code, current.recoveryWordsInput)
            _screenState.update {
                it.copy(
                    step = CloudAccountStep.RECOVERY_NEW_PASSWORD,
                    code = "",
                    recoveryWordsInput = "",
                    password = "",
                    passwordAgain = "",
                    newCodeSentMessage = null
                )
            }
        }
    }

    /** Saves the new password of a recovered account and signs in. */
    fun setNewPassword(logOutOtherDevices: Boolean) {
        if (!_screenState.value.canSetNewPassword) return
        val recovery = pendingRecovery ?: return
        runAccountTask {
            cloudAccountRepository.finishRecovery(recovery, _screenState.value.password, logOutOtherDevices)
            pendingRecovery = null
            showSignedIn(recovery.email)
        }
    }

    /** Starts on the account overview and refreshes it. */
    fun onScreenShown() {
        isScreenShown = true
        val current = _screenState.value
        if (current.isWorking || current.step !in signedInSteps) return
        showAccountPage(CloudAccountStep.SIGNED_IN)
        loadAccountOverview()
    }

    /** Stops the refreshes that only matter on screen. */
    fun onScreenHidden() {
        isScreenShown = false
    }

    /** Starts a sync unless one is running. */
    fun syncNow() {
        if (_screenState.value.syncStatus.isSyncing) return
        cloudSyncScheduler.syncNow()
    }

    /** Saves which network sync may use and reschedules the background sync with it. */
    fun setSyncNetwork(network: SelfHostSyncNetwork) {
        syncNetworkRule.chooseNetwork(network)
        cloudSyncScheduler.rescheduleBackgroundSync()
    }

    /** Signs this device out of the account. */
    fun signOutThisDevice() {
        runAccountTask {
            signOutOnPurpose { cloudAccountRepository.signOutThisDevice() }
        }
    }

    /** Signs out the picked device, then reloads the list. */
    fun signOutSession(session: CloudSession) {
        if (session.isCurrent) {
            signOutThisDevice()
            return
        }
        runAccountTask {
            try {
                cloudAccountRepository.signOutSession(session)
            } finally {
                loadSessions()
            }
        }
    }

    /** Emails a code that confirms a password change. */
    fun sendPasswordChangeCode() {
        runAccountTask {
            cloudAccountRepository.sendPasswordChangeCode()
            showCodeSent(_screenState.value.signedInEmail, codeStep = CloudAccountStep.CHANGE_PASSWORD_CODE)
        }
    }

    /** Saves the new password and returns to the security page. */
    fun changePassword() {
        if (!_screenState.value.canChangePassword) return
        runAccountTask {
            val current = _screenState.value
            cloudAccountRepository.changePassword(current.password, current.code, current.logOutOtherDevices)
            showNativeToast(getString(Res.string.cloud_password_changed))
            showAccountPage(CloudAccountStep.SECURITY)
            if (current.logOutOtherDevices) loadSessions()
        }
    }

    /** Emails a code to the new address. */
    fun sendChangeEmailCode() {
        if (!_screenState.value.canSendCode) return
        runAccountTask {
            val newEmail = _screenState.value.email.trim()
            cloudAccountRepository.sendChangeEmailCode(newEmail)
            showCodeSent(newEmail, codeStep = CloudAccountStep.CHANGE_EMAIL_CODE)
        }
    }

    /** Saves the new email and returns to the security page. */
    fun changeEmail() {
        if (!_screenState.value.canChangeEmail) return
        runAccountTask {
            val current = _screenState.value
            cloudAccountRepository.changeEmail(current.email, current.code)
            showNativeToast(getString(Res.string.cloud_email_changed, current.email))
            showAccountPage(CloudAccountStep.SECURITY)
        }
    }

    /** Shows the recovery words after the screen lock was passed. */
    fun showRecoveryWords() {
        runAccountTask {
            showRecoveryWordsStep(cloudAccountRepository.readRecoveryWords())
        }
    }

    /** Shows the recovery words when the typed password is right. */
    fun showRecoveryWordsAfterPasswordCheck() {
        if (!_screenState.value.canCheckPassword) return
        runAccountTask {
            showRecoveryWordsStep(cloudAccountRepository.readRecoveryWordsWithPassword(_screenState.value.password))
        }
    }

    /** Emails a code that confirms deleting the account. */
    fun sendDeleteAccountCode() {
        runAccountTask {
            cloudAccountRepository.sendDeleteAccountCode()
            showCodeSent(_screenState.value.signedInEmail, codeStep = CloudAccountStep.DELETE_ACCOUNT)
        }
    }

    /** Deletes the account, and the notes on this device when chosen. */
    fun deleteAccount() {
        if (!_screenState.value.canDeleteAccount) return
        runAccountTask {
            val current = _screenState.value
            signOutOnPurpose { cloudAccountRepository.deleteAccount(current.password, current.code) }
            if (current.clearNotesOnThisDevice && !eraseAllAppData()) {
                val message = getString(Res.string.cloud_account_deleted_notes_not_cleared)
                _screenState.update { it.copy(errorMessage = message) }
            }
        }
    }

    /** Opens a signed-in step with empty fields, unless an action is running. */
    private fun openSignedInStep(step: CloudAccountStep) {
        if (_screenState.value.isWorking) return
        showAccountPage(step)
    }

    /** Shows one of the account pages with every field and message cleared. */
    private fun showAccountPage(page: CloudAccountStep) {
        _screenState.update { it.withClearedInput().copy(step = page, email = "") }
    }

    /** Shows the given recovery words. */
    private fun showRecoveryWordsStep(words: String) {
        _screenState.update {
            it.copy(step = CloudAccountStep.SHOW_RECOVERY_WORDS, password = "", recoveryWordsToShow = words)
        }
    }

    /** Runs a sign-out the user asked for, so it is not reported as a surprise. */
    private suspend fun signOutOnPurpose(signOut: suspend () -> Unit) {
        isSigningOutOnPurpose = true
        try {
            signOut()
        } catch (error: Exception) {
            if (cloudAccountRepository.signInState.value is CloudSignInState.SignedIn) isSigningOutOnPurpose = false
            throw error
        }
    }

    /** Follows the signed-in email, and leaves the account pages after a sign-out. */
    private suspend fun onSignInStateChanged(signInState: CloudSignInState) {
        if (_screenState.value.step !in signedInSteps) return
        when (signInState) {
            is CloudSignInState.SignedIn -> _screenState.update { it.copy(signedInEmail = signInState.email) }
            CloudSignInState.SignedOut -> {
                val message = if (isSigningOutOnPurpose) _screenState.value.errorMessage else getString(Res.string.cloud_error_signed_out)
                isSigningOutOnPurpose = false
                showSignedOut(errorMessage = message)
            }
        }
    }

    /** Loads the account details and the devices again. */
    private fun loadAccountOverview() {
        accountOverviewJob?.cancel()
        // Loads the account details, then the list of signed-in devices.
        accountOverviewJob = viewModelScope.launch {
            loadAccountDetails()
            loadSessions()
        }
    }

    /** Loads the plan and the used storage. */
    private suspend fun loadAccountDetails() {
        if (cloudAccountRepository.signInState.value !is CloudSignInState.SignedIn) return
        try {
            cloudAccountRepository.fetchAccountDetails()
            _screenState.update { it.copy(accountDetailsError = null) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            val message = signedInErrorMessage(error)
            _screenState.update { it.copy(accountDetailsError = message) }
        }
    }

    /** Loads the signed-in devices, the last used first. */
    private suspend fun loadSessions() {
        if (cloudAccountRepository.signInState.value !is CloudSignInState.SignedIn) return
        try {
            val sessions = cloudAccountRepository.listSessions().sortedByDescending { it.lastUsedAtMicroseconds }
            _screenState.update { it.copy(sessions = sessions, sessionsError = null) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            val message = signedInErrorMessage(error)
            _screenState.update { it.copy(sessionsError = message) }
        }
    }

    /** Describes an error of a signed-in action. */
    private suspend fun signedInErrorMessage(error: Exception): String =
        cloudAccountErrorMessage(error, settingsManager.getCloudServerAddress(), isSignedIn = true)

    /** Opens a signed-out step with empty fields, unless an action is running. */
    private fun openStep(step: CloudAccountStep) {
        if (_screenState.value.isWorking) return
        _screenState.update { it.withClearedInput().copy(step = step) }
    }

    /** Opens the code step, or says that a new code was sent when already there. */
    private suspend fun showCodeSent(email: String, codeStep: CloudAccountStep) {
        val newCodeSentMessage = getString(Res.string.cloud_new_code_sent, email)
        _screenState.update {
            if (it.step == codeStep) {
                it.copy(code = "", newCodeSentMessage = newCodeSentMessage)
            } else {
                it.copy(step = codeStep, email = email, code = "", newCodeSentMessage = null)
            }
        }
    }

    /** Starts the account pages with a clean state. */
    private fun showSignedIn(email: String) {
        isSigningOutOnPurpose = false
        _screenState.update { it.startedOverOn(CloudAccountStep.SIGNED_IN).copy(signedInEmail = email) }
        loadAccountOverview()
    }

    /** Starts the welcome step with a clean state. */
    private fun showSignedOut(errorMessage: String?) {
        accountOverviewJob?.cancel()
        _screenState.update { it.startedOverOn(CloudAccountStep.WELCOME).copy(errorMessage = errorMessage) }
    }

    /** Shows the pages that match the saved sign-in. */
    private fun showSignInState() {
        when (val signInState = cloudAccountRepository.signInState.value) {
            is CloudSignInState.SignedIn -> showSignedIn(signInState.email)
            CloudSignInState.SignedOut -> showSignedOut(errorMessage = null)
        }
    }

    /** Rates the typed password and drops the rating of older input. */
    private fun checkPasswordStrength(password: String) {
        passwordStrengthJob?.cancel()
        // Rates the typed password away from the main thread.
        passwordStrengthJob = viewModelScope.launch {
            val strength = withContext(Dispatchers.Default) { estimateCloudPasswordStrength(password) }
            _screenState.update {
                if (it.password == password) it.copy(passwordStrength = strength, passwordStrengthCheckedFor = password) else it
            }
        }
    }

    /** Runs one account action at a time and shows its error. */
    private fun runAccountTask(task: suspend () -> Unit) {
        if (_screenState.value.isWorking) return
        val isSignedInTask = _screenState.value.step in signedInSteps
        val isPasswordChangeTask = _screenState.value.step in stepsThatSendAPasswordChange
        _screenState.update { it.copy(isWorking = true, errorMessage = null, newCodeSentMessage = null) }
        // Runs the action and shows its error when it fails.
        viewModelScope.launch {
            try {
                task()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                val message = cloudAccountErrorMessage(
                    error,
                    settingsManager.getCloudServerAddress(),
                    isSignedInTask,
                    isPasswordChangeTask
                )
                _screenState.update { it.copy(errorMessage = message) }
            } finally {
                _screenState.update { it.copy(isWorking = false) }
            }
        }
    }
}
