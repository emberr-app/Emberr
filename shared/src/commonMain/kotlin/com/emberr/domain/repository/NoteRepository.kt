// What the app can ask of the store that holds notes, daily pages and their blocks.
package com.emberr.domain.repository

import com.emberr.data.local.room.entity.BookmarkBlockEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.DocumentBlockEntity
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.ImageBlockEntity
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.blockposition.BlockPlace
import com.emberr.domain.blockposition.SavedBlockPosition
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.database.DatabaseCellPreset
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.DatabaseRowChange
import com.emberr.domain.database.RepeatedRowToCreate
import com.emberr.domain.database.HistoryDirection
import com.emberr.domain.database.LinkableDatabase
import com.emberr.domain.database.TagPoolCopy
import com.emberr.domain.move.NoteTarget
import com.emberr.domain.move.TableDestination
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.ReadingState
import com.emberr.domain.model.WatchState
import com.emberr.domain.model.PropertyBlock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow

/**
 * The single source of truth for accessing and modifying note data.
 * ViewModels should only talk to this interface, never directly to the database or file manager.
 */
interface NoteRepository {

    suspend fun blockIdsSavedBefore(blockIds: Collection<String>): Set<String>
    suspend fun liveBlockIdsAmong(blockIds: Collection<String>): Set<String>

    // Daily Tab operations
    suspend fun getDailyNoteMetadata(dateString: String): NoteMetadataEntity?
    suspend fun getDailyNoteMetadataInSpace(spaceId: String, dateString: String): NoteMetadataEntity?
    suspend fun getDailyNote(dateString: String): NoteContent?
    suspend fun getDailyNoteInSpace(spaceId: String, dateString: String): NoteContent?
    suspend fun getSavedDailyNoteDates(): List<String>
    suspend fun saveDailyNote(
        dateString: String,
        content: NoteContent,
        updatedAt: Long? = null,
        remoteMeta: NoteMetadataEntity? = null,
        placesFromSync: Map<String, BlockPlace>? = null
    )
    fun refreshDailyNoteCache(spaceId: String, dateString: String, content: NoteContent)
    suspend fun dedupeDuplicateDailyNotes(): Int
    suspend fun deleteDailyNoteIfLeftEmptyWhileSyncLockHeld(dateString: String)
    suspend fun deleteDailyNotesLeftEmpty(): Int
    suspend fun moveDailyNotesAndCategoriesToAccount(reindexScope: CoroutineScope)
    suspend fun mergeDailyNotesAndCategoriesIntoAccount(): AccountMergeResult
    suspend fun mergeDailyNotesAndCategoriesIntoAccountWhileSyncLockHeld(): AccountMergeResult
    suspend fun mergeBackupNotesIntoAccountWhileSyncLockHeld(
        notes: List<NoteMetadataEntity>,
        blocks: List<NoteBlockEntity>
    ): List<NoteMetadataEntity>
    suspend fun waitUntilDailyNotesAreInAccount()
    suspend fun applyRemoteSpaceChangeWhileSyncLockHeld(noteId: String, spaceId: String)

    // Notes operations
    fun getAllNotes(): Flow<List<NoteMetadataEntity>>
    suspend fun getAllNotesAcrossSpaces(): List<NoteMetadataEntity>
    fun getNotesInFolder(folderId: String): Flow<List<NoteMetadataEntity>>
    suspend fun getNoteContent(noteId: String): NoteContent?
    suspend fun getSavedBlockPositions(noteId: String): List<SavedBlockPosition>
    suspend fun saveNote(
        metadata: NoteMetadataEntity,
        content: NoteContent,
        stampUpdatedAt: Boolean = true,
        placesFromSync: Map<String, BlockPlace>? = null
    )

    /** Creates and saves an empty sub-note for a mention or link block, in spaceId or in the open space when it is null. */
    suspend fun createLinkedSubNote(noteId: String, title: String, spaceId: String?): NoteMetadataEntity

