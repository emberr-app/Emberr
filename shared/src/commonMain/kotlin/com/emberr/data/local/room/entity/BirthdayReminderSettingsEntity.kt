package com.emberr.data.local.room.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

const val BIRTHDAY_REMINDER_SETTINGS_ID = "account"

@Serializable
@Entity(tableName = "birthday_reminder_settings")
data class BirthdayReminderSettingsEntity(
    @PrimaryKey val settingsId: String = BIRTHDAY_REMINDER_SETTINGS_ID,
    val isEnabled: Boolean,
    val minuteOfDay: Int,
    val updatedAt: Long
)
