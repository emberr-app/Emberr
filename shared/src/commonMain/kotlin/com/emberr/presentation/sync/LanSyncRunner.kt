package com.emberr.presentation.sync

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.sync.DesktopCheckOutcome
import com.emberr.domain.sync.LanLastSyncState
import com.emberr.domain.sync.LanSyncLog
import com.emberr.domain.sync.LanSyncSchemaMismatchException
import com.emberr.domain.sync.SyncClient
import com.emberr.domain.sync.SyncEnvelope
import com.emberr.domain.sync.SyncRepository
import com.emberr.domain.sync.discovery.SyncDiscoveryManager
import com.emberr.domain.sync.meansClocksDiffer
import com.emberr.domain.sync.mustStartOverWithDesktop
import com.emberr.domain.sync.sinceWithSafetyOverlap
import io.ktor.client.plugins.ClientRequestException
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

class LanSyncRunner(
    private val syncRepository: SyncRepository,
    private val settingsManager: SettingsManager,
    private val syncClient: SyncClient,
    private val discoveryManager: SyncDiscoveryManager,
    private val lastSyncState: LanLastSyncState
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _syncStatus = MutableStateFlow<LanSyncStatus>(LanSyncStatus.Idle)
    val syncStatus = _syncStatus.asStateFlow()

    val lastSyncedAt = lastSyncState.lastSyncedAt

    private val _lastProblem = MutableStateFlow<LanSyncStatus?>(null)
    val lastProblem = _lastProblem.asStateFlow()

    // Prevents concurrent sync cycles (e.g. manual trigger vs background watchdog) from executing simultaneously.
    private val syncMutex = Mutex()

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

    fun forgetLastSync() {
        _syncStatus.value = LanSyncStatus.Idle
        _lastProblem.value = null
    }

    suspend fun stopRunningSync() {
        runningSync?.cancelAndJoin()
    }

    suspend fun tellDesktopToUnpair() {
        withTimeoutOrNull(UNPAIR_REQUEST_MAX_WAIT) { syncClient.requestUnpair() }
    }

    fun syncRightAfterPairing(addressesToTry: List<String>) {
        scope.launch {
            syncRepository.forgetChangesWaitingToRetry()
            syncWithDesktop(addressesToTry)
        }
    }

    fun triggerManualSync() {
        scope.launch { syncWithDesktop(listOf(settingsManager.getSyncIpAddress())) }
    }

    private fun showResult(status: LanSyncStatus) {
        _syncStatus.value = status
        recordOutcome(status)
    }

    private fun recordOutcome(status: LanSyncStatus) {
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

        // Collecting and pushing changes run without holding SyncCoordinator.mutex.
        // Database writes acquire the mutex per envelope inside applyRemoteChanges.
        val syncStart = System.currentTimeMillis()
        val lastPushedTimestamp = settingsManager.getLastPushedTimestamp()
        val lastFetchedTimestamp = settingsManager.getLastFetchedTimestamp()

        try {
            val desktop = reachPairedDesktop(addressesToTry)
            when (desktop.outcome) {
                DesktopCheckOutcome.REACHED -> settingsManager.saveSyncIpAddress(desktop.address)
                DesktopCheckOutcome.NOT_PAIRED_WITH_THIS_PHONE -> {
                    showResult(LanSyncStatus.PairAgain)
                    return
                }
                DesktopCheckOutcome.CLOCKS_DIFFER -> {
                    showResult(LanSyncStatus.ClocksDiffer)
                    return
                }
                DesktopCheckOutcome.NEEDS_UPDATE -> {
                    showResult(LanSyncStatus.UpdateBothDevices)
                    return
                }
                DesktopCheckOutcome.NO_ANSWER -> {
                    showResult(LanSyncStatus.DesktopNotReachable)
                    return
                }
            }

            val localChanges = syncRepository.collectLocalChanges(sinceWithSafetyOverlap(lastPushedTimestamp), uploadMedia = true)
            val pushedCleanly = syncClient.pushChanges(localChanges)
            if (pushedCleanly) rememberCleanPush(syncStart, localChanges)

            _syncStatus.value = LanSyncStatus.FetchingFromDesktop
            val fetched = syncClient.fetchChanges(sinceWithSafetyOverlap(lastFetchedTimestamp))
            val startedOver = startOverIfThisIsADifferentDesktop(
                reportedDesktopId = fetched.desktopId,
                thisSyncStartedFromScratch = lastPushedTimestamp == 0L && lastFetchedTimestamp == 0L
            )
            val appliedCleanly = syncRepository.applyRemoteChanges(fetched.changes)
            if (appliedCleanly && !startedOver) settingsManager.saveLastFetchedTimestamp(fetched.serverSnapshotAt ?: syncStart)

            if (pushedCleanly && appliedCleanly && !startedOver) {
                showResult(statusAfterCleanSync(fetched.changesWaitingToRetry, successStatus = LanSyncStatus.Success))

                // Reconcile files after a successful sync.
                syncRepository.reconcileMedia()
            } else {
                showResult(LanSyncStatus.PartialSync)
            }

        } catch (e: LanSyncSchemaMismatchException) {
            LanSyncLog.e("manual sync blocked by schema mismatch: ${e.message}", e)
            showResult(LanSyncStatus.UpdateBothDevices)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            LanSyncLog.e("manual sync lost the desktop: ${e.message}", e)
            showResult(LanSyncStatus.DesktopNotReachable)
        } catch (e: Exception) {
            e.printStackTrace()
            val clocksDiffer = (e as? ClientRequestException)?.meansClocksDiffer() == true
            showResult(if (clocksDiffer) LanSyncStatus.ClocksDiffer else LanSyncStatus.Failed(e.message))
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
        val answers = mutableListOf<DesktopCheck>()
        val reached = channelFlow {
            addresses.filter { it.isNotBlank() }.distinct().forEach { address ->
                launch { send(DesktopCheck(address, syncClient.checkDesktopAt(address))) }
            }
        }
            .onEach { answers += it }
            .firstOrNull { it.outcome == DesktopCheckOutcome.REACHED }

        return reached
            ?: answers.firstOrNull { it.outcome != DesktopCheckOutcome.NO_ANSWER }
            ?: DesktopCheck(addresses.firstOrNull().orEmpty(), DesktopCheckOutcome.NO_ANSWER)
    }

    private suspend fun addressesFoundOnWifi(): List<String> {
        discoveryManager.startScanning()
        try {
            repeat(WIFI_SEARCH_CHECKS) {
                delay(WIFI_SEARCH_CHECK_INTERVAL)
                val devices = discoveryManager.discoveredDevices.value
                if (devices.isNotEmpty()) return devices.map { it.ipAddress }
            }
            return emptyList()
        } finally {
            discoveryManager.stopScanning()
        }
    }

    private suspend fun rememberCleanPush(syncStart: Long, pushedChanges: List<SyncEnvelope>) = withContext(NonCancellable) {
        settingsManager.saveLastPushedTimestamp(syncStart)
        syncRepository.rememberChangesSentToDesktop(pushedChanges)
    }

    private suspend fun statusAfterCleanSync(changesWaitingOnDesktop: Int, successStatus: LanSyncStatus): LanSyncStatus {
        val changesWaiting = syncRepository.countChangesWaitingToRetry() + changesWaitingOnDesktop
        return if (changesWaiting == 0) successStatus else LanSyncStatus.SyncedWithUnsavedItems(changesWaiting)
    }

    fun triggerAutoSync() {
        scope.launch {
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
            val syncStart = System.currentTimeMillis()
            val lastPushedTimestamp = settingsManager.getLastPushedTimestamp()
            val lastFetchedTimestamp = settingsManager.getLastFetchedTimestamp()

            val localChanges = syncRepository.collectLocalChanges(sinceWithSafetyOverlap(lastPushedTimestamp), uploadMedia = true)
            val pushedCleanly = syncClient.pushChanges(localChanges)
            if (pushedCleanly) rememberCleanPush(syncStart, localChanges)

            val fetched = syncClient.fetchChanges(sinceWithSafetyOverlap(lastFetchedTimestamp))
            val startedOver = startOverIfThisIsADifferentDesktop(
                reportedDesktopId = fetched.desktopId,
                thisSyncStartedFromScratch = lastPushedTimestamp == 0L && lastFetchedTimestamp == 0L
            )
            val appliedCleanly = syncRepository.applyRemoteChanges(fetched.changes)
            if (appliedCleanly && !startedOver) settingsManager.saveLastFetchedTimestamp(fetched.serverSnapshotAt ?: syncStart)

            if (pushedCleanly && appliedCleanly && !startedOver) {
                recordOutcome(statusAfterCleanSync(fetched.changesWaitingToRetry, successStatus = LanSyncStatus.SyncedSuccessfully))
                true
            } else {
                recordOutcome(LanSyncStatus.PartialSync)
                false
            }
        } catch (e: LanSyncSchemaMismatchException) {
            LanSyncLog.e("auto sync blocked by schema mismatch: ${e.message}", e)
            recordOutcome(LanSyncStatus.UpdateBothDevices)
            false
        } catch (_: IOException) {
            recordOutcome(LanSyncStatus.DesktopOffline)
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            val clocksDiffer = (e as? ClientRequestException)?.meansClocksDiffer() == true
            recordOutcome(if (clocksDiffer) LanSyncStatus.ClocksDiffer else LanSyncStatus.SyncError(e.javaClass.simpleName))
            false
        } finally {
            runningSync = null
            syncMutex.unlock()
        }
    }

    fun triggerFastSync() {
        scope.launch {
            val currentAuth = settingsManager.getSyncAuthToken()
            if (currentAuth.isBlank()) return@launch

            performSilentSync()
        }
    }

    fun syncBeforeLeaving() {
        scope.launch {
            if (settingsManager.getSyncAuthToken().isBlank()) return@launch

            performSilentSync(waitForLock = true)
        }
    }

    fun startForegroundWatchdog() {
        if (watchdogJob?.isActive == true) return

        watchdogJob = scope.launch {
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

    fun stopForegroundWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = null
    }
}
