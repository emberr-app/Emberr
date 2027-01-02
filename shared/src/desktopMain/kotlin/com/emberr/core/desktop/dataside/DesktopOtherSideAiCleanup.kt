// Keeps track of which set of data must still delete its AI data on desktop.
package com.emberr.core.desktop.dataside

import com.emberr.data.local.prefs.DesktopPreferenceStore
import com.emberr.domain.dataside.DataSide
import com.emberr.domain.dataside.OtherSideAiCleanup

private const val CLEANUP_DUE_KEY_PREFIX = "ai_cleanup_due_on_"

/** Saves a cleanup for the closed side in the settings both sides share. */
class DesktopOtherSideAiCleanup(
    private val otherSideStorage: DesktopSideStorage,
    private val sharedPreferences: DesktopPreferenceStore
) : OtherSideAiCleanup {

    /** Saves when AI was turned off, unless the other side was never opened and so holds nothing. */
    override fun rememberAiWasTurnedOff() {
        if (!otherSideStorage.databaseFile.exists()) return
        sharedPreferences.putLong(cleanupDueKey(otherSideStorage.side), System.currentTimeMillis())
    }

    /** Drops the saved cleanup of the other side. */
    override fun forget() = sharedPreferences.forgetAiCleanup(otherSideStorage.side)
}

/** When AI was turned off while this side was closed, or null when there is nothing to clean. */
fun DesktopPreferenceStore.aiCleanupDueSince(side: DataSide): Long? =
    getOrNull(cleanupDueKey(side))?.toLongOrNull()

/** Drops the saved cleanup of this side. */
fun DesktopPreferenceStore.forgetAiCleanup(side: DataSide) {
    if (getOrNull(cleanupDueKey(side)) != null) remove(cleanupDueKey(side))
}

/** The name of the setting that holds the cleanup of this side. */
private fun cleanupDueKey(side: DataSide): String = CLEANUP_DUE_KEY_PREFIX + side.savedName
