// Reads and saves the plugin on or off switches.
package com.emberr.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.emberr.data.local.room.entity.PluginSettingEntity
import kotlinx.coroutines.flow.Flow

/** Room queries for the plugin_settings table. */
@Dao
interface PluginSettingDao {

    /** Saves a plugin's switch, replacing the row it already has. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: PluginSettingEntity)

    /** Every saved plugin switch, again each time one changes. */
    @Query("SELECT * FROM plugin_settings")
    fun observeAllSettings(): Flow<List<PluginSettingEntity>>

    /** Every saved plugin switch, including ones from a newer app this version doesn't know. */
    @Query("SELECT * FROM plugin_settings")
    suspend fun getAllSettings(): List<PluginSettingEntity>
}
