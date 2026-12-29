// Which plugins are on, saved in the database so the switches sync between devices.
package com.emberr.domain.plugins

import com.emberr.data.local.room.dao.PluginSettingDao
import com.emberr.data.local.room.entity.PluginSettingEntity
import com.emberr.domain.selfhost.merge.mergePluginSettings
import com.emberr.domain.sync.AutoSyncTrigger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Clock

/** Reads and saves the plugin switches, and merges the ones that arrive from other devices. */
class PluginSettingsRepository(
    private val pluginSettingDao: PluginSettingDao,
    appScope: CoroutineScope,
    private val clock: Clock = Clock.System
) {
    /** The plugins that are on; holds the defaults until the saved switches are loaded. */
    val enabledPlugins: StateFlow<Set<Plugin>> = pluginSettingDao.observeAllSettings()
        .map(::pluginsTurnedOn)
        .stateIn(appScope, SharingStarted.Eagerly, pluginsTurnedOn(savedSettings = emptyList()))

    /** Turns a plugin on or off on this device and asks sync to carry the change to the others. */
    suspend fun saveEnabled(plugin: Plugin, isEnabled: Boolean) {
        pluginSettingDao.upsert(
            PluginSettingEntity(
                pluginId = plugin.savedId,
                isEnabled = isEnabled,
                updatedAt = clock.now().toEpochMilliseconds()
            )
        )
        AutoSyncTrigger.requestSync()
    }

    /** Whether the plugin is on, read from the database and again each time its switch flips. */
    fun observeEnabled(plugin: Plugin): Flow<Boolean> = pluginSettingDao.observeAllSettings()
        .map { savedSettings -> plugin in pluginsTurnedOn(savedSettings) }
        .distinctUntilChanged()

    /** Whether the plugin is on, read straight from the database, for code such as widgets that may run before enabledPlugins has loaded. */
    suspend fun isEnabled(plugin: Plugin): Boolean = plugin in pluginsTurnedOn(pluginSettingDao.getAllSettings())

    /** Every saved switch, for sync to send. */
    suspend fun savedSettingsRows(): List<PluginSettingEntity> = pluginSettingDao.getAllSettings()

    /** Saves the switches from another device that are newer than this device's, and says whether any changed. */
    suspend fun saveIncomingSettings(incomingSettings: List<PluginSettingEntity>): Boolean {
        if (incomingSettings.isEmpty()) return false
        val localSettings = savedSettingsRows()
        val changedSettings = mergePluginSettings(localSettings, incomingSettings) - localSettings.toSet()
        changedSettings.forEach { setting -> pluginSettingDao.upsert(setting) }
        return changedSettings.isNotEmpty()
    }
}

/** The plugins that are on: the ones on by default, changed by whatever switches were saved. */
private fun pluginsTurnedOn(savedSettings: List<PluginSettingEntity>): Set<Plugin> {
    val turnedOn = Plugin.entries.filterTo(mutableSetOf<Plugin>()) { plugin -> plugin.isOnByDefault }
    for (setting in savedSettings) {
        val plugin = Plugin.named(setting.pluginId) ?: continue
        if (setting.isEnabled) turnedOn += plugin else turnedOn -= plugin
    }
    return turnedOn
}
