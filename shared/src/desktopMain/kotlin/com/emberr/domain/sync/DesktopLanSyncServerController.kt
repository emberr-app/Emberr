// Opens and closes the LAN sync server on desktop.
package com.emberr.domain.sync

import com.emberr.core.desktop.DesktopAppStorage
import com.emberr.core.security.SyncEncryptionManager
import com.emberr.core.security.SyncHmacSigner
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.sync.discovery.SyncDiscoveryManager
import java.io.File

/** Keeps the LAN sync server open while this desktop is paired or pairing. */
class DesktopLanSyncServerController(
    private val settingsManager: SettingsManager,
    private val syncRepository: SyncRepository,
    private val hmacSigner: SyncHmacSigner,
    private val syncEncryptionManager: SyncEncryptionManager,
    private val pairingState: SyncPairingState,
    private val serverAvailability: SyncServerAvailability,
    private val discoveryManager: SyncDiscoveryManager,
    private val lastSyncState: LanLastSyncState,
    private val mediaDirectory: File
) : LanSyncServerController {

    private val startStopLock = Any()
    private var runningServer: RunningSyncServer? = null
    private var isStoppedForGood = false

    override fun startIfPaired() {
        if (!pairingState.isPaired.value) {
            LanSyncLog.d("LanSyncServer: not paired, leaving the sync port closed")
            return
        }
        startServer("this desktop is paired")
    }

    override fun startForPairing() {
        startServer("the pairing dialog is open")
    }

    override fun stopIfNotPaired() {
        if (pairingState.isPaired.value) return
        stopServer("pairing was not completed")
    }

    override fun stopNow() {
        stopServer("this desktop was unpaired")
    }

    /** Closes the server and lets no other one start, for when its data is being closed. */
    fun stopForGood() {
        synchronized(startStopLock) { isStoppedForGood = true }
        stopServer("its data is being closed")
    }

    /** Opens the port and announces this desktop, unless that already happened. */
    private fun startServer(reason: String) {
        synchronized(startStopLock) {
            if (runningServer != null || isStoppedForGood) return

            val startedServer = startSyncServer(
                settingsManager,
                syncRepository,
                hmacSigner,
                syncEncryptionManager,
                pairingState,
                serverAvailability,
                lastSyncState,
                mediaDirectory
            )

            if (startedServer == null) {
                LanSyncLog.d("LanSyncServer: could not start even though $reason")
                return
            }

            runningServer = startedServer
            discoveryManager.startBroadcasting(currentSyncPort(), DESKTOP_DEVICE_NAME)
            LanSyncLog.d("LanSyncServer: listening on port ${currentSyncPort()} because $reason")
        }
    }

    private fun stopServer(reason: String) {
        synchronized(startStopLock) {
            val serverToStop = runningServer ?: return

            discoveryManager.stopBroadcasting()
            serverToStop.stop()
            runningServer = null
            serverAvailability.markIdle()
            LanSyncLog.d("LanSyncServer: stopped and stopped broadcasting because $reason")
        }
    }

    private fun currentSyncPort(): Int =
        settingsManager.getSyncPort().let { if (it <= 0) defaultSyncPortFor(DesktopAppStorage.isDebugBuild) else it }

    private companion object {
        const val DESKTOP_DEVICE_NAME = "Emberr Desktop"
    }
}
