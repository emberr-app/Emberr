// Signs the device in and out of Emberr Cloud and keeps what is known about the account.
package com.emberr.domain.cloud.account

import com.emberr.domain.cloud.api.CloudAccountDetails
import com.emberr.domain.cloud.api.CloudApiClient
import com.emberr.domain.cloud.api.CloudApiErrorCode
import com.emberr.domain.cloud.api.CloudApiException
import com.emberr.domain.cloud.api.CloudEmailCodePurpose
import com.emberr.domain.cloud.api.CloudServerUnreachableException
import com.emberr.domain.cloud.api.CloudSession
import com.emberr.domain.cloud.crypto.CloudCrypto
import com.emberr.domain.cloud.keys.CloudAccountKeyManager
import com.emberr.domain.cloud.keys.CloudRecoveryWords
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.io.encoding.Base64

/** Runs the account actions against the server and saves the sign-in on this device. */
class CloudAccountRepository(
    private val apiClient: CloudApiClient,
    private val accountKeyManager: CloudAccountKeyManager,
    private val recoveryWords: CloudRecoveryWords,
    private val cloudCrypto: CloudCrypto,
    private val accountStorage: CloudAccountStorage,
    private val deviceName: String,
    private val forgetCloudSyncRecords: suspend () -> Unit = {},
    emailShownAtLastRun: String? = null,
    private val saveShownEmail: (String?) -> Unit = {}
) {

    private val mutableSignInState = MutableStateFlow<CloudSignInState>(CloudSignInState.SignedOut)
    val signInState: StateFlow<CloudSignInState> = mutableSignInState.asStateFlow()

    private val mutableShownEmail = MutableStateFlow(emailShownAtLastRun)

    /** The signed-in email for display only; at startup it is the one from the last run, until the saved sign-in is read. */
    val shownEmail: StateFlow<String?> = mutableShownEmail.asStateFlow()

    private val mutableAccountDetails = MutableStateFlow<CloudAccountDetails?>(null)
    val accountDetails: StateFlow<CloudAccountDetails?> = mutableAccountDetails.asStateFlow()

    /** Publishes the sign-in saved on this device; when it can't be read, the email from the last run is hidden. */
    suspend fun loadSignedInState() {
        try {
            setSignInState(readSavedSignInState())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            showEmail(emailOf(mutableSignInState.value))
            throw error
        }
    }

    /** Reads the saved sign-in from the secure storage. */
    private suspend fun readSavedSignInState(): CloudSignInState {
        val sessionToken = accountStorage.getSessionToken()
        val email = accountStorage.getEmail()
        if (sessionToken == null || email == null) return CloudSignInState.SignedOut
        return CloudSignInState.SignedIn(email)
    }

    /** Emails a code that confirms the address of a new account. */
    suspend fun sendSignupCode(email: String) {
        apiClient.sendEmailCode(email, CloudEmailCodePurpose.SIGNUP)
    }

    /** Creates the account, signs this device in and returns the recovery words. */
    suspend fun signUp(email: String, code: String, password: String): String {
        val signupKeys = withContext(Dispatchers.Default) { accountKeyManager.createKeysForSignup(password) }
        val words = recoveryWords.wordsFromRecoveryKey(signupKeys.recoveryKey)
        val sessionToken = apiClient.signUp(email, code, deviceName, signupKeys.loginKey, signupKeys.accountKeys)
        saveSignedInAccount(email, sessionToken, signupKeys.masterKey, signupKeys.privateKey)
        return words
    }

    /** Unlocks the account keys with the password and signs this device in. */
    suspend fun logIn(email: String, password: String) {
        val passwordParams = apiClient.fetchPasswordParams(email)
        val passwordKey = derivePasswordKeyOffMainThread(
            password,
            passwordParams.salt,
            passwordParams.memLimit,
            passwordParams.opsLimit
        )
        val loginKey = accountKeyManager.deriveLoginKey(passwordKey)
        val signedInDevice = apiClient.logIn(email, loginKey, deviceName)
        val accountKeys = signedInDevice.keys
        val masterKey = accountKeyManager.unlockMasterKeyWithPasswordKey(passwordKey, accountKeys)
        val privateKey = accountKeyManager.unlockPrivateKey(
            masterKey,
            accountKeys.encryptedPrivateKey,
            accountKeys.encryptedPrivateKeyNonce
        )
        saveSignedInAccount(email, signedInDevice.token, masterKey, privateKey)
    }

    /** Emails a code for a forgotten password. */
    suspend fun sendRecoveryCode(email: String) {
        apiClient.sendEmailCode(email, CloudEmailCodePurpose.RECOVER)
    }

    /** Unlocks the account with its recovery words; nothing is saved until a new password is set. */
    suspend fun recover(email: String, code: String, words: String): CloudPendingRecovery {
        val recoveryKey = recoveryWords.recoveryKeyFromWords(words)
        val recoveryStart = apiClient.recover(email, code, deviceName)
        val recoveryKeys = recoveryStart.keys
        val masterKey = accountKeyManager.unlockMasterKeyWithRecoveryKey(recoveryKey, recoveryKeys)
        val privateKey = accountKeyManager.unlockPrivateKey(
            masterKey,
            recoveryKeys.encryptedPrivateKey,
            recoveryKeys.encryptedPrivateKeyNonce
        )
        val sessionTokenBytes = cloudCrypto.openSealedBox(recoveryStart.encryptedToken, recoveryKeys.publicKey, privateKey)
        return CloudPendingRecovery(
            email = email,
            sessionToken = Base64.UrlSafe.encode(sessionTokenBytes),
            masterKey = masterKey,
            privateKey = privateKey
        )
    }

    /** Sets the new password of a recovered account and signs this device in. */
    suspend fun finishRecovery(
        pendingRecovery: CloudPendingRecovery,
        newPassword: String,
        logOutOtherDevices: Boolean = true
    ) {
        val newPasswordKeys = withContext(Dispatchers.Default) {
            accountKeyManager.createKeysForNewPassword(newPassword, pendingRecovery.masterKey)
        }
        apiClient.changePassword(
            pendingRecovery.sessionToken,
            newPasswordKeys.loginKey,
            newPasswordKeys.passwordKeys,
            code = null,
            logOutOtherDevices = logOutOtherDevices
        )
        saveSignedInAccount(
            pendingRecovery.email,
            pendingRecovery.sessionToken,
            pendingRecovery.masterKey,
            pendingRecovery.privateKey
        )
    }

    /** Emails a code that confirms a password change. */
    suspend fun sendPasswordChangeCode() {
        withStoredSessionToken { sessionToken -> apiClient.sendPasswordChangeCode(sessionToken) }
    }

    /** Locks the master key with a new password, and signs out the other devices when asked to. */
    suspend fun changePassword(newPassword: String, code: String, logOutOtherDevices: Boolean = true) {
        withStoredSessionToken { sessionToken ->
            val masterKey = checkNotNull(accountStorage.getMasterKey()) { MISSING_ACCOUNT_MESSAGE }
            val newPasswordKeys = withContext(Dispatchers.Default) {
                accountKeyManager.createKeysForNewPassword(newPassword, masterKey)
            }
            apiClient.changePassword(
                sessionToken,
                newPasswordKeys.loginKey,
                newPasswordKeys.passwordKeys,
                code = code,
                logOutOtherDevices = logOutOtherDevices
            )
        }
    }

    /** Emails a code to the new address. */
    suspend fun sendChangeEmailCode(newEmail: String) {
        withStoredSessionToken { sessionToken -> apiClient.sendChangeEmailCode(sessionToken, newEmail) }
    }

    /** Moves the account to the new address. */
    suspend fun changeEmail(newEmail: String, code: String) {
        withStoredSessionToken { sessionToken -> apiClient.changeEmail(sessionToken, newEmail, code) }
        saveEmail(newEmail)
    }

    /** Lists the devices that are signed in to the account. */
    suspend fun listSessions(): List<CloudSession> =
        withStoredSessionToken { sessionToken -> apiClient.listSessions(sessionToken) }

    /** Signs out one device, and clears the sign-in here when it is this one. */
    suspend fun signOutSession(session: CloudSession) {
        withStoredSessionToken { sessionToken -> apiClient.signOutSession(sessionToken, session.id) }
        if (session.isCurrent) clearLocalAccount()
    }

    /** Signs this device out, even when the server can't be reached. */
    suspend fun signOutThisDevice() {
        try {
            endCurrentSessionOnServer()
        } catch (_: CloudApiException) {
        } catch (_: CloudServerUnreachableException) {
        }
        clearLocalAccount()
    }

    /** Loads the plan and the used storage, and follows an email changed on another device. */
    suspend fun fetchAccountDetails(): CloudAccountDetails {
        val accountDetails = withStoredSessionToken { sessionToken -> apiClient.fetchAccountDetails(sessionToken) }
        if (accountDetails.email != accountStorage.getEmail()) saveEmail(accountDetails.email)
        mutableAccountDetails.value = accountDetails
        return accountDetails
    }

    /** Loads the account details and keeps the old ones when that fails. */
    suspend fun refreshAccountDetails() {
        try {
            fetchAccountDetails()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
        }
    }

    /** Reads the recovery words with the master key saved on this device. */
    suspend fun readRecoveryWords(): String {
        val masterKey = checkNotNull(accountStorage.getMasterKey()) { MISSING_ACCOUNT_MESSAGE }
        val accountKeys = withStoredSessionToken { sessionToken -> apiClient.fetchAccountDetails(sessionToken).keys }
        return recoveryWords.wordsFromRecoveryKey(accountKeyManager.readRecoveryKey(masterKey, accountKeys))
    }

    /** Reads the recovery words after checking the password. */
    suspend fun readRecoveryWordsWithPassword(password: String): String {
        val accountKeys = withStoredSessionToken { sessionToken -> apiClient.fetchAccountDetails(sessionToken).keys }
        val passwordKey = derivePasswordKeyOffMainThread(
            password,
            accountKeys.salt,
            accountKeys.memLimit,
            accountKeys.opsLimit
        )
        val masterKey = accountKeyManager.unlockMasterKeyWithPasswordKey(passwordKey, accountKeys)
        return recoveryWords.wordsFromRecoveryKey(accountKeyManager.readRecoveryKey(masterKey, accountKeys))
    }

    /** Emails a code that confirms deleting the account. */
    suspend fun sendDeleteAccountCode() {
        withStoredSessionToken { sessionToken -> apiClient.sendDeleteAccountCode(sessionToken) }
    }

    /** Deletes the account on the server and signs this device out. */
    suspend fun deleteAccount(password: String, code: String) {
        withStoredSessionToken { sessionToken ->
            val accountKeys = apiClient.fetchAccountDetails(sessionToken).keys
            val passwordKey = derivePasswordKeyOffMainThread(
                password,
                accountKeys.salt,
                accountKeys.memLimit,
                accountKeys.opsLimit
            )
            apiClient.deleteAccount(sessionToken, accountKeyManager.deriveLoginKey(passwordKey), code)
        }
        clearLocalAccount()
    }

    /** Deletes everything the account synced, but keeps the account. */
    suspend fun eraseAccountData(password: String) {
        val sessionToken = checkNotNull(accountStorage.getSessionToken()) { MISSING_ACCOUNT_MESSAGE }
        val accountKeys = apiClient.fetchAccountDetails(sessionToken).keys
        val passwordKey = derivePasswordKeyOffMainThread(
            password,
            accountKeys.salt,
            accountKeys.memLimit,
            accountKeys.opsLimit
        )
        apiClient.eraseAccountData(sessionToken, accountKeyManager.deriveLoginKey(passwordKey))
    }

    /** Tells the server that this device signs out. */
    private suspend fun endCurrentSessionOnServer() {
        val sessionToken = accountStorage.getSessionToken() ?: return
        val currentSession = apiClient.listSessions(sessionToken).firstOrNull { it.isCurrent } ?: return
        apiClient.signOutSession(sessionToken, currentSession.id)
    }

    /** Runs a call with the saved session token, and clears the sign-in when the server refuses the token. */
    private suspend fun <Answer> withStoredSessionToken(call: suspend (String) -> Answer): Answer {
        val sessionToken = checkNotNull(accountStorage.getSessionToken()) { MISSING_ACCOUNT_MESSAGE }
        return try {
            call(sessionToken)
        } catch (error: CloudApiException) {
            if (error.code == CloudApiErrorCode.INVALID_TOKEN) clearLocalAccount()
            throw error
        }
    }

    /** Derives the password key, which is slow on purpose, without freezing the screen. */
    private suspend fun derivePasswordKeyOffMainThread(
        password: String,
        salt: ByteArray,
        memLimit: Long,
        opsLimit: Int
    ): ByteArray = withContext(Dispatchers.Default) {
        accountKeyManager.derivePasswordKey(password, salt, memLimit, opsLimit)
    }

    /** Saves the keys, the email and the token of the signed-in account. */
    private suspend fun saveSignedInAccount(
        email: String,
        sessionToken: String,
        masterKey: ByteArray,
        privateKey: ByteArray
    ) {
        accountStorage.saveMasterKey(masterKey)
        accountStorage.savePrivateKey(privateKey)
        accountStorage.saveEmail(email)
        accountStorage.saveSessionToken(sessionToken)
        setSignInState(CloudSignInState.SignedIn(email))
    }

    /** Saves the address of the account after it changes. */
    private suspend fun saveEmail(email: String) {
        accountStorage.saveEmail(email)
        setSignInState(CloudSignInState.SignedIn(email))
    }

    /** Removes the sign-in and the sync records from this device; the notes stay. */
    suspend fun clearLocalAccount() {
        accountStorage.clearAll()
        mutableAccountDetails.value = null
        setSignInState(CloudSignInState.SignedOut)
        forgetCloudSyncRecords()
    }

    /** Publishes the sign-in state, and the email that goes with it. */
    private fun setSignInState(signInState: CloudSignInState) {
        mutableSignInState.value = signInState
        showEmail(emailOf(signInState))
        CloudSignInSignal.update(signInState is CloudSignInState.SignedIn)
    }

    /** The email of the signed-in account, or null while signed out. */
    private fun emailOf(signInState: CloudSignInState): String? = when (signInState) {
        is CloudSignInState.SignedIn -> signInState.email
        CloudSignInState.SignedOut -> null
    }

    /** Shows this email and remembers it for the next start. */
    private fun showEmail(email: String?) {
        if (mutableShownEmail.value == email) return
        mutableShownEmail.value = email
        saveShownEmail(email)
    }

    private companion object {
        const val MISSING_ACCOUNT_MESSAGE = "This device has no saved Emberr Cloud account"
    }
}
