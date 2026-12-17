// The plugin_settings table: one row per plugin saying whether it is on, synced to every device.
package com.emberr.data.local.room.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** One plugin's on or off switch; pluginId is the plugin's saved name, so rows from a newer app are kept and synced as they are. */
@Serializable
@Entity(tableName = "plugin_settings")
data class PluginSettingEntity(
    @PrimaryKey val pluginId: String,
    val isEnabled: Boolean,
    val updatedAt: Long
)
