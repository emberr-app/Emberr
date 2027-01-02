// Starts, repeats and stops LAN sync with the paired desktop, and reports how it went.
package com.emberr.domain.sync

import com.emberr.core.coroutines.stopAndWait
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.sync.discovery.SyncDiscoveryManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val MEDIA_RECONCILE_INTERVAL_MS = 60_000L
private val STOPPED_SYNC_MAX_WAIT = 10.seconds
private val UNPAIR_REQUEST_MAX_WAIT = 3.seconds
private const val WIFI_SEARCH_CHECKS = 15
private val WIFI_SEARCH_CHECK_INTERVAL = 200.milliseconds

private data class DesktopCheck(val address: String, val outcome: DesktopCheckOutcome)

private class ChangeExchange(val wasClean: Boolean, val changesWaitingOnDesktop: Int)

/** Runs LAN sync by hand and in the background, one pass at a time. */
class LanSyncRunner(
    private val syncRepository: SyncRepository,
    private val settingsManager: SettingsManager,
    private val syncClient: SyncClient,
    private val discoveryManager: SyncDiscoveryManager,
    private val lastSyncState: LanLastSyncState
) {
    private val lanSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _syncStatus = MutableStateFlow<LanSyncStatus>(LanSyncStatus.Idle)
    val syncStatus = _syncStatus.asStateFlow()

    val lastSyncedAt = lastSyncState.lastSyncedAt

    private val _lastProblem = MutableStateFlow<LanSyncStatus?>(null)
    val lastProblem = _lastProblem.asStateFlow()

    // Prevents concurrent sync cycles (e.g. manual trigger vs background watchdog) from executing simultaneously.
    private val syncMutex = Mutex()

    private val wifiSearchLock = Mutex()

    @Volatile
    private var runningSync: Job? = null

    // Throttles full media reconciliation passes to run at most once per interval.
    private var lastMediaReconcileAt = 0L

    private var watchdogJob: Job? = null

    private suspend fun reconcileMediaIfDue() {
        val now = System.currentTimeMillis()
        if (now - lastMediaReconcileAt < MEDIA_RECONCILE_INTERVAL_MS) return
        lastMediaReconcileAt = now
        try {
            syncRepository.reconcileMedia()
        } catch (e: Exception) {
            LanSyncLog.e("reconcileMediaIfDue: failed: ${e.message}", e)
        }
    }

    fun resetSyncStatus() {
        _syncStatus.value = LanSyncStatus.Idle
    }

    fun clearSyncMessages() {
        _syncStatus.value = LanSyncStatus.Idle
        _lastProblem.value = null
    }

    suspend fun stopRunningSync() {
        runningSync?.cancelAndJoin()
    }

    suspend fun tellDesktopToUnpair() {
        withTimeoutOrNull(UNPAIR_REQUEST_MAX_WAIT) { syncClient.requestUnpair() }
    }

    /** Syncs everything with the desktop that was just paired. */
    fun syncRightAfterPairing(addressesToTry: List<String>) {
        // Syncs beside the screen, so closing it doesn't stop the sync.
        lanSyncScope.launch {
            syncRepository.forgetChangesWaitingToRetry()
            syncWithDesktop(addressesToTry)
        }
    }

    /** Syncs because the user asked for it. */
    fun triggerManualSync() {
        // Syncs beside the screen, so closing it doesn't stop the sync.
        lanSyncScope.launch { syncWithDesktop(listOf(settingsManager.getSyncIpAddress())) }
    }

    private fun finishManualSync(status: LanSyncStatus) {
        _syncStatus.value = status
        rememberLastSyncResult(status)
    }

    private fun rememberLastSyncResult(status: LanSyncStatus) {
        if (status.finishedSyncing) lastSyncState.markSyncedNow()
        _lastProblem.value = status.takeIf { it.isProblem }
    }

    private fun startOverIfThisIsADifferentDesktop(reportedDesktopId: String?, thisSyncStartedFromScratch: Boolean): Boolean {
        val lastSyncedDesktopId = settingsManager.getLastSyncedDesktopId()
        val mustStartOver = mustStartOverWithDesktop(lastSyncedDesktopId, reportedDesktopId, thisSyncStartedFromScratch)
        if (reportedDesktopId != null && reportedDesktopId != lastSyncedDesktopId) {
            settingsManager.saveLastSyncedDesktopId(reportedDesktopId)
        }
        if (mustStartOver) {
            LanSyncLog.d("Paired desktop changed from '$lastSyncedDesktopId' to '$reportedDesktopId', starting a full sync")
            settingsManager.saveLastPushedTimestamp(0L)
            settingsManager.saveLastFetchedTimestamp(0L)
        }
        return mustStartOver
    }

    private suspend fun exchangeChangesWithDesktop(onFetching: () -> Unit = {}): ChangeExchange {
        // Collecting and pushing changes run without holding SyncCoordinator.mutex.
        // Database writes acquire the mutex per envelope inside applyRemoteChanges.
        val syncStart = System.currentTimeMillis()
        val lastPushedTimestamp = settingsManager.getLastPushedTimestamp()
        val lastFetchedTimestamp = settingsManager.getLastFetchedTimestamp()

        val localChanges = syncRepository.collectLocalChanges(sinceWithSafetyOverlap(lastPushedTimestamp), uploadMedia = true)
        val pushedCleanly = syncClient.pushChanges(localChanges)
        if (pushedCleanly) rememberCleanPush(syncStart, localChanges)

        onFetching()
        val fetched = syncClient.fetchChanges(sinceWithSafetyOverlap(lastFetchedTimestamp))
        val startedOver = startOverIfThisIsADifferentDesktop(
            reportedDesktopId = fetched.desktopId,
            thisSyncStartedFromScratch = lastPushedTimestamp == 0L && lastFetchedTimestamp == 0L
        )
        val appliedCleanly = syncRepository.applyRemoteChanges(fetched.changes)
        if (appliedCleanly && !startedOver) settingsManager.saveLastFetchedTimestamp(fetched.serverSnapshotAt ?: syncStart)

        return ChangeExchange(
            wasClean = pushedCleanly && appliedCleanly && !startedOver,
            changesWaitingOnDesktop = fetched.changesWaitingToRetry
        )
    }

    private suspend fun syncWithDesktop(addressesToTry: List<String>) {
        val token = settingsManager.getSyncAuthToken()

        if (addressesToTry.all { it.isBlank() } || token.isBlank()) {
            _syncStatus.value = LanSyncStatus.NotPaired
            return
        }

        if (!syncMutex.tryLock()) {
            runningSync?.cancelAndJoin()
            if (withTimeoutOrNull(STOPPED_SYNC_MAX_WAIT) { syncMutex.lock() } == null) {
                _syncStatus.value = LanSyncStatus.AlreadyInProgress
                return
            }
        }
        runningSync = currentCoroutineContext().job

        _syncStatus.value = LanSyncStatus.Syncing

        try {
            val desktop = reachPairedDesktop(addressesToTry)
            when (desktop.outcome) {
                DesktopCheckOutcome.REACHED -> settingsManager.saveSyncIpAddress(desktop.address)
                DesktopCheckOutcome.NOT_PAIRED_WITH_THIS_PHONE -> {
                    finishManualSync(LanSyncStatus.PairAgain)
                    return
                }
                DesktopCheckOutcome.CLOCKS_DIFFER -> {
                    finishManualSync(LanSyncStatus.ClocksDiffer)
                    return
                }
                DesktopCheckOutcome.NEEDS_UPDATE -> {
                    finishManualSync(LanSyncStatus.UpdateBothDevices)
                    return
                }
                DesktopCheckOutcome.NO_ANSWER -> {
                    finishManualSync(LanSyncStatus.DesktopNotReachable)
                    return
                }
            }

            val exchange = exchangeChangesWithDesktop(onFetching = { _syncStatus.value = LanSyncStatus.FetchingFromDesktop })
            if (exchange.wasClean) {
                finishManualSync(statusAfterCleanSync(exchange.changesWaitingOnDesktop))

                // Reconcile files after a successful sync.
                syncRepository.reconcileMedia()
            } else {
                finishManualSync(LanSyncStatus.PartialSync)
            }

        } catch (e: LanSyncSchemaMismatchException) {
            LanSyncLog.e("manual sync blocked by schema mismatch: ${e.message}", e)
            finishManualSync(LanSyncStatus.UpdateBothDevices)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            LanSyncLog.e("manual sync lost the desktop: ${e.message}", e)
            finishManualSync(LanSyncStatus.DesktopNotReachable)
        } catch (e: Exception) {
            e.printStackTrace()
            finishManualSync(if (e.meansClocksDiffer()) LanSyncStatus.ClocksDiffer else LanSyncStatus.Failed(e.message))
        } finally {
            runningSync = null
            syncMutex.unlock()
        }
    }

    private suspend fun reachPairedDesktop(addressesToTry: List<String>): DesktopCheck {
        val firstCheck = checkDesktopAtEachAddress(addressesToTry)
        if (firstCheck.outcome != DesktopCheckOutcome.NO_ANSWER) return firstCheck

        val addressesOnWifi = addressesFoundOnWifi() - addressesToTry.toSet()
        return if (addressesOnWifi.isEmpty()) firstCheck else checkDesktopAtEachAddress(addressesOnWifi)
    }

    private suspend fun checkDesktopAtEachAddress(addresses: List<String>): DesktopCheck {
        val allReplies = mutableListOf<DesktopCheck>()
        val reached = channelFlow {
            addresses.filter { it.isNotBlank() }.distinct().forEach { address ->
                launch { send(DesktopCheck(address, syncClient.checkDesktopAt(address))) }
            }
        }
            .onEach { allReplies += it }
            .firstOrNull { it.outcome == DesktopCheckOutcome.REACHED }

        return reached
            ?: allReplies.firstOrNull { it.outcome != DesktopCheckOutcome.NO_ANSWER }
            ?: DesktopCheck(addresses.firstOrNull().orEmpty(), DesktopCheckOutcome.NO_ANSWER)
    }

    private suspend fun addressesFoundOnWifi(): List<String> = wifiSearchLock.withLock {
        discoveryManager.startScanning()
        try {
            repeat(WIFI_SEARCH_CHECKS) {
                delay(WIFI_SEARCH_CHECK_INTERVAL)
                val devices = discoveryManager.discoveredDevices.value
                if (devices.isNotEmpty()) return@withLock devices.map { it.ipAddress }
            }
            emptyList()
        } finally {
            discoveryManager.stopScanning()
        }
    }

    private suspend fun rememberCleanPush(syncStart: Long, pushedChanges: List<SyncEnvelope>) = withContext(NonCancellable) {
        settingsManager.saveLastPushedTimestamp(syncStart)
        syncRepository.rememberChangesSentToDesktop(pushedChanges)
    }

    private suspend fun statusAfterCleanSync(changesWaitingOnDesktop: Int): LanSyncStatus {
        val changesWaiting = syncRepository.countChangesWaitingToRetry() + changesWaitingOnDesktop
        return if (changesWaiting == 0) LanSyncStatus.Success else LanSyncStatus.SyncedWithUnsavedItems(changesWaiting)
    }

    /** Looks for the paired desktop on this Wi-Fi and syncs without showing it. */
    fun triggerAutoSync() {
        // Finds the desktop's address first, because it can differ from the saved one.
        lanSyncScope.launch {
            val currentAuth = withContext(Dispatchers.IO) { settingsManager.getSyncAuthToken() }
            if (currentAuth.isBlank()) return@launch

            val desktopOnWifi = checkDesktopAtEachAddress(addressesFoundOnWifi())
            if (desktopOnWifi.outcome == DesktopCheckOutcome.REACHED) {
                settingsManager.saveSyncIpAddress(desktopOnWifi.address)
            }

            performSilentSync()
        }
    }

    private suspend fun performSilentSync(waitForLock: Boolean = false): Boolean? = coroutineScope {
        val silentSync = async { runSilentSync(waitForLock) }
        try {
            silentSync.await()
        } catch (stoppedForManualSync: CancellationException) {
            ensureActive()
            null
        }
    }

    // Returns null if skipped due to lock contention, preserving the current watchdog backoff state.
    private suspend fun runSilentSync(waitForLock: Boolean): Boolean? = withContext(Dispatchers.IO) {
        // Obtains syncMutex to isolate background sync runs without locking local editor saves.
        val gotLock = if (waitForLock) {
            withTimeoutOrNull(STOPPED_SYNC_MAX_WAIT) { syncMutex.lock() } != null
        } else {
            syncMutex.tryLock()
        }
        if (!gotLock) {
            return@withContext null
        }
        runningSync = coroutineContext.job
        try {
            val exchange = exchangeChangesWithDesktop()
            if (exchange.wasClean) {
                rememberLastSyncResult(statusAfterCleanSync(exchange.changesWaitingOnDesktop))
                true
            } else {
                rememberLastSyncResult(LanSyncStatus.PartialSync)
                false
            }
        } catch (e: LanSyncSchemaMismatchException) {
            LanSyncLog.e("auto sync blocked by schema mismatch: ${e.message}", e)
            rememberLastSyncResult(LanSyncStatus.UpdateBothDevices)
            false
        } catch (_: IOException) {
            rememberLastSyncResult(LanSyncStatus.DesktopNotReachable)
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            rememberLastSyncResult(if (e.meansClocksDiffer()) LanSyncStatus.ClocksDiffer else LanSyncStatus.SyncError(e.javaClass.simpleName))
            false
        } finally {
            runningSync = null
            syncMutex.unlock()
        }
    }

    /** Syncs with the saved address without showing it. */
    fun triggerFastSync() {
        // Syncs only when a desktop is paired.
        lanSyncScope.launch {
            val currentAuth = settingsManager.getSyncAuthToken()
            if (currentAuth.isBlank()) return@launch

            performSilentSync()
        }
    }

    /** Sends the last changes when the app leaves the screen. */
    fun syncBeforeLeaving() {
        // Waits for a running sync, so the newest changes are sent too.
        lanSyncScope.launch {
            if (settingsManager.getSyncAuthToken().isBlank()) return@launch

            performSilentSync(waitForLock = true)
        }
    }

    /** Starts syncing again and again while the app is on screen. */
    fun startForegroundWatchdog() {
        if (watchdogJob?.isActive == true) return

        // Syncs after each pause, and pauses longer while the desktop doesn't answer.
        watchdogJob = lanSyncScope.launch {
            var currentDelay = 1500L
            val maxDelay = 30000L // Cap at 30 seconds

            while (true) {
                delay(currentDelay.milliseconds)

                if (settingsManager.getSyncIpAddress().isNotBlank()) {
                    val success = performSilentSync()

                    currentDelay = when (success) {
                        // Reset to aggressive polling if the server is alive
                        true -> 1500L
                        // Back off exponentially if the server is dead
                        false -> (currentDelay * 2).coerceAtMost(maxDelay)
                        // Preserve the delay if the sync was skipped due to lock contention
                        null -> currentDelay
                    }

                    reconcileMediaIfDue()
                }
            }
        }
    }

    /** Stops the regular background syncs. */
    fun stopForegroundWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = null
    }

    /** Stops every LAN sync, waits until it has stopped, and lets no other one start. */
    suspend fun stopForGood() {
        lanSyncScope.stopAndWait()
    }
}