    /** Saves a copy of a note in its folder with its own tables, canvases and watchlists, and returns the copy's id, or null when the note can't be duplicated. */
    suspend fun duplicateNote(noteId: String): String?

    /** Saves a copy of a note, or of a table row as a page, with the same title in another space's folder, at its top level when folderId is null, or as a page linked at the end of parentNoteId; returns the copy's id, or null when it can't be copied. */
    suspend fun copyNoteToSpace(noteId: String, spaceId: String, folderId: String?, parentNoteId: String? = null): String?

    /** Moves a note into a folder of its own space, or to the space's top level when folderId is null, taking a page out of the note it was inside. */
    suspend fun moveNoteToFolder(noteId: String, folderId: String?)

    /** Makes a note or table row a page inside parentNoteId of the same space, linked at its end, and takes it out of the note it was inside; false when it can't go there or is a row of a locked table. */
    suspend fun moveNoteIntoNote(noteId: String, parentNoteId: String): Boolean

    /** Lists the notes of spaceIds that others can be moved or copied into: notes in the notes list, and pages inside them with the note they are inside. */
    suspend fun getNoteTargetsIn(spaceIds: Collection<String>): List<NoteTarget>

    suspend fun saveNoteInSpace(
        spaceId: String,
        metadata: NoteMetadataEntity,
        content: NoteContent,
        stampUpdatedAt: Boolean = true,
        placesFromSync: Map<String, BlockPlace>? = null
    )
    fun refreshNoteContentCache(noteId: String, content: NoteContent)
    suspend fun refreshProjectionsForNote(metadata: NoteMetadataEntity, blocks: List<NoteBlock>)
    suspend fun findNewestWatchState(spaceId: String, titleKey: String): WatchState?
    /** Gives the other copies of a movie or show in this space the new status and rating, unless theirs changed later. */
    suspend fun shareWatchStateWithOtherNotes(spaceId: String, titleKey: String, state: WatchState, blockIdsAlreadyChanged: Set<String>)

    /** Returns the newest status and rating of a book among the notes of a space, or null when no note shows it. */
    suspend fun findNewestReadingState(spaceId: String, openLibraryId: String): ReadingState?

    /** Gives the other copies of a book in this space the new status and rating, unless theirs changed later. */
    suspend fun shareReadingStateWithOtherNotes(spaceId: String, openLibraryId: String, state: ReadingState, blockIdsAlreadyChanged: Set<String>)
    suspend fun deleteNote(noteId: String, filePath: String)
    suspend fun deleteAllContentInSpace(spaceId: String)

    /** Clears the in-progress mark from every to-do in every note, on this device and, through sync, on the others. */
    suspend fun clearInProgressMarks()

    // Hard-deletes the local Room row/blocks/index only, with no tombstone insert and no sync
    // trigger - used by SelfHostSyncEngine to apply a tombstone it received from another device,
    // as opposed to deleteNote which originates a new tombstone for this device's own deletion.
    suspend fun hardDeleteLocalNote(noteId: String)

    // Tombstones for notes permanently deleted from this device - shared by both sync engines.
    // entityId is matched against noteId first, then dateString (daily notes are addressed by
    // dateString in LAN sync envelopes, which don't carry a noteId).
    suspend fun getNoteTombstonesModifiedSince(timestamp: Long): List<com.emberr.data.local.room.entity.SelfHostDeletedNoteEntity>
    suspend fun getNoteTombstoneInSpace(spaceId: String, entityId: String): com.emberr.data.local.room.entity.SelfHostDeletedNoteEntity?

    // Applies a tombstone received from a peer: hard-deletes the local copy unless it was genuinely
    // edited after the deletion (last-write-wins), and records the tombstone locally regardless so
    // this device won't itself resurrect the note and can propagate the deletion onward.
    suspend fun applyRemoteNoteTombstone(
        spaceId: String,
        noteId: String,
        isDaily: Boolean,
        dateString: String?,
        deletedAt: Long
    )

