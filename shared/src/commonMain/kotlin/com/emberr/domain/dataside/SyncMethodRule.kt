// Decides which sync methods may touch the open data.
package com.emberr.domain.dataside

import com.emberr.domain.cloud.account.CloudSignInSignal
import com.emberr.domain.cloud.sync.CloudSyncResult
import com.emberr.domain.selfhost.sync.SelfHostConnectionState
import com.emberr.domain.sync.SyncPairingState

/** Asked by every sync engine before it reads or writes data. */
interface SyncMethodRule {

    /** Whether Emberr Cloud may sync the open data. */
    fun cloudMaySync(): Boolean

    /** What a cloud sync reports when it may not run. */
    val resultWhenCloudMayNotSync: CloudSyncResult

    /** Whether LAN sync and self-hosted sync may sync the open data. */
    fun lanAndSelfHostMaySync(): Boolean
}

/** Lets only Emberr Cloud sync the account's data, and only LAN and self-hosted sync the data on this device. */
class SyncMethodRuleForSide(private val side: DataSide) : SyncMethodRule {

    /** Only the account's data belongs in the cloud. */
    override fun cloudMaySync(): Boolean = side == DataSide.CLOUD_ACCOUNT

    override val resultWhenCloudMayNotSync: CloudSyncResult = CloudSyncResult.NotForDataOnThisDevice

    /** Only the data on this device goes to nearby devices and the user's own server. */
    override fun lanAndSelfHostMaySync(): Boolean = side == DataSide.ON_THIS_DEVICE
}

/** For a device with a single set of data: the cloud waits for the other methods to be off, and they wait for a sign-out. */
class SyncMethodRuleForSharedData(
    private val selfHostConnectionState: SelfHostConnectionState,
    private val syncPairingState: SyncPairingState
) : SyncMethodRule {

    /** True while no server is connected and no device is paired. */
    override fun cloudMaySync(): Boolean =
        !selfHostConnectionState.isConnected.value && !syncPairingState.isPaired.value

    override val resultWhenCloudMayNotSync: CloudSyncResult = CloudSyncResult.AnotherSyncMethodIsOn

    /** True while nobody is signed in to Emberr Cloud. */
    override fun lanAndSelfHostMaySync(): Boolean = !CloudSignInSignal.isSignedIn.value
}
