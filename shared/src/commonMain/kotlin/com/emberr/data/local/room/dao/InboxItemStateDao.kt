package com.emberr.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.emberr.data.local.room.entity.InboxItemStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InboxItemStateDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(states: List<InboxItemStateEntity>)

    @Query("SELECT * FROM inbox_item_states")
    fun observeAllStates(): Flow<List<InboxItemStateEntity>>

    @Query("SELECT * FROM inbox_item_states WHERE itemKey IN (:itemKeys)")
    suspend fun getStates(itemKeys: List<String>): List<InboxItemStateEntity>

    @Query("SELECT * FROM inbox_item_states WHERE updatedAt > :timestamp")
    suspend fun getStatesModifiedSince(timestamp: Long): List<InboxItemStateEntity>

    @Query("DELETE FROM inbox_item_states WHERE itemDate < :oldestDateKept")
    suspend fun deleteStatesOlderThan(oldestDateKept: String)
}