    // Favorites and Trash management
    fun getFavoriteNotes(): Flow<List<NoteMetadataEntity>>
    fun getTrashedNotes(): Flow<List<NoteMetadataEntity>>
    suspend fun restoreNote(noteId: String)
    suspend fun cleanupOldTrashedNotes()

    // Folder management
    fun getAllFolders(): Flow<List<FolderEntity>>
    suspend fun getAllFoldersAcrossSpaces(): List<FolderEntity>

    /** Watches the folders of every space, deleted ones included. */
    fun observeFoldersInEverySpace(): Flow<List<FolderEntity>>
    suspend fun insertFolder(folder: FolderEntity, stampUpdatedAt: Boolean = true)
    suspend fun insertFolderInSpace(spaceId: String, folder: FolderEntity)
    suspend fun deleteFolder(folderId: String)
    suspend fun getNoteById(noteId: String): NoteMetadataEntity?
    fun observeNotesByIds(noteIds: List<String>): Flow<List<NoteMetadataEntity>>
    suspend fun getFoldersModifiedSince(timestamp: Long): List<FolderEntity>

    // Applies a folder received from a peer as-is (preserving its own updatedAt/isDeleted) if it's
    // newer than the local copy - unlike insertFolder, which is for this device's own edits and
    // always restamps updatedAt to now.
    suspend fun applyRemoteFolder(folder: FolderEntity)

    // Calendar categories
    fun getAllCategories(): Flow<List<CategoryEntity>>
    suspend fun insertOrUpdateCategory(categoryId: String, name: String, colorHex: String)
    suspend fun deleteCategory(categoryId: String)
    suspend fun getCategoriesModifiedSince(timestamp: Long): List<CategoryEntity>
    suspend fun applyRemoteCategory(category: CategoryEntity)

    fun observeDatabaseRows(databaseId: String): Flow<List<DatabaseRow>>
    suspend fun createDatabaseRow(
        database: DatabaseBlock,
        templateNoteId: String? = null,
        cellPreset: DatabaseCellPreset? = null
    ): DatabaseRowChange.RowPresence
    suspend fun updateDatabaseCell(
        database: DatabaseBlock,
        rowNoteId: String,
        column: DatabaseColumnTarget,
        update: (PropertyBlock) -> PropertyBlock
    ): DatabaseRowChange.Cell?
    suspend fun renameDatabaseRow(rowNoteId: String, title: String): DatabaseRowChange.Title?
    suspend fun setDatabaseRowIcon(rowNoteId: String, icon: String?)
    suspend fun trashDatabaseRow(rowNoteId: String): DatabaseRowChange.RowPresence?
    suspend fun duplicateDatabaseRow(rowNoteId: String): DatabaseRowChange.RowPresence?
    /** Takes a live row out of its table and makes it a page in folderId of spaceId, cells kept as properties; false when it isn't a live row of that space or its table is locked. */
    suspend fun turnDatabaseRowIntoPage(rowNoteId: String, spaceId: String, folderId: String?): Boolean
    /** Moves a live row of an unlocked table, or a plain note, into another unlocked table of its space, adding the columns its values need; returns the tags to copy into new pools, or null when it can't move. */
    suspend fun moveNoteToTable(noteId: String, targetDatabaseId: String): List<TagPoolCopy>?
    /** Lists the unlocked tables in live, non-template notes of the notes' space, leaving out the notes' own tables and tables shown inside them. */
    suspend fun getTablesToMoveInto(noteIds: Collection<String>): List<TableDestination>
    suspend fun createRepeatedDatabaseRow(database: DatabaseBlock, rowToCreate: RepeatedRowToCreate): Boolean
    suspend fun addDatabaseColumnToRows(database: DatabaseBlock, column: DatabaseColumnTarget): List<DatabaseRowChange.Cell>
    suspend fun removeDatabaseColumnFromRows(databaseId: String, column: DatabaseColumnTarget): List<DatabaseRowChange.Cell>
    suspend fun renameDatabasePropertyInRows(databaseId: String, propertyId: String, newName: String): List<DatabaseRowChange.Cell>
    suspend fun applyDatabaseRowChanges(changes: List<DatabaseRowChange>, direction: HistoryDirection)
    fun observeDatabaseSettings(databaseId: String): Flow<DatabaseBlock?>
    suspend fun changeDatabaseSettings(databaseId: String, change: (DatabaseBlock) -> DatabaseBlock?): Boolean
    suspend fun createDatabase(databaseId: String, spaceId: String? = null)
    suspend fun createMissingDatabaseNotes()
    suspend fun getLinkableDatabases(): List<LinkableDatabase>

