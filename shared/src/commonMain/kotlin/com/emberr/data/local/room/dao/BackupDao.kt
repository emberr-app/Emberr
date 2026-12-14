package com.emberr.data.local.room.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.CanvasEdgeEntity
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.data.local.room.entity.CanvasStrokeEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.PropertyTagEntity
import com.emberr.data.local.room.entity.SpaceEntity

@Dao
interface BackupDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpaces(spaces: List<SpaceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(notes: List<NoteMetadataEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolders(folders: List<FolderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlocks(blocks: List<NoteBlockEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPropertyTags(tags: List<PropertyTagEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomProperties(properties: List<CustomPropertyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaskOccurrenceChanges(changes: List<TaskOccurrenceChangeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCanvasNodes(nodes: List<CanvasNodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCanvasEdges(edges: List<CanvasEdgeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCanvasStrokes(strokes: List<CanvasStrokeEntity>)

    @Query("DELETE FROM notes_metadata WHERE spaceId NOT IN (:spaceIdsToKeep) OR trashedAt IS NOT NULL")
    suspend fun deleteNotesOutsideSpacesOrInTrash(spaceIdsToKeep: List<String>)

    @Query("DELETE FROM notes_metadata WHERE spaceId = :spaceId AND isDaily = 0 AND noteId NOT IN (:noteIdsToKeep)")
    suspend fun deleteNotesInSpaceThatAreNotDailyExcept(spaceId: String, noteIdsToKeep: List<String>)

    @Query("DELETE FROM notes_metadata WHERE noteId IN (:noteIds)")
    suspend fun deleteNotes(noteIds: List<String>)

    @Query("SELECT * FROM notes_metadata WHERE spaceId = :spaceId")
    suspend fun getNotesInSpace(spaceId: String): List<NoteMetadataEntity>

    @Query(
        "SELECT note_blocks.* FROM note_blocks JOIN notes_metadata ON note_blocks.noteId = notes_metadata.noteId " +
                "WHERE notes_metadata.spaceId = :spaceId"
    )
    suspend fun getBlocksInSpace(spaceId: String): List<NoteBlockEntity>

    @Query("DELETE FROM notes_metadata WHERE spaceId = :spaceId AND isDaily = 1 AND dateString = :dateString")
    suspend fun deleteDailyNote(spaceId: String, dateString: String)

    @Query("DELETE FROM notes_metadata WHERE noteId = :noteId")
    suspend fun deleteNote(noteId: String)

    @Query("DELETE FROM notes_metadata WHERE spaceId = :spaceId AND isDaily = 1 AND noteId NOT IN (SELECT noteId FROM note_blocks)")
    suspend fun deleteDailyNotesWithoutBlocks(spaceId: String)

    @Query(
        "SELECT note_blocks.* FROM note_blocks JOIN notes_metadata ON note_blocks.noteId = notes_metadata.noteId " +
                "WHERE notes_metadata.spaceId = :spaceId AND notes_metadata.isDaily = 1 AND notes_metadata.dateString != :pinnedDateString"
    )
    suspend fun getBlocksOfDatedDailyNotes(spaceId: String, pinnedDateString: String): List<NoteBlockEntity>

    @Delete
    suspend fun deleteBlocks(blocks: List<NoteBlockEntity>)

    @Query("SELECT * FROM note_blocks WHERE noteId = :noteId ORDER BY position, blockId")
    suspend fun getBlocksOfNote(noteId: String): List<NoteBlockEntity>

    @Query("UPDATE notes_metadata SET snippet = :snippet WHERE noteId = :noteId")
    suspend fun updateSnippet(noteId: String, snippet: String)

    @Query("DELETE FROM note_blocks WHERE isDeleted = 1 OR noteId NOT IN (SELECT noteId FROM notes_metadata)")
    suspend fun deleteBlocksThatAreDeletedOrHaveNoNote()

    @Query("DELETE FROM canvas_nodes WHERE isDeleted = 1 OR noteId NOT IN (SELECT noteId FROM notes_metadata)")
    suspend fun deleteCanvasNodesThatAreDeletedOrHaveNoNote()

    @Query("DELETE FROM canvas_edges WHERE isDeleted = 1 OR noteId NOT IN (SELECT noteId FROM notes_metadata)")
    suspend fun deleteCanvasEdgesThatAreDeletedOrHaveNoNote()

    @Query("DELETE FROM canvas_strokes WHERE isDeleted = 1 OR noteId NOT IN (SELECT noteId FROM notes_metadata)")
    suspend fun deleteCanvasStrokesThatAreDeletedOrHaveNoNote()

    @Query("DELETE FROM calendar_tasks WHERE blockId NOT IN (SELECT blockId FROM note_blocks)")
    suspend fun deleteCalendarTasksThatHaveNoBlock()

    @Query("DELETE FROM task_occurrence_changes WHERE blockId NOT IN (SELECT blockId FROM note_blocks)")
    suspend fun deleteTaskOccurrenceChangesThatHaveNoBlock()

    @Query("DELETE FROM calendar_events")
    suspend fun deleteAllCalendarEvents()

    @Query("DELETE FROM calendar_events WHERE isDeleted = 1")
    suspend fun deleteDeletedCalendarEvents()

    @Query("DELETE FROM calendar_event_changes WHERE isDeleted = 1 OR eventId NOT IN (SELECT eventId FROM calendar_events)")
    suspend fun deleteCalendarEventChangesThatAreDeletedOrHaveNoEvent()

    @Query(
        "DELETE FROM image_blocks WHERE NOT EXISTS " +
                "(SELECT 1 FROM note_blocks WHERE note_blocks.noteId = image_blocks.noteId AND note_blocks.blockId = image_blocks.blockId)"
    )
    suspend fun deleteImageBlocksThatHaveNoBlock()

    @Query(
        "DELETE FROM document_blocks WHERE NOT EXISTS " +
                "(SELECT 1 FROM note_blocks WHERE note_blocks.noteId = document_blocks.noteId AND note_blocks.blockId = document_blocks.blockId)"
    )
    suspend fun deleteDocumentBlocksThatHaveNoBlock()

    @Query(
        "DELETE FROM bookmark_blocks WHERE NOT EXISTS " +
                "(SELECT 1 FROM note_blocks WHERE note_blocks.noteId = bookmark_blocks.noteId AND note_blocks.blockId = bookmark_blocks.blockId)"
    )
    suspend fun deleteBookmarkBlocksThatHaveNoBlock()

    @Query(
        "DELETE FROM movie_blocks WHERE NOT EXISTS " +
                "(SELECT 1 FROM note_blocks WHERE note_blocks.noteId = movie_blocks.noteId AND note_blocks.blockId = movie_blocks.blockId)"
    )
    suspend fun deleteMovieBlocksThatHaveNoBlock()

    @Query("DELETE FROM media_references WHERE noteId NOT IN (SELECT noteId FROM notes_metadata)")
    suspend fun deleteMediaReferencesThatHaveNoNote()

    @Query("DELETE FROM spaces WHERE spaceId NOT IN (:spaceIdsToKeep) OR isDeleted = 1")
    suspend fun deleteSpacesNotKept(spaceIdsToKeep: List<String>)

    @Query("DELETE FROM folders WHERE spaceId NOT IN (:spaceIdsToKeep) OR isDeleted = 1")
    suspend fun deleteFoldersOutsideSpacesOrDeleted(spaceIdsToKeep: List<String>)

    @Query("DELETE FROM calendar_categories WHERE isDeleted = 1")
    suspend fun deleteDeletedCategories()

    @Query("DELETE FROM property_tags WHERE spaceId NOT IN (:spaceIdsToKeep) OR isDeleted = 1")
    suspend fun deletePropertyTagsOutsideSpacesOrDeleted(spaceIdsToKeep: List<String>)

    @Query("DELETE FROM custom_properties WHERE spaceId NOT IN (:spaceIdsToKeep) OR isDeleted = 1")
    suspend fun deleteCustomPropertiesOutsideSpacesOrDeleted(spaceIdsToKeep: List<String>)

    @Query("DELETE FROM chat_sessions")
    suspend fun deleteAllChatSessions()

    @Query("DELETE FROM self_host_deleted_notes")
    suspend fun deleteAllNoteTombstones()

    @Query("DELETE FROM self_host_deleted_api_configs")
    suspend fun deleteAllApiConfigTombstones()

    @Query("DELETE FROM unapplied_sync_changes")
    suspend fun deleteAllUnappliedSyncChanges()

    @Query("DELETE FROM unused_media_files")
    suspend fun deleteAllUnusedMediaFiles()

    @Query("DELETE FROM cloud_spaces")
    suspend fun deleteAllCloudSpaces()

    @Query("DELETE FROM cloud_items")
    suspend fun deleteAllCloudItems()

    @Query("DELETE FROM cloud_media_locks")
    suspend fun deleteAllCloudMediaLocks()

    @Query("DELETE FROM block_merge_bases")
    suspend fun deleteAllBlockMergeBases()

    @Query("SELECT blockDataJson FROM note_blocks")
    suspend fun getAllBlockDataJson(): List<String>

    @Query("SELECT * FROM calendar_categories")
    suspend fun getAllCategoriesIncludingDeleted(): List<CategoryEntity>
}
