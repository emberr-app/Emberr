package com.emberr.domain.selfhost.sync

import com.emberr.domain.selfhost.crypto.SecureSyncKeyStorage

class SelfHostDisconnector(
    private val foregroundSyncPoller: ForegroundSyncPoller,
    private val selfHostSyncScheduler: SelfHostSyncScheduler,
    private val secureSyncKeyStorage: SecureSyncKeyStorage,
    private val selfHostConnectionState: SelfHostConnectionState
) {
    fun disconnect() {
        foregroundSyncPoller.stop()
        try {
            selfHostSyncScheduler.cancelAll()
        } catch (cause: Exception) {
            SelfHostSyncLog.e("SelfHostDisconnector: failed to cancel scheduled sync jobs", cause)
        }

        secureSyncKeyStorage.clearAll()
        selfHostConnectionState.refresh()
    }
}
