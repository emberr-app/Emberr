package com.emberr.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.emberr.data.local.room.entity.BirthdayReminderSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BirthdayReminderSettingsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: BirthdayReminderSettingsEntity)

    @Query("SELECT * FROM birthday_reminder_settings LIMIT 1")
    fun observeSettings(): Flow<BirthdayReminderSettingsEntity?>

    @Query("SELECT * FROM birthday_reminder_settings LIMIT 1")
    suspend fun getSettings(): BirthdayReminderSettingsEntity?
}
