// Reads and saves what new events and to-dos start with.
package com.emberr.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.emberr.data.local.room.entity.NewItemDefaultEntity
import kotlinx.coroutines.flow.Flow

/** Room queries for the new_item_defaults table. */
@Dao
interface NewItemDefaultDao {

    /** Saves one default, replacing the row it already has. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: NewItemDefaultEntity)

    /** Every saved row, again each time one changes. */
    @Query("SELECT * FROM new_item_defaults")
    fun observeAllSettings(): Flow<List<NewItemDefaultEntity>>

    /** Every saved row; a default that was never changed has none. */
    @Query("SELECT * FROM new_item_defaults")
    suspend fun getAllSettings(): List<NewItemDefaultEntity>
}
