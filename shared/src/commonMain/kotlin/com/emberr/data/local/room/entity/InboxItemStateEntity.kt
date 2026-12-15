package com.emberr.data.local.room.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "inbox_item_states")
data class InboxItemStateEntity(
    @PrimaryKey val itemKey: String,
    val isRead: Boolean,
    val isArchived: Boolean,
    val itemDate: String,
    val updatedAt: Long
)
