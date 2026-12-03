package com.emberr.domain.sync

import com.emberr.data.local.prefs.SettingsManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Clock

private const val SAVE_AT_MOST_EVERY_MS = 60_000L

class LanLastSyncState(private val settingsManager: SettingsManager) {
    private val _lastSyncedAt = MutableStateFlow(settingsManager.getLanLastSyncTimestamp())
    val lastSyncedAt = _lastSyncedAt.asStateFlow()

    private var lastSavedAt = _lastSyncedAt.value

    fun markSyncedNow() {
        val now = Clock.System.now().toEpochMilliseconds()
        _lastSyncedAt.value = now
        if (now - lastSavedAt >= SAVE_AT_MOST_EVERY_MS) {
            settingsManager.saveLanLastSyncTimestamp(now)
            lastSavedAt = now
        }
    }
}
