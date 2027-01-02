// Checks the self-hosted server for changes regularly while the app is open.
package com.emberr.domain.selfhost.sync

import com.emberr.core.coroutines.stopAndWait
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.selfhost.webdav.WebDavSyncClient
import com.emberr.domain.selfhost.webdav.WebDavSyncPaths
import com.emberr.domain.sync.SyncNetworkRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.seconds

/** Syncs with the user's server every few minutes when one side changed. */
class ForegroundSyncPoller(
    private val webDavSyncClient: WebDavSyncClient,
    private val selfHostSyncEngine: SelfHostSyncEngine,
    private val settingsManager: SettingsManager,
    private val syncNetworkRule: SyncNetworkRule
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val manifestJson = Json { ignoreUnknownKeys = true }
    private var pollingJob: Job? = null
    private var pollCount = 0

    fun start() {
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch {
            while (isActive) {
                delay(POLL_INTERVAL)
                try {
                    pollOnce()
                } catch (cause: CancellationException) {
                    throw cause
                } catch (cause: Exception) {
                    SelfHostSyncLog.e("ForegroundSyncPoller: poll failed, will retry next interval", cause)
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

    private suspend fun pollOnce() {
        if (!syncNetworkRule.isOnAllowedNetwork()) return
        if (!hasServerOrLocalChanges()) return
        scope.launch {
            selfHostSyncEngine.runSync()
            selfHostSyncEngine.syncMedia()
        }.join()
    }

    suspend fun hasServerOrLocalChanges(): Boolean {
        pollCount++
        val supportsETags = settingsManager.getSelfHostSupportsETags()
            ?: webDavSyncClient.checkETagSupport().also { settingsManager.saveSelfHostSupportsETags(it) }

        // ETags are a fast-path optimization, not a guarantee - some servers/proxies behind them return
        // a weak ETag (e.g. derived from mtime/size) that doesn't reliably change on every mutation,
        // which would make checkViaETag falsely conclude "unchanged" and silently mask real remote
        // changes for as long as the app stays foregrounded. Periodically force the slower but
        // authoritative timestamp check regardless, so a flaky ETag can't permanently hide a pull.
        val useEtag = supportsETags && pollCount % FORCE_TIMESTAMP_CHECK_EVERY != 0
        val remoteChanged = if (useEtag) checkViaETag() else checkViaTimestamp()
        val hasUnsentLocalChanges = selfHostSyncEngine.hasPendingLocalChanges()
        SelfHostSyncLog.d("ForegroundSyncPoller: remoteChanged=$remoteChanged, hasUnsentLocalChanges=$hasUnsentLocalChanges")
        return remoteChanged || hasUnsentLocalChanges
    }

    private suspend fun checkViaETag(): Boolean {
        val currentEtag = webDavSyncClient.getResourceInfo(WebDavSyncPaths.MANIFEST_FILE)?.etag
            ?: return checkViaTimestamp()
        val previousEtag = settingsManager.getSelfHostManifestEtag()
        settingsManager.saveSelfHostManifestEtag(currentEtag)
        return previousEtag == null || previousEtag != currentEtag
    }

    private suspend fun checkViaTimestamp(): Boolean {
        val raw = webDavSyncClient.downloadAndDecryptJson(WebDavSyncPaths.MANIFEST_FILE) ?: return false
        val manifest = try {
            manifestJson.decodeFromString(SelfHostManifest.serializer(), raw)
        } catch (cause: Exception) {
            SelfHostSyncLog.e("ForegroundSyncPoller: could not parse manifest during poll", cause)
            return false
        }
        val lastSyncTimestamp = settingsManager.getSelfHostLastSyncTimestamp()
        return manifest.entries.any { it.updatedAt > lastSyncTimestamp }
    }

    private companion object {
        val POLL_INTERVAL = 120.seconds
        const val FORCE_TIMESTAMP_CHECK_EVERY = 5
    }
}
