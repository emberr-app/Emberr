package com.emberr.data.local.room.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "task_occurrence_changes", primaryKeys = ["blockId", "occurrenceDate"])
data class TaskOccurrenceChangeEntity(
    val blockId: String,
    val occurrenceDate: String,
    val isCancelled: Boolean = false,
    val isChecked: Boolean = false,
    val completedAt: Long? = null,
    val overrideTimestamp: Long? = null,
    val overrideDurationMinutes: Int? = null,
    val overrideText: String? = null,
    val overrideCategoryId: String? = null,
    val overrideUrl: String? = null,
    val overrideDescription: String? = null,
    val overrideLocation: String? = null,
    val overrideLocationLatitude: Double? = null,
    val overrideLocationLongitude: Double? = null,
    val overrideIsAllDay: Boolean? = null,
    val overrideAllDayLengthInDays: Int? = null,
    val overrideIsAllDayReminderOn: Boolean? = null,
    val overridePersonNoteIds: String? = null,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "0") val isDeleted: Boolean = false
)
