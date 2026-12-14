package com.emberr.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.emberr.data.local.room.entity.NoteBlockEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockDao {
    @Query("SELECT * FROM note_blocks WHERE noteId = :noteId AND isDeleted = 0 ORDER BY position ASC, blockId ASC")
    suspend fun getBlocksForNote(noteId: String): List<NoteBlockEntity>

    @Query("SELECT * FROM note_blocks WHERE noteId = :noteId AND isDeleted = 0 ORDER BY position ASC, blockId ASC")
    fun observeBlocksForNote(noteId: String): Flow<List<NoteBlockEntity>>

    @Query("SELECT * FROM note_blocks WHERE noteId = :noteId ORDER BY position ASC, blockId ASC")
    suspend fun getAllBlocksForNoteIncludingDeleted(noteId: String): List<NoteBlockEntity>

    @Query("SELECT DISTINCT blockId FROM note_blocks WHERE blockId IN (:blockIds)")
    suspend fun findSavedBlockIdsIncludingDeleted(blockIds: List<String>): List<String>

    @Query("SELECT DISTINCT blockId FROM note_blocks WHERE blockId IN (:blockIds) AND isDeleted = 0")
    suspend fun findLiveBlockIds(blockIds: List<String>): List<String>

    @Query(
        "SELECT DISTINCT noteId FROM note_blocks WHERE isDeleted = 0 " +
            "AND blockDataJson LIKE '%' || :query || '%' " +
            "AND noteId IN (SELECT noteId FROM notes_metadata WHERE spaceId IN (:spaceIds))"
    )
    suspend fun findNoteIdsMatchingContent(spaceIds: List<String>, query: String): List<String>

    @Query(
        "SELECT DISTINCT noteId FROM note_blocks WHERE isDeleted = 0 " +
            "AND blockDataJson GLOB :pattern " +
            "AND noteId IN (SELECT noteId FROM notes_metadata WHERE spaceId IN (:spaceIds))"
    )
    suspend fun findNoteIdsMatchingSearchPattern(spaceIds: List<String>, pattern: String): List<String>

    // Lets SQLite do the "which blocks could possibly match" filtering so cross-note search
    // only ever JSON-decodes blocks that already contain the query text.
    @Query(
        "SELECT * FROM note_blocks WHERE noteId = :noteId AND isDeleted = 0 " +
            "AND blockDataJson GLOB :pattern ORDER BY position ASC, blockId ASC"
    )
    suspend fun findMatchingBlocksForNote(noteId: String, pattern: String): List<NoteBlockEntity>

    @Query(
        "SELECT * FROM note_blocks WHERE blockId IN (SELECT blockId FROM task_occurrence_changes) " +
            "ORDER BY isDeleted DESC"
    )
    suspend fun getBlocksThatHaveTaskOccurrenceChanges(): List<NoteBlockEntity>

    @Query("SELECT * FROM note_blocks WHERE blockDataJson LIKE '%' || :text || '%'")
    suspend fun findBlocksContainingIncludingDeleted(text: String): List<NoteBlockEntity>

    @Query(
        "SELECT * FROM note_blocks WHERE isDeleted = 0 " +
            "AND blockDataJson LIKE '%' || :text || '%' " +
            "AND noteId IN (SELECT noteId FROM notes_metadata WHERE spaceId = :spaceId)"
    )
    suspend fun findLiveBlocksInSpaceContaining(spaceId: String, text: String): List<NoteBlockEntity>

    @Query(
        "SELECT note_blocks.* FROM note_blocks " +
            "INNER JOIN notes_metadata ON notes_metadata.noteId = note_blocks.noteId " +
            "WHERE notes_metadata.databaseId = :databaseId AND notes_metadata.trashedAt IS NULL " +
            "AND note_blocks.isDeleted = 0 AND note_blocks.blockDataJson LIKE '%\"type\":\"property\"%'"
    )
    fun observeLivePropertyBlocksOfRowsInTable(databaseId: String): Flow<List<NoteBlockEntity>>

    @Query(
        "SELECT note_blocks.* FROM note_blocks " +
            "INNER JOIN notes_metadata ON notes_metadata.noteId = note_blocks.noteId " +
            "WHERE notes_metadata.spaceId = :spaceId AND notes_metadata.kind = 'PERSON' AND notes_metadata.trashedAt IS NULL " +
            "AND note_blocks.isDeleted = 0 AND note_blocks.blockDataJson LIKE '%\"type\":\"person_detail\"%' " +
            "ORDER BY note_blocks.position ASC, note_blocks.blockId ASC"
    )
    fun observeLiveDetailBlocksOfPeople(spaceId: String): Flow<List<NoteBlockEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateBlock(block: NoteBlockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateBlocks(blocks: List<NoteBlockEntity>)

    @Query("DELETE FROM note_blocks WHERE noteId = :noteId")
    suspend fun deleteAllBlocksForNote(noteId: String)
}