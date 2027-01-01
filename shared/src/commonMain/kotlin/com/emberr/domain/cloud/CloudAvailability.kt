// Decides whether this device may show and run Emberr Cloud.
package com.emberr.domain.cloud

import com.emberr.data.local.prefs.SettingsManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/** Says yes in debug builds and on devices where a beta tester unlocked Emberr Cloud. */
class CloudAvailability(private val settingsManager: SettingsManager, isDebugBuild: Boolean) {

    private val mutableIsAvailable = MutableStateFlow(isDebugBuild || settingsManager.isCloudUnlocked())
    val isAvailable: StateFlow<Boolean> = mutableIsAvailable.asStateFlow()

    /** Turns Emberr Cloud on for this device, for good. */
    fun unlock() {
        settingsManager.saveCloudUnlocked()
        mutableIsAvailable.value = true
    }

    /** Waits until Emberr Cloud may run, which is at once on a device that already has it. */
    suspend fun awaitAvailable() {
        isAvailable.first { isCloudAvailable -> isCloudAvailable }
    }
}
