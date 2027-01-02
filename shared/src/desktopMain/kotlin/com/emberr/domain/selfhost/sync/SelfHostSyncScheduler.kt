// Runs the self-hosted sync on desktop: at the start, after edits, regularly and by hand.
package com.emberr.domain.selfhost.sync

import com.emberr.core.coroutines.stopAndWait
import com.emberr.domain.sync.AutoSyncTrigger
import com.emberr.domain.util.system.timeStartupStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.message_media_sync_failed
import emberr.shared.generated.resources.message_notes_not_synced
import emberr.shared.generated.resources.message_text_sync_failed
import emberr.shared.generated.resources.message_unexpected_sync_error
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/** Starts and stops the syncs with the user's own server. */
actual class SelfHostSyncScheduler(private val selfHostSyncEngine: SelfHostSyncEngine) {

    private val _isSyncActive = MutableStateFlow(false)
    actual val isSyncActive: StateFlow<Boolean> = _isSyncActive.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    actual val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private var textScope: CoroutineScope? = null
    private var mediaScope: CoroutineScope? = null
    private val syncNowScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    actual fun scheduleBackgroundSync() {
        scheduleDailySync()
        scheduleMediaSync()
    }

    private fun scheduleDailySync() {
        if (textScope?.isActive == true) {
            SelfHostSyncLog.d("Scheduler: daily text sync already scheduled, keeping it")
            return
        }
        startDailySync(syncsRightAway = false)
    }

    fun scheduleDailySyncThenMediaSync() = startDailySync(syncsRightAway = true)

    private fun startDailySync(syncsRightAway: Boolean) {
        textScope?.cancel()
        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        textScope = newScope

        newScope.launch {
            if (syncsRightAway) {
                timeStartupStep("First self-host text sync") { selfHostSyncEngine.runSync() }
                SelfHostSyncLog.d("Scheduler: first text sync finished, starting media sync")
                scheduleMediaSync(syncsRightAway = true)
            }
            while (isActive) {
                delay(24.hours)
                selfHostSyncEngine.runSync()
            }
        }

        AutoSyncTrigger.syncRequests
            .debounce(5.seconds)
            .onEach {
                selfHostSyncEngine.runSync()
                selfHostSyncEngine.syncMedia()
            }
            .launchIn(newScope)
    }

    actual fun scheduleDeferredSyncAfterAppClose() = Unit

    private fun scheduleMediaSync() {
        if (mediaScope?.isActive == true) {
            SelfHostSyncLog.d("Scheduler: media sync already scheduled, keeping it")
            return
        }
        scheduleMediaSync(syncsRightAway = false)
    }

    private fun scheduleMediaSync(syncsRightAway: Boolean) {
        mediaScope?.cancel()
        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        mediaScope = newScope

        newScope.launch {
            if (!syncsRightAway) delay(6.hours)
            while (isActive) {
                SelfHostSyncLog.d("Scheduler: starting scheduled desktop media sync pass")
                selfHostSyncEngine.syncMedia()
                delay(6.hours)
            }
        }
    }

    /** Syncs text and then media right away, and keeps what went wrong for the screen. */
    actual fun syncNow() {
        SelfHostSyncLog.d("Scheduler: syncNow() running inline on desktop, text sync then media sync")
        selfHostSyncEngine.resumeAfterPause()
        // Runs beside the screen that asked, so closing it doesn't stop the sync.
        syncNowScope.launch {
            _isSyncActive.value = true
            _syncError.value = null
            try {
                val textResult = selfHostSyncEngine.runSync()
                if (textResult is SelfHostSyncResult.Failure) {
                    val message = textResult.cause.message ?: getString(Res.string.message_text_sync_failed)
                    SelfHostSyncLog.e("Scheduler: syncNow() text sync failed: $message", textResult.cause)
                    _syncError.value = message
                }
                if (textResult is SelfHostSyncResult.Success && textResult.notesNotSynced > 0) {
                    _syncError.value = getPluralString(
                        Res.plurals.message_notes_not_synced,
                        textResult.notesNotSynced,
                        textResult.notesNotSynced
                    )
                }

                val mediaResult = selfHostSyncEngine.syncMedia()
                if (mediaResult is SelfHostSyncResult.Failure) {
                    val message = mediaResult.cause.message ?: getString(Res.string.message_media_sync_failed)
                    SelfHostSyncLog.e("Scheduler: syncNow() media sync failed: $message", mediaResult.cause)
                    _syncError.value = message
                }
            } catch (cause: Exception) {
                val message = cause.message ?: getString(Res.string.message_unexpected_sync_error)
                SelfHostSyncLog.e("Scheduler: syncNow() threw unexpectedly: $message", cause)
                _syncError.value = message
            } finally {
                _isSyncActive.value = false
            }
        }
    }

    actual fun cancelSync() {
        SelfHostSyncLog.d("Scheduler: cancelSync() stopping the running sync and pausing until the app restarts")
        selfHostSyncEngine.pauseUntilAppRestart()
        selfHostSyncEngine.stopRunningSync()
    }

    /** Stops every sync, waits until it has stopped, and lets no other one start. */
    suspend fun stopForGood() {
        listOfNotNull(textScope, mediaScope, syncNowScope).forEach { scope -> scope.stopAndWait() }
        selfHostSyncEngine.stopForGood()
    }

    /** Stops the regular syncs and the running one without waiting for them. */
    actual fun cancelAll() {
        SelfHostSyncLog.d("Scheduler: cancelAll() cancelling desktop sync loops")
        textScope?.cancel()
        textScope = null
        mediaScope?.cancel()
        mediaScope = null
        selfHostSyncEngine.stopRunningSync()
    }
}