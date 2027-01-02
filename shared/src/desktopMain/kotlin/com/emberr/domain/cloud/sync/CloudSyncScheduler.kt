// Runs cloud sync on desktop while someone is signed in.
package com.emberr.domain.cloud.sync

import com.emberr.core.coroutines.stopAndWait
import com.emberr.domain.cloud.account.CloudAccountRepository
import com.emberr.domain.cloud.account.CloudSignInState
import com.emberr.domain.dataside.SyncMethodRule
import com.emberr.domain.sync.AutoSyncTrigger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** Starts syncing at sign-in and stops it at sign-out; only data the cloud may sync is synced. */
actual class CloudSyncScheduler(
    private val cloudSyncEngine: CloudSyncEngine,
    private val cloudAccountRepository: CloudAccountRepository,
    private val cloudSyncPoller: CloudSyncPoller,
    private val syncMethodRule: SyncMethodRule
) {

    private val schedulerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var signedInScope: CoroutineScope? = null

    /** Reads the saved sign-in, then follows it for as long as this data is open. */
    actual fun start() {
        // Loads the sign-in and reacts to every sign-in and sign-out after it.
        schedulerScope.launch {
            try {
                cloudAccountRepository.loadSignedInState()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
            }
            cloudAccountRepository.signInState
                .map { it is CloudSignInState.SignedIn }
                .distinctUntilChanged()
                .collect { isSignedIn -> if (isSignedIn) startSignedInWork() else stopSignedInWork() }
        }
    }

    /** Syncs once, right away. */
    actual fun syncNow() {
        // Runs beside the screen that asked, so closing it doesn't stop the sync.
        schedulerScope.launch { cloudSyncEngine.syncNow() }
    }

    /** Stops the regular and the running syncs, waits until they have stopped, and lets no other one start. */
    suspend fun stopForGood() {
        schedulerScope.stopAndWait()
        signedInScope?.stopAndWait()
        cloudSyncPoller.stopForGood()
        cloudSyncEngine.stopForGood()
    }

    /** Does nothing on desktop, where no sync runs while the app is closed. */
    actual fun rescheduleBackgroundSync() = Unit

    /** Refreshes the account details, and syncs when the cloud may sync the open data. */
    private fun startSignedInWork() {
        signedInScope?.cancel()
        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        signedInScope = newScope

        // Gets the plan and the used storage for the account page.
        newScope.launch { cloudAccountRepository.refreshAccountDetails() }
        if (!syncMethodRule.cloudMaySync()) return

        // Syncs once edits pause.
        AutoSyncTrigger.syncRequests
            .debounce(WAIT_AFTER_LAST_EDIT)
            .onEach { cloudSyncEngine.syncAutomatically() }
            .launchIn(newScope)
        // Syncs once at the start.
        newScope.launch { cloudSyncEngine.syncAutomatically() }
        cloudSyncPoller.start()
    }

    /** Stops syncing and forgets how the last sync went. */
    private fun stopSignedInWork() {
        signedInScope?.cancel()
        signedInScope = null
        cloudSyncPoller.stop()
        cloudSyncEngine.forgetStatus()
    }

    private companion object {
        val WAIT_AFTER_LAST_EDIT = 5.seconds
    }
}
