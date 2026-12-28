// The new_item_defaults table: what new events and to-dos start with, synced to every device.
package com.emberr.data.local.room.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

const val TIMED_REMINDERS_DEFAULT_ID = "timed_reminders"
const val ALL_DAY_REMINDERS_DEFAULT_ID = "all_day_reminders"
const val DURATION_DEFAULT_ID = "duration"

/** One chosen default: reminders as minutes before the start like "0,10" (an empty text means none), or the duration in minutes like "30". */
@Serializable
@Entity(tableName = "new_item_defaults")
data class NewItemDefaultEntity(
    @PrimaryKey val settingId: String,
    val value: String,
    val updatedAt: Long
)