    // Note templates (full NoteMetadataEntity + NoteContent, reusable as a starting point for new notes)
    fun getAllTemplates(): Flow<List<NoteMetadataEntity>>
    fun getAllDatabaseTemplates(): Flow<List<NoteMetadataEntity>>
    suspend fun createDatabaseTemplate(database: DatabaseBlock): String
    suspend fun deleteTemplate(templateId: String)

    // sync
    suspend fun getNotesModifiedSince(timestamp: Long): List<NoteMetadataEntity>

    suspend fun indexNote(metadata: NoteMetadataEntity, content: NoteContent)
    suspend fun indexNotesShowingDatabase(databaseId: String)
    suspend fun indexCanvas(noteId: String, canvas: CanvasContent)
    suspend fun indexStoredCanvas(noteId: String)
    suspend fun getAllCanvasNotesAcrossSpaces(): List<NoteMetadataEntity>
    suspend fun indexDailyNote(dateString: String, content: NoteContent, metadata: NoteMetadataEntity)

    fun getNoteCountsByFolder(): Flow<Map<String, Int>>

    fun getAllImagesFlow(): Flow<List<ImageBlockEntity>>
    fun getAllDocumentsFlow(): Flow<List<DocumentBlockEntity>>
    fun getAllBookmarksFlow(): Flow<List<BookmarkBlockEntity>>
    fun getImagesCount(): Flow<Int>
    fun getDocumentsCount(): Flow<Int>
    fun getBookmarksCount(): Flow<Int>

    fun getAllLinkableNotes(): Flow<List<NoteMetadataEntity>>

    /** Lists the notes an editor can link to: the open space's notes plus the notes that belong to daily pages. */
    fun getLinkableNotesWithDailyPageNotes(): Flow<List<NoteMetadataEntity>>

    /** Lists the notes of every space, trashed ones too, updating only when a note's id, title or trash state changes. */
    fun getNotesInEverySpaceForMentions(): Flow<List<NoteMetadataEntity>>

    /** Maps each note id in every space, trashed ones too, to its saved title, for showing mentions in previews. */
    fun getNoteTitlesInEverySpace(): Flow<Map<String, String>>

    suspend fun getLinkableCanvases(): List<NoteMetadataEntity>

    suspend fun copyEmbeddedCanvasesIn(content: NoteContent): NoteContent
    suspend fun copyDatabasesIn(content: NoteContent): NoteContent

    /** Gives the watchlists and reading lists in this content their own copies of their titles. */
    suspend fun copyListsIn(content: NoteContent): NoteContent

    fun observeNoteMetadata(noteId: String): Flow<NoteMetadataEntity?>

    fun observeNoteContent(noteId: String): Flow<NoteContent?>
    fun observeDailyNote(dateString: String): Flow<NoteContent?>

    suspend fun updateNoteSortOrder(noteId: String, order: Int)
    suspend fun addNoteToFavorites(noteId: String)
    suspend fun removeNoteFromFavoritesAndMoveToRoot(noteId: String)
    suspend fun updateFolderSortOrder(folderId: String, order: Int)

    // clear cache after import
    fun clearCaches()
}

data class AccountMergeResult(
    val changedDailyNoteDates: Set<String>,
    val categoriesChanged: Boolean,
    val movedSubNoteIds: Set<String>
)
