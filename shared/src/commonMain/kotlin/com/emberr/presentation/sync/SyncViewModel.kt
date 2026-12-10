package com.emberr.presentation.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.cloud.account.CloudAccountRepository
import com.emberr.domain.cloud.account.CloudSignInSignal
import com.emberr.domain.selfhost.sync.SelfHostConnectionState
import com.emberr.domain.selfhost.sync.SelfHostDisconnector
import com.emberr.domain.selfhost.sync.SelfHostSyncLog
import com.emberr.domain.sync.LanSyncRunner
import com.emberr.domain.sync.LanSyncServerController
import com.emberr.domain.sync.SyncPairingData
import com.emberr.domain.sync.SyncPairingState
import com.emberr.domain.sync.SyncRepository
import com.emberr.domain.sync.SyncServerStatus
import com.emberr.domain.util.system.isDesktopPlatform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SyncViewModel(
    private val syncRepository: SyncRepository,
    private val settingsManager: SettingsManager,
    private val pairingState: SyncPairingState,
    private val lanSyncServerController: LanSyncServerController,
    private val lanSyncRunner: LanSyncRunner,
    selfHostConnectionState: SelfHostConnectionState,
    private val selfHostDisconnector: Lazy<SelfHostDisconnector>,
    private val cloudAccountRepository: Lazy<CloudAccountRepository>,
    val serverStatus: StateFlow<SyncServerStatus>? = null
) : ViewModel() {

    val syncStatus = lanSyncRunner.syncStatus

    val lastSyncedAt = lanSyncRunner.lastSyncedAt

    val lastProblem = lanSyncRunner.lastProblem

    val isPaired = pairingState.isPaired

    val isSelfHostConnected by lazy { selfHostConnectionState.isConnected }

    val isSignedInToCloud = CloudSignInSignal.isSignedIn

    private val serverStartStopDispatcher = Dispatchers.IO.limitedParallelism(1)

    fun startServerForPairing() {
        viewModelScope.launch(serverStartStopDispatcher) {
            lanSyncServerController.startForPairing()
        }
    }

    fun stopServerUnlessPaired() {
        viewModelScope.launch(serverStartStopDispatcher) {
            lanSyncServerController.stopIfNotPaired()
        }
    }

    fun resetSyncStatus() = lanSyncRunner.resetSyncStatus()

    fun getSyncPort(): Int = settingsManager.getSyncPort()

    fun setSyncPort(port: Int) = settingsManager.saveSyncPort(port)

    fun generatePairingData(): SyncPairingData {
        val token = generateSecureToken()
        val encryptionKey = generateSecureToken() + generateSecureToken()
        settingsManager.saveSyncAuthToken(token)
        settingsManager.saveSyncEncryptionKey(encryptionKey)
        viewModelScope.launch { syncRepository.forgetChangesWaitingToRetry() }
        val addresses = getLocalNetworkAddresses()
        return SyncPairingData(
            ipAddress = addresses.firstOrNull().orEmpty(),
            port = settingsManager.getSyncPort(),
            authToken = token,
            encryptionKey = encryptionKey,
            otherIpAddresses = addresses.drop(1)
        )
    }

    fun applyScannedPairing(pairingData: SyncPairingData) {
        settingsManager.saveSyncIpAddress(pairingData.ipAddress)
        settingsManager.saveSyncPort(pairingData.port)
        settingsManager.saveSyncAuthToken(pairingData.authToken)
        settingsManager.saveSyncEncryptionKey(pairingData.encryptionKey)
        settingsManager.saveLastPushedTimestamp(0L)
        settingsManager.saveLastFetchedTimestamp(0L)
        pairingState.markPaired()
        lanSyncRunner.syncRightAfterPairing(pairingData.allIpAddresses)
    }

    fun unpair() {
        viewModelScope.launch {
            lanSyncRunner.stopRunningSync()

            val isCurrentlyPaired = settingsManager.getSyncIpAddress().isNotBlank() &&
                    settingsManager.getSyncAuthToken().isNotBlank()

            if (!isDesktopPlatform && isCurrentlyPaired) {
                lanSyncRunner.tellDesktopToUnpair()
            }

            pairingState.unpairLocally()
            syncRepository.forgetChangesWaitingToRetry()
            lanSyncServerController.stopNow()
            lanSyncRunner.clearSyncMessages()
        }
    }

    fun triggerManualSync() = lanSyncRunner.triggerManualSync()

    fun disconnectSelfHost(onFailure: () -> Unit) {
        try {
            selfHostDisconnector.value.disconnect()
        } catch (error: Exception) {
            SelfHostSyncLog.e("Settings: failed to disconnect self-host", error)
            onFailure()
        }
    }

    fun signOutOfCloud(onFailure: () -> Unit) {
        viewModelScope.launch {
            try {
                cloudAccountRepository.value.signOutThisDevice()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                error.printStackTrace()
                onFailure()
            }
        }
    }
}
