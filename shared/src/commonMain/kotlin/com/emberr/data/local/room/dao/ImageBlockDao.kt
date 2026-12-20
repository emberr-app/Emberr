// Reads and writes the image_blocks projection: every image block of every note.
package com.emberr.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.emberr.data.local.room.entity.ImageBlockEntity
import com.emberr.data.local.room.entity.NoteImagePath
import kotlinx.coroutines.flow.Flow

@Dao
interface ImageBlockDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImages(images: List<ImageBlockEntity>)

    @Query("DELETE FROM image_blocks WHERE noteId = :noteId")
    suspend fun deleteByNoteId(noteId: String)

    @Query("SELECT * FROM image_blocks WHERE noteId IN (SELECT noteId FROM notes_metadata WHERE spaceId IN (:spaceIds) AND trashedAt IS NULL AND isTemplate = 0) ORDER BY noteCreatedAt DESC")
    fun getAllImagesFlow(spaceIds: List<String>): Flow<List<ImageBlockEntity>>

    @Query("SELECT COUNT(*) FROM image_blocks WHERE noteId IN (SELECT noteId FROM notes_metadata WHERE spaceId IN (:spaceIds) AND trashedAt IS NULL AND isTemplate = 0)")
    fun getImagesCount(spaceIds: List<String>): Flow<Int>

    @Query("SELECT * FROM image_blocks ORDER BY noteCreatedAt DESC")
    fun getAllImagesAcrossSpacesFlow(): Flow<List<ImageBlockEntity>>

    /** Watches the images of the rows of a database, each row's images in the order they appear in its note. */
    @Query(
        "SELECT image_blocks.noteId AS noteId, image_blocks.localFilePath AS localFilePath FROM image_blocks " +
            "INNER JOIN note_blocks ON note_blocks.noteId = image_blocks.noteId AND note_blocks.blockId = image_blocks.blockId " +
            "INNER JOIN notes_metadata ON notes_metadata.noteId = image_blocks.noteId " +
            "WHERE notes_metadata.databaseId = :databaseId AND notes_metadata.trashedAt IS NULL AND note_blocks.isDeleted = 0 " +
            "ORDER BY image_blocks.noteId ASC, note_blocks.position ASC, note_blocks.blockId ASC"
    )
    fun observeImagesOfRowsInTable(databaseId: String): Flow<List<NoteImagePath>>
}
