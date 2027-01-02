// Checks for cloud changes regularly while the app runs.
package com.emberr.domain.cloud.sync

import com.emberr.core.coroutines.stopAndWait
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.minutes

/** Whether the last media pass ended with files still to send or fetch. */
internal fun lastMediaPassLeftFilesBehind(lastMediaPass: CloudMediaPassResult?): Boolean {
    if (lastMediaPass == null) return false
    return lastMediaPass.stoppedBeforeTheEnd ||
        lastMediaPass.filesNotSentCount > 0 ||
        lastMediaPass.filesNotReceivedCount > 0 ||
        lastMediaPass.filesWaitingForUploadCount > 0
}

/** Syncs every few minutes when there is something to sync. */
class CloudSyncPoller(private val cloudSyncEngine: CloudSyncEngine) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var pollingJob: Job? = null

    /** Starts checking, unless it already does. */
    fun start() {
        if (pollingJob?.isActive == true) return
        // Looks for work after each pause, and retries media files that were left behind.
        pollingJob = scope.launch {
            while (isActive) {
                delay(POLL_INTERVAL)
                val result = cloudSyncEngine.syncAutomaticallyIfThereIsWork()
                if (result == null && lastMediaPassLeftFilesBehind(cloudSyncEngine.status.value.lastMediaPass)) {
                    cloudSyncEngine.startMediaPassUnlessRunning()
                }
            }
        }
    }

    /** Stops checking without waiting for a check that runs. */
    fun stop() {
        pollingJob?.cancel()
        pollingJob = null
    }

    /** Stops checking, waits until a running check has stopped, and lets no other one start. */
    suspend fun stopForGood() {
        scope.stopAndWait()
    }

    private companion object {
        val POLL_INTERVAL = 2.minutes
    }
}
