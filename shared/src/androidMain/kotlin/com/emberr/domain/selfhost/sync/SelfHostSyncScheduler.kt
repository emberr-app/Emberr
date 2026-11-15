package com.emberr.domain.selfhost.sync

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.workDataOf
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.sync.AutoSyncTrigger
import com.emberr.domain.sync.syncNetworkConstraints
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.message_notes_not_synced
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getPluralString
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import com.emberr.R

actual class SelfHostSyncScheduler(
    private val context: Context,
    private val selfHostSyncEngine: SelfHostSyncEngine,
    private val foregroundSyncPoller: ForegroundSyncPoller,
    private val selfHostConnectionState: SelfHostConnectionState,
    private val settingsManager: SettingsManager
) {

    private val _isSyncActive = MutableStateFlow(false)
    actual val isSyncActive: StateFlow<Boolean> = _isSyncActive.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    actual val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())

    private val manualSyncObserver = Observer<List<WorkInfo>> { infos ->
        val active = infos.isNotEmpty() && !infos.all { it.state.isFinished }
        SelfHostSyncLog.d("Scheduler: manual sync WorkInfo update, states=${infos.map { it.state }}, active=$active")
        _isSyncActive.value = active

        val failedInfo = infos.firstOrNull { it.state == WorkInfo.State.FAILED }

        val notesNotSyncedCount = infos.firstNotNullOfOrNull { info ->
            info.outputData.getInt(SelfHostSyncWorker.KEY_NOTES_NOT_SYNCED_COUNT, 0).takeIf { it > 0 }
        }
        if (notesNotSyncedCount != null && failedInfo == null) {
            schedulerScope.launch {
                _syncError.value = getPluralString(
                    Res.plurals.message_notes_not_synced,
                    notesNotSyncedCount,
                    notesNotSyncedCount
                )
            }
        }

        if (failedInfo != null) {
            val message = failedInfo.outputData.getString(SelfHostSyncWorker.KEY_ERROR_MESSAGE)
                ?: context.getString(R.string.message_sync_failed)
            SelfHostSyncLog.e("Scheduler: manual sync chain failed: $message")
            _syncError.value = message
        }
    }

    private val schedulerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val appLifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            schedulerScope.launch {
                if (!selfHostConnectionState.isConnected.value) return@launch
                scheduleBackgroundSync()
                val isStillInForeground = withContext(Dispatchers.Main) {
                    val isInForeground = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                    if (isInForeground) foregroundSyncPoller.start()
                    isInForeground
                }
                if (!isStillInForeground) return@launch
                SelfHostSyncLog.d("Scheduler: app foregrounded, starting poller and running a baseline sync shortly")
                delay(WAIT_BEFORE_BASELINE_SYNC_AFTER_OPENING)
                selfHostSyncEngine.runBaselineSync()
            }
        }

        override fun onStop(owner: LifecycleOwner) {
            SelfHostSyncLog.d("Scheduler: app backgrounded, flushing editors to Room before the process can be killed")
            foregroundSyncPoller.stop()

            try {
                // Bounded, not unbounded - flushAllPending() -> performSave() needs SyncCoordinator.mutex,
                // which a concurrent self-host sync pass can hold for as long as its whole run takes
                // (many notes/media files over the network). An unbounded runBlocking here freezes the
                // main thread - every tap, every recomposition - for that entire duration, recoverable
                // only by force-stopping the app. A few seconds of best-effort flush is an acceptable
                // trade for never fully hanging the UI; WorkManager's deferred sync below still catches
                // whatever this timeout didn't get to.
                runBlocking { withTimeoutOrNull(FLUSH_BEFORE_BACKGROUND_TIMEOUT_MS) { ActiveEditorRegistry.flushAllPending() } }
            } catch (cause: Exception) {
                SelfHostSyncLog.e("Scheduler: synchronous flush-before-background failed", cause)
            }

            if (!selfHostConnectionState.isConnected.value) return
            if (selfHostSyncEngine.isPausedUntilAppRestart) {
                SelfHostSyncLog.d("Scheduler: not scheduling the background push, sync is paused after the user cancelled it")
                return
            }
            SelfHostSyncLog.d("Scheduler: handing the background push off to WorkManager, no in-process race")
            scheduleDeferredSyncAfterAppClose()
        }
    }

    init {
        mainHandler.post {
            ProcessLifecycleOwner.get().lifecycle.addObserver(appLifecycleObserver)
            WorkManager.getInstance(context)
                .getWorkInfosForUniqueWorkLiveData(WORK_NAME_MANUAL)
                .observeForever(manualSyncObserver)
        }

        AutoSyncTrigger.syncRequests
            .debounce(5.seconds)
            .onEach {
                if (!selfHostConnectionState.isConnected.value) return@onEach
                SelfHostSyncLog.d("Scheduler: 5s idle debounce fired, pushing text then media")
                selfHostSyncEngine.runSync()
                selfHostSyncEngine.syncMedia()
            }
            .launchIn(schedulerScope)

        // debounce() alone has no upper bound - a burst of edits closer together than 5s keeps
        // resetting its timer, so continuous typing can starve the push indefinitely. sample() is a
        // second, independent collector on the same shared flow that guarantees a push at least every
        // 15s while edits are ongoing, without fighting the debounce path (the sync engine's own
        // mutex/tryLock makes a redundant concurrent call from both a harmless no-op).
//        AutoSyncTrigger.syncRequests
//            .sample(15.seconds)
//            .onEach {
//                SelfHostSyncLog.d("Scheduler: 15s upper-bound sample fired during a continuous edit burst")
//                selfHostSyncEngine.runSync()
//                selfHostSyncEngine.syncMedia()
//            }
//            .launchIn(schedulerScope)
    }

    actual fun scheduleBackgroundSync() {
        val request = PeriodicWorkRequestBuilder<SelfHostSyncWorker>(BACKGROUND_SYNC_MINUTES, TimeUnit.MINUTES)
            .setInitialDelay(BACKGROUND_SYNC_MINUTES, TimeUnit.MINUTES)
            .setConstraints(allowedNetworkConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(SelfHostSyncWorker.KEY_SYNC_SCOPE to SelfHostSyncWorker.SCOPE_BACKGROUND))
            .addTag(TAG_TEXT_SYNC)
            .addTag(TAG_MEDIA_SYNC)
            .build()

        SelfHostSyncLog.d("Scheduler: enqueueing the 30-minute background sync (policy=UPDATE)")
        WorkManager.getInstance(context).apply {
            cancelUniqueWork(OLD_WORK_NAME_DAILY)
            cancelUniqueWork(OLD_WORK_NAME_MEDIA)
            enqueueUniquePeriodicWork(WORK_NAME_BACKGROUND, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }

    actual fun scheduleDeferredSyncAfterAppClose() {
        val textRequest = OneTimeWorkRequestBuilder<SelfHostSyncWorker>()
            .setConstraints(allowedNetworkConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(SelfHostSyncWorker.KEY_SYNC_SCOPE to SelfHostSyncWorker.SCOPE_TEXT))
            .addTag(TAG_TEXT_SYNC)
            .build()

        val mediaRequest = OneTimeWorkRequestBuilder<SelfHostSyncWorker>()
            .setConstraints(allowedNetworkConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(SelfHostSyncWorker.KEY_SYNC_SCOPE to SelfHostSyncWorker.SCOPE_MEDIA))
            .addTag(TAG_MEDIA_SYNC)
            .build()

        SelfHostSyncLog.d("Scheduler: enqueueing deferred post-close text sync then media sync")
        WorkManager.getInstance(context)
            .beginUniqueWork(WORK_NAME_DEFERRED, ExistingWorkPolicy.APPEND_OR_REPLACE, textRequest)
            .then(mediaRequest)
            .enqueue()
    }

    actual fun syncNow() {
        // REPLACE would cancel an already-running manual sync mid-transfer (e.g. partway through
        // uploading several media files), leaving the remote manifest and local disk mismatched until
        // the next full cycle reconciles it. KEEP below is defense in depth for the same reason - this
        // guard only covers the common case where _isSyncActive's LiveData update hasn't lagged behind
        // WorkManager's real state.
        if (_isSyncActive.value) {
            SelfHostSyncLog.d("Scheduler: syncNow() ignored, a sync is already in progress")
            return
        }
        _syncError.value = null
        selfHostSyncEngine.resumeAfterPause()

        val manualRequest = OneTimeWorkRequestBuilder<SelfHostSyncWorker>()
            .setConstraints(allowedNetworkConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(SelfHostSyncWorker.KEY_SYNC_SCOPE to SelfHostSyncWorker.SCOPE_MANUAL))
            .addTag(TAG_TEXT_SYNC)
            .addTag(TAG_MEDIA_SYNC)
            .build()

        SelfHostSyncLog.d("Scheduler: syncNow() enqueueing one manual sync, text then media, with a notification")
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME_MANUAL, ExistingWorkPolicy.KEEP, manualRequest)
    }

    actual fun cancelSync() {
        SelfHostSyncLog.d("Scheduler: cancelSync() stopping the running sync and pausing until the app restarts")
        selfHostSyncEngine.pauseUntilAppRestart()
        WorkManager.getInstance(context).apply {
            cancelUniqueWork(WORK_NAME_MANUAL)
            cancelUniqueWork(WORK_NAME_DEFERRED)
        }
        selfHostSyncEngine.stopRunningSync()
    }

    actual fun cancelAll() {
        SelfHostSyncLog.d("Scheduler: cancelAll() cancelling all self-host WorkManager jobs")
        WorkManager.getInstance(context).apply {
            cancelUniqueWork(WORK_NAME_BACKGROUND)
            cancelUniqueWork(WORK_NAME_DEFERRED)
            cancelUniqueWork(WORK_NAME_MANUAL)
        }
        foregroundSyncPoller.stop()
        selfHostSyncEngine.stopRunningSync()
    }

    private fun allowedNetworkConstraints(): Constraints =
        syncNetworkConstraints(SelfHostSyncNetwork.fromStoredName(settingsManager.getSelfHostSyncNetwork()))

    private companion object {
        const val WORK_NAME_BACKGROUND = "EmberrSelfHostBackgroundSync"
        const val OLD_WORK_NAME_DAILY = "EmberrSelfHostDailyTextSync"
        const val OLD_WORK_NAME_MEDIA = "EmberrSelfHostMediaSync"
        const val WORK_NAME_DEFERRED = "EmberrSelfHostDeferredTextSync"
        const val WORK_NAME_MANUAL = "EmberrSelfHostManualSync"
        const val TAG_TEXT_SYNC = "EmberrSelfHostTextSync"
        const val TAG_MEDIA_SYNC = "EmberrSelfHostMediaSync"
        const val FLUSH_BEFORE_BACKGROUND_TIMEOUT_MS = 3000L
        const val BACKGROUND_SYNC_MINUTES = 30L
        val WAIT_BEFORE_BASELINE_SYNC_AFTER_OPENING = 5.seconds
    }
}