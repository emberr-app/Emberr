// Knows which network the user lets sync use, and whether the device is on it.
package com.emberr.domain.sync

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.selfhost.sync.MeteredNetworkChecker
import com.emberr.domain.selfhost.sync.SelfHostSyncNetwork
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keeps sync on the network the user picked: Wi-Fi, mobile data or both. */
class SyncNetworkRule(
    private val settingsManager: SettingsManager,
    private val meteredNetworkChecker: MeteredNetworkChecker
) {

    private val mutableChosenNetworkState = MutableStateFlow(
        SelfHostSyncNetwork.fromStoredName(settingsManager.getSelfHostSyncNetwork())
    )
    val chosenNetworkState: StateFlow<SelfHostSyncNetwork> = mutableChosenNetworkState.asStateFlow()

    /** The picked network at this moment. */
    fun chosenNetwork(): SelfHostSyncNetwork = chosenNetworkState.value

    /** Saves the network sync may use and tells every open page about it. */
    fun chooseNetwork(network: SelfHostSyncNetwork) {
        settingsManager.saveSelfHostSyncNetwork(network.name)
        mutableChosenNetworkState.value = network
    }

    /** Tells whether sync may run on the current network. */
    fun isOnAllowedNetwork(): Boolean =
        chosenNetwork().allowsSync(meteredNetworkChecker.isOnMeteredNetwork())
}
