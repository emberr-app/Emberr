// Saves and loads notes and their blocks, and keeps the tables built from them up to date.
package com.emberr.domain.repository

import com.emberr.data.local.room.SQL_VARIABLES_PER_QUERY
import com.emberr.data.local.room.dao.BlockDao
import com.emberr.data.local.room.dao.BookmarkBlockDao
import com.emberr.data.local.room.dao.TaskOccurrenceChangeDao
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.data.local.room.dao.CanvasDao
import com.emberr.data.local.room.dao.CategoryDao
import com.emberr.data.local.room.dao.DocumentBlockDao
import com.emberr.data.local.room.dao.FolderDao
import com.emberr.data.local.room.dao.ImageBlockDao
import com.emberr.data.local.room.dao.MediaReferenceDao
import com.emberr.data.local.room.dao.MovieBlockDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.dao.SelfHostDeletedNoteDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.BookmarkBlockEntity
import com.emberr.data.local.room.entity.MovieBlockEntity
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.DocumentBlockEntity
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.ImageBlockEntity
import com.emberr.data.local.room.entity.MediaReferenceEntity
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteImagePath
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.SelfHostDeletedNoteEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.data.local.room.entity.toEntityColumns
import com.emberr.data.local.room.entity.locationCoordinates
import com.emberr.data.local.room.entity.toPersonNoteIdsColumn
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.blockposition.BlockPlace
import com.emberr.domain.blockposition.SavedBlockPosition
import com.emberr.domain.blockposition.byPositionThenBlockId
import com.emberr.domain.blockposition.isUsablePosition
import com.emberr.domain.blockposition.positionBetween
import com.emberr.domain.blockposition.withUpdatedPositions
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.canvas.EmbeddedCanvasCleanup
import com.emberr.domain.canvas.isEmbeddedCanvas
import com.emberr.domain.ai.DatabaseRowLocation
import com.emberr.domain.book.newestReadingStateOf
import com.emberr.domain.book.showsBook
import com.emberr.domain.database.DatabaseCellPreset
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.DatabaseRowChange
import com.emberr.domain.database.DatabaseRowCleanup
import com.emberr.domain.database.RepeatedRowToCreate
import com.emberr.domain.database.repeatedRowTitle
import com.emberr.domain.database.HistoryDirection
import com.emberr.domain.database.LinkableDatabase
import com.emberr.domain.database.TagPoolCopy
import com.emberr.domain.database.RowMoveToTable
import com.emberr.domain.database.noteMovedIntoTable
import com.emberr.domain.database.rowMovedToTable
import com.emberr.domain.database.withSettingTimesStamped
import com.emberr.domain.move.NoteTarget
import com.emberr.domain.move.TableDestination
import com.emberr.domain.duplicate.canBeMoved
import com.emberr.domain.duplicate.canHoldMovedNotes
import com.emberr.domain.duplicate.canMoveIntoTableOrNote
import com.emberr.domain.duplicate.isPageInsideNote
import com.emberr.domain.database.databaseNoteId
import com.emberr.domain.database.databaseSettingsBlockId
import com.emberr.domain.database.holdsSharedSettings
import com.emberr.domain.database.keepsSharedSettingsInside
import com.emberr.domain.database.newDatabaseSettings
import com.emberr.domain.database.sharedSettingsCopiedTo
import com.emberr.domain.database.sharedSettingsMovedOut
import com.emberr.domain.database.withDatabaseTitles
import com.emberr.domain.database.buildDatabaseRow
import com.emberr.domain.database.copiedForRow
import com.emberr.domain.database.databaseCellForEditing
import com.emberr.domain.database.databaseCellOrNull
import com.emberr.domain.database.newRowBlocks
import com.emberr.domain.database.rowBlocksFromTemplate
import com.emberr.domain.database.withDatabaseCellRenamed
import com.emberr.domain.database.withDatabaseCellPlaced
import com.emberr.domain.database.withDatabaseColumnRemoved
import com.emberr.domain.database.withCellPreset
import com.emberr.domain.database.withCellsMatchingFilters
import com.emberr.domain.database.titleMatchingFilters
import com.emberr.domain.database.todayInThisTimeZone
import com.emberr.domain.database.withDatabaseColumnShown
import com.emberr.domain.database.withRowIdsReplaced
import com.emberr.domain.duplicate.canBeDuplicated
import com.emberr.domain.duplicate.duplicateNoteTitle
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import com.emberr.domain.people.personNamesById
import com.emberr.domain.people.personNamesLinkedIn
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookmarkBlock
import com.emberr.domain.model.CanvasBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DocumentBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.WatchState
import com.emberr.domain.model.titleKey
import com.emberr.domain.model.withWatchState
import com.emberr.domain.model.deepCopyWithNewIds
import com.emberr.domain.model.WatchlistBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteBlockSerializer
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.generateDailyNoteSnippet
import com.emberr.domain.model.hiddenListNoteIdOrNull
import com.emberr.domain.model.HIDDEN_LIST_NOTE_ID_FIELDS
import com.emberr.domain.model.holdsOnlyEmptyTextLines
import com.emberr.domain.model.parentTaskIdsBySubtaskId
import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.ReadingState
import com.emberr.domain.model.toReminderMinutesColumn
import com.emberr.domain.model.withDeleted
import com.emberr.domain.model.withHiddenListNoteId
import com.emberr.domain.model.withReadingState
import com.emberr.domain.sample.lastEditedAtForDisplay
import com.emberr.domain.search.LINKED_NOTE_BLOCK_JSON_MARKER
import com.emberr.domain.movie.HiddenListCleanup
import com.emberr.domain.selfhost.media.MediaReferenceScanner
import com.emberr.domain.util.sync.DailyDaysOpenInEditor
import com.emberr.domain.util.sync.SyncCoordinator
import com.emberr.domain.util.sync.SyncEventBus
import com.emberr.domain.util.sync.withSyncCoordinatorWaitingAtMost
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.withLock
import com.emberr.domain.sync.AutoSyncTrigger
import com.emberr.domain.sync.withNewerDetailsFrom
import com.emberr.domain.template.TemplatePlaceholder
import com.emberr.domain.template.TemplatePlaceholderValuesProvider
import com.emberr.domain.template.templatePlaceholderValuesForDate
import com.emberr.domain.template.twelveHourTemplatePlaceholderValuesProvider
import com.emberr.domain.template.withTemplatePlaceholdersFilled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.time.Instant
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.number
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

// NoteRepositoryImpl is the single point through which all note data flows.
// Every ViewModel reads from and writes to this class — nothing talks to Room directly.
//
// ARCHITECTURE: Why a cache exists here
//
// The editor holds its own in-memory MutableStateFlow<List<NoteBlock>> for performance.
// Writing to Room on every keystroke would trigger Room Flow emissions that fight the
// editor mid-typing, causing cursor jumps and UI flicker. So the editor writes to its
// own in-memory state instantly, then flushes to Room on a 1-second debounce.
//
// This creates a problem: other screens (e.g. TasksScreen) write directly to Room
// via saveNote/saveDailyNote, but the editor's in-memory state doesn't know about it.
// On navigation back, the editor was showing stale data.
//
// The fix: this repository maintains two MutableStateFlow caches — one for regular notes,
// one for daily notes. Every write updates the cache synchronously before touching Room.
// Every read checks the cache first. ViewModels that need to stay in sync (DailyEditorViewModel,
// NoteEditorViewModel) observe these caches via observeDailyNote / observeNoteContent.
// When any writer calls saveNote or saveDailyNote, the relevant observer fires automatically —
// on mobile, on desktop, regardless of how screens were navigated or dismissed.
//
// The editor guards against its own writes bouncing back by checking autosaveJob?.isActive.
// If the editor itself triggered the write, the cache emission is ignored. If another
// ViewModel (TasksViewModel, SyncRepositoryImpl, etc.) triggered it, the emission
// goes through and updates the editor's blocks.
//
// CRASH SAFETY
//
// The cache lives in memory and is gone on crash. That's fine — it's purely a mirror of
// Room. On next launch, getDailyNote and getNoteContent read from Room and repopulate
// the cache on first access. Data loss on crash is at most 1 second of typing (the
// autosave debounce window). BaseEditorViewModel.onCleared() fires a final save on
// normal process death, so real-world data loss is essentially zero.

private val EMPTY_DAILY_NOTE_CLEANUP_MAX_WAIT = 5.seconds

private const val IN_PROGRESS_MARK_JSON = "\"isInProgress\":true"

/** Reads and saves notes, folders and blocks in the Room database, and keeps what is built from them up to date. */
class NoteRepositoryImpl(
    private val activeSpaceStore: com.emberr.domain.space.ActiveSpaceStore,
    private val noteDao: NoteDao,
    private val folderDao: FolderDao,
    private val blockDao: BlockDao,
    private val noteIndexer: NoteIndexer,
    private val calendarTaskDao: CalendarTaskDao,
    private val taskOccurrenceChangeDao: TaskOccurrenceChangeDao,
    private val calendarEventRepository: CalendarEventRepository,
    private val imageBlockDao: ImageBlockDao,
    private val documentBlockDao: DocumentBlockDao,
    private val bookmarkBlockDao: BookmarkBlockDao,
    private val categoryDao: CategoryDao,
    private val selfHostDeletedNoteDao: SelfHostDeletedNoteDao,
    private val mediaReferenceDao: MediaReferenceDao,
    private val canvasDao: CanvasDao,
    private val movieBlockDao: MovieBlockDao,
    private val templatePlaceholderValuesProvider: TemplatePlaceholderValuesProvider = twelveHourTemplatePlaceholderValuesProvider
) : NoteRepository {

    private fun dailyCacheKey(spaceId: String, dateString: String) = "$spaceId|$dateString"

    // In-memory cache for regular notes keyed by noteId.
    // Updated on every saveNote call, checked before every getNoteContent DB read.
    private val noteContentCache = MutableStateFlow<Map<String, NoteContent>>(emptyMap())

    // In-memory cache for daily notes keyed by dateString (e.g. "2025-06-01").
    private val dailyNoteCache = MutableStateFlow<Map<String, NoteContent>>(emptyMap())

    // Exposes a Flow that emits whenever the cache entry for this noteId changes.
    // NoteEditorViewModel subscribes to this in its init block to stay in sync
    // with external writes (e.g. TasksViewModel toggling a checkbox).
    override fun observeNoteContent(noteId: String): Flow<NoteContent?> =
        noteContentCache.map { it[noteId] }

    // Exposes a Flow that emits whenever the cache entry for this dateString changes.
    // DailyEditorViewModel subscribes to this in its init block for the same reason.
    override fun observeDailyNote(dateString: String): Flow<NoteContent?> =
        dailyNoteCache.map { it[dailyCacheKey(ACCOUNT_SPACE_ID, dateString)] }

    override suspend fun getDailyNote(dateString: String): NoteContent? =
        getDailyNoteInSpace(ACCOUNT_SPACE_ID, dateString)

    override suspend fun getDailyNoteInSpace(spaceId: String, dateString: String): NoteContent? =
        withContext(Dispatchers.IO) {
            // Return from cache if available — avoids a DB round-trip on repeat reads
            // and ensures callers always see the most recently written content.
            dailyNoteCache.value[dailyCacheKey(spaceId, dateString)]?.let { return@withContext it }

            val metadata = noteDao.getDailyNoteMetadata(spaceId, dateString) ?: return@withContext null
            val entities = blockDao.getAllBlocksForNoteIncludingDeleted(metadata.noteId)
            if (entities.isEmpty()) return@withContext null

            val blocks = entities.mapNotNull { entity -> decodeStoredBlockOrNull(entity.blockDataJson) }
            val content = NoteContent(blocks = blocks)

            // Populate the cache so subsequent reads and observers get this value.
            dailyNoteCache.update { it + (dailyCacheKey(spaceId, dateString) to content) }
            content
        }

    override fun refreshDailyNoteCache(spaceId: String, dateString: String, content: NoteContent) {
        dailyNoteCache.update { it + (dailyCacheKey(spaceId, dateString) to content) }
    }

    private fun savedContentOmitsTombstones(dateString: String) = dateString == "global_pinned"

    private fun cacheSavedContent(spaceId: String, noteId: String, dailyDateString: String?, content: NoteContent) {
        if (dailyDateString != null && savedContentOmitsTombstones(dailyDateString)) {
            noteContentCache.update { it - noteId }
            dailyNoteCache.update { it - dailyCacheKey(spaceId, dailyDateString) }
            return
        }

        noteContentCache.update { it + (noteId to content) }
        if (dailyDateString != null) {
            dailyNoteCache.update { it + (dailyCacheKey(spaceId, dailyDateString) to content) }
        }
    }

    override suspend fun getSavedDailyNoteDates(): List<String> =
        withContext(Dispatchers.IO) {
            noteDao.getAllDailyNoteMetadata(ACCOUNT_SPACE_ID)
                .filter { it.trashedAt == null }
                .mapNotNull { it.dateString }
                .filter { it != "global_pinned" && it.isNotBlank() }
                .distinct()
        }

    override suspend fun dedupeDuplicateDailyNotes(): Int =
        withContext(Dispatchers.IO) {
            val duplicateGroups = noteDao.getAllDailyNoteMetadataAcrossSpaces()
                .filter { it.dateString != null }
                .groupBy { it.spaceId to it.dateString }
                .filterValues { it.size > 1 }

            var removedCount = 0
            for ((groupKey, duplicates) in duplicateGroups) {
                val (spaceId, dateString) = groupKey
                if (dateString == null) continue
                removedCount += mergeDuplicateDailyNoteGroup(spaceId, dateString, duplicates)
            }
            removedCount
        }

    override suspend fun deleteDailyNoteIfLeftEmptyWhileSyncLockHeld(dateString: String) {
        withContext(Dispatchers.IO) {
            val dailyNote = noteDao.getDailyNoteMetadata(ACCOUNT_SPACE_ID, dateString) ?: return@withContext
            deleteDailyNoteIfLeftEmpty(dailyNote, DailyDaysOpenInEditor.openDays())
        }
    }

    override suspend fun deleteDailyNotesLeftEmpty(): Int =
        withContext(Dispatchers.IO) {
            withSyncCoordinatorWaitingAtMost(EMPTY_DAILY_NOTE_CLEANUP_MAX_WAIT) {
                val openDays = DailyDaysOpenInEditor.openDays()
                noteDao.getAllDailyNoteMetadata(ACCOUNT_SPACE_ID)
                    .count { dailyNote -> deleteDailyNoteIfLeftEmpty(dailyNote, openDays) }
            } ?: 0
        }

    private suspend fun deleteDailyNoteIfLeftEmpty(dailyNote: NoteMetadataEntity, openDays: Set<String>): Boolean {
        val dateString = dailyNote.dateString ?: return false
        if (dateString == "global_pinned" || dateString in openDays || dailyNote.trashedAt != null) return false
        val blocks = getDailyNote(dateString)?.blocks.orEmpty()
        if (!blocks.holdsOnlyEmptyTextLines()) return false
        permanentlyDeleteNote(dailyNote.noteId, deletedAt = dailyNote.updatedAt)
        return true
    }

    private suspend fun mergeDuplicateDailyNoteGroup(
        spaceId: String,
        dateString: String,
        duplicates: List<NoteMetadataEntity>
    ): Int {
        val winner = duplicates.sortedWith(
            compareByDescending<NoteMetadataEntity> { it.updatedAt }.thenByDescending { it.noteId }
        ).first()
        val losers = duplicates.filter { it.noteId != winner.noteId }

        val mergedBlocksByBlockId = LinkedHashMap<String, NoteBlockEntity>()
        for (row in duplicates) {
            blockDao.getAllBlocksForNoteIncludingDeleted(row.noteId).forEach { block ->
                val current = mergedBlocksByBlockId[block.blockId]
                if (current == null || block.updatedAt >= current.updatedAt) {
                    mergedBlocksByBlockId[block.blockId] = block
                }
            }
        }
        val mergedBlocks = mergedBlocksByBlockId.values.map { it.copy(noteId = winner.noteId) }
        val decodedBlocks = mergedBlocks.mapNotNull { entity -> decodeStoredBlockOrNull(entity.blockDataJson) }

        noteDao.insertOrUpdateMetadata(winner.copy(filePath = ""))
        blockDao.insertOrUpdateBlocks(mergedBlocks)
        syncImageBlocks(winner.noteId, decodedBlocks, TaskSource.DAILY, winner.createdAt)
        syncDocumentBlocks(winner.noteId, decodedBlocks, TaskSource.DAILY, winner.createdAt)
        syncBookmarkBlocks(winner.noteId, decodedBlocks, TaskSource.DAILY, winner.lastEditedAtForDisplay())
        syncMovieBlocks(winner.noteId, decodedBlocks)
        syncMediaReferences(winner.noteId, decodedBlocks)

        losers.forEach { loser -> calendarTaskDao.deleteTasksByNoteId(spaceId, loser.noteId) }
        syncCalendarTasks(spaceId = spaceId, noteId = winner.noteId, blocks = decodedBlocks, sourceType = TaskSource.DAILY, dailyDateString = dateString)
        losers.forEach { loser ->
            imageBlockDao.deleteByNoteId(loser.noteId)
            documentBlockDao.deleteByNoteId(loser.noteId)
            bookmarkBlockDao.deleteByNoteId(loser.noteId)
            movieBlockDao.deleteByNoteId(loser.noteId)
            mediaReferenceDao.deleteByNoteId(loser.noteId)
            noteDao.deleteNoteMetadata(loser.noteId)
        }

        dailyNoteCache.update { it + (dailyCacheKey(spaceId, dateString) to NoteContent(blocks = decodedBlocks)) }

        return losers.size
    }

    private val hasMovedDailyNotesToAccount = MutableStateFlow(false)

    override suspend fun waitUntilDailyNotesAreInAccount() {
        hasMovedDailyNotesToAccount.first { it }
    }

    override suspend fun moveDailyNotesAndCategoriesToAccount(reindexScope: CoroutineScope) {
        try {
            if (accountMoveHasNothingToDo()) return
            val movedDailyNotes = withContext(Dispatchers.IO) {
                SyncCoordinator.mutex.withLock {
                    val movedNotes = moveDailyNotesToAccount()
                    moveCategoriesToAccount()
                    moveSubNotesOfAccountNotesToAccount()
                    movedNotes
                }
            }
            val dailyNotesToReindex = movedDailyNotes.filter { it.needsReindex }
            if (dailyNotesToReindex.isNotEmpty()) {
                reindexScope.launch(Dispatchers.IO) {
                    dailyNotesToReindex.forEach { indexDailyNote(it.dateString, it.content, it.metadata) }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            hasMovedDailyNotesToAccount.value = true
        }
    }

    private suspend fun accountMoveHasNothingToDo(): Boolean =
        !noteDao.hasDailyNotesOutsideSpace(ACCOUNT_SPACE_ID) &&
            !categoryDao.hasCategoriesOutsideSpace(ACCOUNT_SPACE_ID)

    override suspend fun mergeDailyNotesAndCategoriesIntoAccount(): AccountMergeResult =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock { mergeDailyNotesAndCategoriesIntoAccountWhileSyncLockHeld() }
        }

    override suspend fun mergeDailyNotesAndCategoriesIntoAccountWhileSyncLockHeld(): AccountMergeResult =
        withContext(Dispatchers.IO) {
            val movedDailyNotes = moveDailyNotesToAccount()
            val categoryMove = moveCategoriesToAccount()
            val movedSubNoteIds = moveSubNotesOfAccountNotesToAccount()
            movedDailyNotes.filter { it.needsReindex }.forEach { indexDailyNote(it.dateString, it.content, it.metadata) }

            val changedDailyNoteDates = movedDailyNotes.mapTo(LinkedHashSet()) { it.dateString } +
                categoryMove?.dailyNoteDatesPointedToSurvivors.orEmpty()
            changedDailyNoteDates.forEach { dateString -> SyncEventBus.emitSyncCompleted(dateString, ACCOUNT_SPACE_ID) }
            AccountMergeResult(
                changedDailyNoteDates = changedDailyNoteDates,
                categoriesChanged = categoryMove != null,
                movedSubNoteIds = movedSubNoteIds
            )
        }

    private sealed interface SubNoteGroup {
        data class SingleNote(val noteId: String) : SubNoteGroup
        data class Database(val databaseId: String) : SubNoteGroup
    }

    private data class SubNotePointer(val hostNoteId: String, val group: SubNoteGroup, val isLink: Boolean)

    private suspend fun moveSubNotesOfAccountNotesToAccount(): Set<String> {
        val pointers = livePointersToSubNotes()
        if (pointers.isEmpty()) return emptySet()
        val pointedNoteIds = pointers.mapNotNull { (_, group) -> (group as? SubNoteGroup.SingleNote)?.noteId }
        val notesById = noteDao.getNotesByIdsIncludingTemplates((pointers.map { it.hostNoteId } + pointedNoteIds).distinct())
            .associateBy { it.noteId }
        val hostNoteIdsByGroup = pointers
            .mapNotNull { pointer ->
                if (pointer.hostNoteId !in notesById) return@mapNotNull null
                groupContaining(pointer.group, notesById)?.let { it to pointer }
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, groupPointers) ->
                val ownerPointers = groupPointers.filterNot { it.isLink }
                ownerPointers.ifEmpty { groupPointers }.map { it.hostNoteId }
            }

        val noteIdsToMove = LinkedHashSet<String>()
        fun isInAccountOnceMoved(noteId: String) = noteId in noteIdsToMove || notesById[noteId]?.spaceId == ACCOUNT_SPACE_ID
        val membersByGroup = HashMap<SubNoteGroup, List<NoteMetadataEntity>>()
        val settledGroups = HashSet<SubNoteGroup>()
        do {
            var foundAnotherGroupToMove = false
            for ((group, hostNoteIds) in hostNoteIdsByGroup) {
                if (group in settledGroups || hostNoteIds.none(::isInAccountOnceMoved)) continue
                val members = membersByGroup.getOrPut(group) { membersOf(group, notesById) }
                val memberIds = members.mapTo(HashSet()) { it.noteId }
                if (hostNoteIds.any { it !in memberIds && !isInAccountOnceMoved(it) }) continue
                settledGroups += group
                if (members.any { !it.isSubNote }) continue
                val membersOutsideAccount = members.filter { it.spaceId != ACCOUNT_SPACE_ID }
                if (membersOutsideAccount.isEmpty()) continue
                membersOutsideAccount.forEach { noteIdsToMove += it.noteId }
                foundAnotherGroupToMove = true
            }
        } while (foundAnotherGroupToMove)

        val movedAt = System.currentTimeMillis()
        val movedNoteIds = LinkedHashSet<String>()
        for (noteId in noteIdsToMove) {
            try {
                val note = noteDao.getNoteById(noteId) ?: continue
                moveNoteAndItsProjectionsToSpace(note, ACCOUNT_SPACE_ID, movedAt)
                movedNoteIds += noteId
                SyncEventBus.emitSyncCompleted(noteId, ACCOUNT_SPACE_ID)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return movedNoteIds
    }

    private val subNotePointerMarkers = listOf(
        EmbeddedCanvasCleanup.CANVAS_NOTE_ID_FIELD,
        DatabaseRowCleanup.DATABASE_BLOCK_JSON_MARKER,
        LINKED_NOTE_BLOCK_JSON_MARKER
    ) + HIDDEN_LIST_NOTE_ID_FIELDS

    private suspend fun livePointersToSubNotes(): List<SubNotePointer> {
        val pointersFromAccountNotes = subNotePointersIn(
            subNotePointerMarkers.flatMap { marker -> blockDao.findLiveBlocksInSpaceContaining(ACCOUNT_SPACE_ID, marker) }
        )
        var idsToLookFor = idsOfPointedGroupsWithMembersOutsideAccount(pointersFromAccountNotes)
        if (idsToLookFor.isEmpty()) return emptyList()

        val liveBlocksWithPointers = subNotePointerMarkers
            .flatMap { marker -> blockDao.findBlocksContainingIncludingDeleted(marker) }
            .filter { !it.isDeleted }
            .distinctBy { it.noteId to it.blockId }
        val pointers = LinkedHashSet(pointersFromAccountNotes)
        val idsAlreadyLookedFor = HashSet<String>()
        while (idsToLookFor.isNotEmpty()) {
            idsAlreadyLookedFor += idsToLookFor
            val ids = idsToLookFor
            val newPointers = subNotePointersIn(
                liveBlocksWithPointers.filter { block -> block.noteId in ids || ids.any { it in block.blockDataJson } }
            ).filter { it !in pointers }
            pointers += newPointers
            idsToLookFor = idsOfPointedGroupsWithMembersOutsideAccount(newPointers) - idsAlreadyLookedFor
        }
        return pointers.toList()
    }

    /** Reads which sub note or database each block points to, skipping deleted blocks. */
    private fun subNotePointersIn(blocks: List<NoteBlockEntity>): List<SubNotePointer> =
        blocks.distinctBy { it.noteId to it.blockId }.mapNotNull { entity ->
            val block = decodeStoredBlockOrNull(entity.blockDataJson)?.takeUnless { it.isDeleted }
            val group = when (block) {
                is CanvasBlock -> SubNoteGroup.SingleNote(block.canvasNoteId)
                is LinkedNoteBlock -> SubNoteGroup.SingleNote(block.linkedNoteId)
                is WatchlistBlock, is ReadingListBlock -> block.hiddenListNoteIdOrNull()?.let { SubNoteGroup.SingleNote(it) }
                else -> block?.shownDatabaseIdOrNull()?.let { SubNoteGroup.Database(it) }
            }
            group?.let {
                SubNotePointer(hostNoteId = entity.noteId, group = it, isLink = (block as? DatabaseBlock)?.isLinkedDatabase == true)
            }
        }

    private suspend fun idsOfPointedGroupsWithMembersOutsideAccount(pointers: List<SubNotePointer>): Set<String> {
        val pointedNoteIds = pointers.mapNotNull { (_, group) -> (group as? SubNoteGroup.SingleNote)?.noteId }.distinct()
        val notesById = noteDao.getNotesByIdsIncludingTemplates(pointedNoteIds).associateBy { it.noteId }
        val ids = HashSet<String>()
        for (group in pointers.mapNotNullTo(HashSet()) { (_, group) -> groupContaining(group, notesById) }) {
            val members = membersOf(group, notesById)
            if (members.all { it.spaceId == ACCOUNT_SPACE_ID }) continue
            members.mapTo(ids) { it.noteId }
            if (group is SubNoteGroup.Database) ids += group.databaseId
        }
        return ids
    }

    private fun groupContaining(group: SubNoteGroup, notesById: Map<String, NoteMetadataEntity>): SubNoteGroup? {
        if (group !is SubNoteGroup.SingleNote) return group
        val note = notesById[group.noteId] ?: return null
        return when {
            !note.isSubNote || note.kind == NoteKind.DATABASE -> null
            note.databaseId != null -> SubNoteGroup.Database(note.databaseId)
            else -> group
        }
    }

    private suspend fun membersOf(group: SubNoteGroup, notesById: Map<String, NoteMetadataEntity>): List<NoteMetadataEntity> =
        when (group) {
            is SubNoteGroup.SingleNote -> listOfNotNull(notesById[group.noteId])
            is SubNoteGroup.Database -> listOfNotNull(noteDao.getNoteById(databaseNoteId(group.databaseId))) +
                noteDao.getAllRowNotesIncludingTrashed(group.databaseId)
        }

    private suspend fun moveNoteAndItsProjectionsToSpace(note: NoteMetadataEntity, spaceId: String, updatedAt: Long) {
        val movedNote = note.copy(spaceId = spaceId, updatedAt = updatedAt)
        noteDao.insertOrUpdateMetadata(movedNote)
        calendarTaskDao.deleteTasksByNoteId(note.spaceId, note.noteId)
        val blocks = blockDao.getAllBlocksForNoteIncludingDeleted(note.noteId).mapNotNull { decodeStoredBlockOrNull(it.blockDataJson) }
        refreshProjectionsForNote(movedNote, blocks)
        try {
            noteIndexer.moveNoteToSpace(note.noteId, spaceId)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override suspend fun applyRemoteSpaceChangeWhileSyncLockHeld(noteId: String, spaceId: String) =
        withContext(Dispatchers.IO) {
            val note = noteDao.getNoteById(noteId) ?: return@withContext
            if (note.isDaily || note.spaceId == spaceId) return@withContext
            moveNoteAndItsProjectionsToSpace(note, spaceId, note.updatedAt)
        }

    private val oldestNoteFirst = compareBy<NoteMetadataEntity> { it.createdAt }.thenBy { it.noteId }

    private class DailyNoteMovedToAccount(
        val dateString: String,
        val metadata: NoteMetadataEntity,
        val content: NoteContent,
        val needsReindex: Boolean
    )

    private suspend fun moveDailyNotesToAccount(): List<DailyNoteMovedToAccount> {
        val dailyNotesByDate = noteDao.getAllDailyNoteMetadataAcrossSpaces()
            .filter { it.dateString != null }
            .groupBy { it.dateString.orEmpty() }
            .filterValues { notesOnDate -> notesOnDate.any { it.spaceId != ACCOUNT_SPACE_ID } }

        val movedNotes = mutableListOf<DailyNoteMovedToAccount>()
        for ((dateString, notesOnDate) in dailyNotesByDate) {
            try {
                movedNotes.add(foldDailyNotesIntoAccount(dateString, notesOnDate))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return movedNotes
    }

    private suspend fun foldDailyNotesIntoAccount(
        dateString: String,
        notesOnDate: List<NoteMetadataEntity>
    ): DailyNoteMovedToAccount {
        val survivor = notesOnDate.minWith(oldestNoteFirst)
        val mergedAwayNotes = notesOnDate.filter { it.noteId != survivor.noteId }.sortedWith(oldestNoteFirst)

        val changedBlocks = blocksChangedByMergingInto(
            survivor.noteId,
            survivorBlocks = blockDao.getAllBlocksForNoteIncludingDeleted(survivor.noteId),
            incomingBlocks = mergedAwayNotes.flatMap { note -> blockDao.getAllBlocksForNoteIncludingDeleted(note.noteId) }
        )
        if (changedBlocks.isNotEmpty()) blockDao.insertOrUpdateBlocks(changedBlocks)

        val movedSurvivor = survivor.copy(
            spaceId = ACCOUNT_SPACE_ID,
            updatedAt = if (changedBlocks.isEmpty()) survivor.updatedAt else System.currentTimeMillis(),
            filePath = ""
        )
        noteDao.insertOrUpdateMetadata(movedSurvivor)

        notesOnDate.forEach { note -> calendarTaskDao.deleteTasksByNoteId(note.spaceId, note.noteId) }
        val mergedBlocks = blockDao.getAllBlocksForNoteIncludingDeleted(survivor.noteId)
            .mapNotNull { entity -> decodeStoredBlockOrNull(entity.blockDataJson) }
        refreshProjectionsForNote(movedSurvivor, mergedBlocks)

        for (note in mergedAwayNotes) {
            imageBlockDao.deleteByNoteId(note.noteId)
            documentBlockDao.deleteByNoteId(note.noteId)
            bookmarkBlockDao.deleteByNoteId(note.noteId)
            movieBlockDao.deleteByNoteId(note.noteId)
            mediaReferenceDao.deleteByNoteId(note.noteId)
            blockDao.deleteAllBlocksForNote(note.noteId)
            noteDao.deleteNoteMetadata(note.noteId)
            noteContentCache.update { it - note.noteId }
            dailyNoteCache.update { it - dailyCacheKey(note.spaceId, dateString) }
        }
        dailyNoteCache.update { it - dailyCacheKey(survivor.spaceId, dateString) }
        val mergedContent = NoteContent(blocks = mergedBlocks)
        cacheSavedContent(ACCOUNT_SPACE_ID, survivor.noteId, dateString, mergedContent)

        try {
            noteIndexer.moveNoteToSpace(survivor.noteId, ACCOUNT_SPACE_ID)
            mergedAwayNotes.forEach { note -> noteIndexer.deleteNoteFromIndex(note.noteId) }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return DailyNoteMovedToAccount(
            dateString = dateString,
            metadata = movedSurvivor,
            content = mergedContent,
            needsReindex = mergedAwayNotes.isNotEmpty() && !savedContentOmitsTombstones(dateString)
        )
    }

    private fun blocksChangedByMergingInto(
        survivorNoteId: String,
        survivorBlocks: List<NoteBlockEntity>,
        incomingBlocks: List<NoteBlockEntity>
    ): List<NoteBlockEntity> {
        val keptBlockById = survivorBlocks.associateByTo(HashMap()) { it.blockId }
        var lastPosition = survivorBlocks.map { it.position }.filter(::isUsablePosition).maxOrNull()
        val changedBlockById = LinkedHashMap<String, NoteBlockEntity>()
        for (block in incomingBlocks) {
            val keptBlock = keptBlockById[block.blockId]
            val blockToKeep = when {
                keptBlock == null -> {
                    val position = positionBetween(lastPosition, null)
                    lastPosition = position
                    block.copy(noteId = survivorNoteId, position = position)
                }
                block.updatedAt > keptBlock.updatedAt ->
                    block.copy(noteId = survivorNoteId, position = keptBlock.position, movedAt = keptBlock.movedAt)
                else -> continue
            }
            keptBlockById[block.blockId] = blockToKeep
            changedBlockById[block.blockId] = blockToKeep
        }
        return changedBlockById.values.toList()
    }

    override suspend fun mergeBackupNotesIntoAccountWhileSyncLockHeld(
        notes: List<NoteMetadataEntity>,
        blocks: List<NoteBlockEntity>
    ): List<NoteMetadataEntity> =
        withContext(Dispatchers.IO) {
            val blocksByNoteId = blocks.groupBy { it.noteId }
            val changedNotes = LinkedHashMap<String, NoteMetadataEntity>()
            for (backupNote in notes) {
                val backupBlocks = blocksByNoteId[backupNote.noteId].orEmpty().sortedWith(byPositionThenBlockId)
                val localNote = if (backupNote.isDaily) {
                    backupNote.dateString?.let { dateString -> noteDao.getDailyNoteMetadata(ACCOUNT_SPACE_ID, dateString) }
                } else {
                    noteDao.getNoteById(backupNote.noteId)
                }
                val savedNote = if (localNote == null) {
                    val noteId = if (noteDao.getNoteById(backupNote.noteId) == null) backupNote.noteId else UUID.randomUUID().toString()
                    val snippet = if (backupNote.isDaily) {
                        generateDailyNoteSnippet(backupBlocks.mapNotNull { decodeStoredBlockOrNull(it.blockDataJson) })
                    } else {
                        backupNote.snippet
                    }
                    backupNote.copy(noteId = noteId, snippet = snippet).also { newNote ->
                        noteDao.insertOrUpdateMetadata(newNote)
                        blockDao.insertOrUpdateBlocks(backupBlocks.map { it.copy(noteId = noteId) })
                    }
                } else {
                    val changedBlocks = blocksChangedByMergingInto(
                        localNote.noteId,
                        survivorBlocks = blockDao.getAllBlocksForNoteIncludingDeleted(localNote.noteId),
                        incomingBlocks = backupBlocks
                    )
                    if (changedBlocks.isEmpty()) continue
                    blockDao.insertOrUpdateBlocks(changedBlocks)
                    val snippet = if (localNote.isDaily) {
                        generateDailyNoteSnippet(
                            blockDao.getAllBlocksForNoteIncludingDeleted(localNote.noteId)
                                .mapNotNull { decodeStoredBlockOrNull(it.blockDataJson) }
                                .filterNot { it.isDeleted }
                        )
                    } else {
                        localNote.snippet
                    }
                    localNote.copy(updatedAt = System.currentTimeMillis(), snippet = snippet).also { noteDao.insertOrUpdateMetadata(it) }
                }

                val savedBlocks = blockDao.getAllBlocksForNoteIncludingDeleted(savedNote.noteId)
                    .mapNotNull { entity -> decodeStoredBlockOrNull(entity.blockDataJson) }
                refreshProjectionsForNote(savedNote, savedBlocks)
                cacheSavedContent(ACCOUNT_SPACE_ID, savedNote.noteId, savedNote.dateString?.takeIf { savedNote.isDaily }, NoteContent(blocks = savedBlocks))
                changedNotes[savedNote.noteId] = savedNote
            }
            changedNotes.values.toList()
        }

    private class CategoryMoveToAccount(val dailyNoteDatesPointedToSurvivors: Set<String>)

    private suspend fun moveCategoriesToAccount(): CategoryMoveToAccount? {
        val categoryIdsOutsideAccount = categoryDao.getCategoriesOutsideSpaceIncludingDeleted(ACCOUNT_SPACE_ID)
            .mapTo(HashSet()) { it.categoryId }

        val survivorIdByName = HashMap<String, String>()
        val survivorIdByRemovedId = mutableMapOf<String, String>()
        categoryDao.getAllCategoriesOnceAcrossSpaces()
            .filter { it.categoryId != BIRTHDAYS_CATEGORY_ID }
            .groupBy { it.name.trim().lowercase() }
            .forEach { (name, sameNamed) ->
                val survivor = sameNamed.minWith(compareBy<CategoryEntity> { it.createdAt }.thenBy { it.categoryId })
                survivorIdByName[name] = survivor.categoryId
                sameNamed.filter { it.categoryId != survivor.categoryId }
                    .forEach { removed -> survivorIdByRemovedId[removed.categoryId] = survivor.categoryId }
            }

        val dailyNoteDatesPointedToSurvivors = LinkedHashSet<String>()
        var rewroteReferencesToDeletedCategories = false
        val survivorIdByDeletedId = categoryDao.getDeletedCategories()
            .filter { it.categoryId != BIRTHDAYS_CATEGORY_ID }
            .mapNotNull { deleted -> survivorIdByName[deleted.name.trim().lowercase()]?.let { deleted.categoryId to it } }
            .toMap()
        val deletedIdsStillInUse = deletedCategoryIdsStillInUse(survivorIdByDeletedId.keys)
        for ((deletedId, survivorId) in survivorIdByDeletedId.filterKeys { it in deletedIdsStillInUse }) {
            try {
                val rewritten = pointCategoryReferencesToSurvivor(deletedId, survivorId)
                dailyNoteDatesPointedToSurvivors += rewritten.dailyNoteDates
                if (rewritten.rewroteAnything) rewroteReferencesToDeletedCategories = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        if (categoryIdsOutsideAccount.isEmpty() && survivorIdByRemovedId.isEmpty() && !rewroteReferencesToDeletedCategories) return null

        for ((removedId, survivorId) in survivorIdByRemovedId) {
            try {
                dailyNoteDatesPointedToSurvivors += pointCategoryReferencesToSurvivor(removedId, survivorId).dailyNoteDates
                categoryDao.markCategoryDeleted(removedId, System.currentTimeMillis())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        categoryDao.moveAllCategoriesToSpace(ACCOUNT_SPACE_ID, System.currentTimeMillis())
        return CategoryMoveToAccount(dailyNoteDatesPointedToSurvivors)
    }

    private suspend fun deletedCategoryIdsStillInUse(deletedCategoryIds: Set<String>): Set<String> {
        if (deletedCategoryIds.isEmpty()) return emptySet()
        val deletedIds = deletedCategoryIds.toList()
        val pinnedCheckboxCategoryIds = getDailyNote("global_pinned")?.blocks.orEmpty()
            .filterIsInstance<CheckboxBlock>()
            .mapNotNull { it.categoryId }
            .filter { it in deletedCategoryIds }
        return (calendarTaskDao.getCategoryIdsUsedByTasks(deletedIds) +
            taskOccurrenceChangeDao.getOverrideCategoryIdsUsedBy(deletedIds) +
            calendarEventRepository.getCategoryIdsUsedByEvents(deletedIds) +
            pinnedCheckboxCategoryIds).toSet()
    }

    private class RewrittenCategoryReferences(val rewroteAnything: Boolean, val dailyNoteDates: Set<String>)

    private suspend fun pointCategoryReferencesToSurvivor(removedId: String, survivorId: String): RewrittenCategoryReferences {
        val now = System.currentTimeMillis()
        val rewrittenNoteIds = LinkedHashSet<String>()
        val rewrittenDailyNoteDates = LinkedHashSet<String>()
        for (entity in blockDao.findBlocksContainingIncludingDeleted(removedId)) {
            val checkbox = decodeStoredBlockOrNull(entity.blockDataJson) as? CheckboxBlock ?: continue
            if (checkbox.categoryId != removedId) continue
            val rewrittenCheckbox = checkbox.copy(categoryId = survivorId, updatedAt = now)
            blockDao.insertOrUpdateBlock(
                entity.copy(blockDataJson = storedBlockJson.encodeToString(NoteBlockSerializer, rewrittenCheckbox), updatedAt = now)
            )
            rewrittenNoteIds.add(entity.noteId)
        }

        for (noteId in rewrittenNoteIds) {
            val metadata = refreshNoteAfterBlocksRewritten(noteId, now) ?: continue
            val dailyDateString = metadata.dateString
            if (metadata.isDaily && dailyDateString != null) rewrittenDailyNoteDates.add(dailyDateString)
        }

        val rewrittenOccurrenceChangeCount = taskOccurrenceChangeDao.replaceOverrideCategoryId(removedId, survivorId, now)
        val rewrittenEventRowCount = calendarEventRepository.replaceCategoryIdWhileSyncLockHeld(removedId, survivorId)
        return RewrittenCategoryReferences(
            rewroteAnything = rewrittenNoteIds.isNotEmpty() || rewrittenOccurrenceChangeCount > 0 || rewrittenEventRowCount > 0,
            dailyNoteDates = rewrittenDailyNoteDates
        )
    }

    /** Stamps a note whose blocks were rewritten in place, rebuilds its projections and drops it from the caches; null when the note is gone. */
    private suspend fun refreshNoteAfterBlocksRewritten(noteId: String, now: Long): NoteMetadataEntity? {
        val metadata = noteDao.getNoteById(noteId) ?: return null
        val updatedMetadata = metadata.copy(updatedAt = now)
        noteDao.insertOrUpdateMetadata(updatedMetadata)
        val blocks = blockDao.getAllBlocksForNoteIncludingDeleted(noteId).mapNotNull { decodeStoredBlockOrNull(it.blockDataJson) }
        refreshProjectionsForNote(updatedMetadata, blocks)
        noteContentCache.update { it - noteId }
        val dailyDateString = metadata.dateString
        if (metadata.isDaily && dailyDateString != null) {
            dailyNoteCache.update { it - dailyCacheKey(metadata.spaceId, dailyDateString) }
        }
        return updatedMetadata
    }

    /** Clears the in-progress mark from every to-do in every note, then asks sync to carry the change to the other devices. */
    override suspend fun clearInProgressMarks() {
        withContext(Dispatchers.IO) {
            val clearedAny = SyncCoordinator.mutex.withLock { clearInProgressMarksWhileSyncLockHeld() }
            if (clearedAny) AutoSyncTrigger.requestSync()
        }
    }

    /** Saves every marked to-do as not in progress and tells open screens to reload its note; returns whether any mark was cleared. */
    private suspend fun clearInProgressMarksWhileSyncLockHeld(): Boolean {
        val now = System.currentTimeMillis()
        val changedNoteIds = LinkedHashSet<String>()
        for (entity in blockDao.findBlocksContainingIncludingDeleted(IN_PROGRESS_MARK_JSON)) {
            if (entity.isDeleted) continue
            val checkbox = decodeStoredBlockOrNull(entity.blockDataJson) as? CheckboxBlock ?: continue
            if (!checkbox.isInProgress) continue
            val clearedCheckbox = checkbox.copy(isInProgress = false, updatedAt = now)
            blockDao.insertOrUpdateBlock(
                entity.copy(blockDataJson = storedBlockJson.encodeToString(NoteBlockSerializer, clearedCheckbox), updatedAt = now)
            )
            changedNoteIds.add(entity.noteId)
        }

        for (noteId in changedNoteIds) {
            val metadata = refreshNoteAfterBlocksRewritten(noteId, now) ?: continue
            val dailyDateString = metadata.dateString
            val changedNoteKey = if (metadata.isDaily && dailyDateString != null) dailyDateString else noteId
            SyncEventBus.emitSyncCompleted(changedNoteKey, metadata.spaceId)
        }
        return changedNoteIds.isNotEmpty()
    }

    override suspend fun getDailyNoteMetadata(dateString: String): NoteMetadataEntity? =
        getDailyNoteMetadataInSpace(ACCOUNT_SPACE_ID, dateString)

    override suspend fun getDailyNoteMetadataInSpace(spaceId: String, dateString: String): NoteMetadataEntity? =
        withContext(Dispatchers.IO) {
            noteDao.getDailyNoteMetadata(spaceId, dateString)
        }

    // Upserts only the blocks that actually changed since the last save. note_blocks is keyed by
    // (noteId, blockId), so a block that moved here from another note simply gets its own row -
    // it can't collide with or reclaim the row that block still has under its previous note.
    private suspend fun upsertChangedBlocks(
        noteId: String,
        content: NoteContent,
        placesFromSync: Map<String, BlockPlace>?
    ): List<NoteBlock> {
        val currentEntities = blockDao.getAllBlocksForNoteIncludingDeleted(noteId).associateBy { it.blockId }
        val presentIds = content.blocks.mapTo(HashSet()) { it.id }
        val now = System.currentTimeMillis()
        val newPlaces = placesFromSync
            ?: withUpdatedPositions(savedPlacesOf(content.blocks, currentEntities), content.blocks, now)
        val entitiesToUpsert = mutableListOf<NoteBlockEntity>()

        content.blocks.forEach { block ->
            val existingBlock = currentEntities[block.id]
            val place = newPlaces.getValue(block.id)
            val blockDataJson by lazy { storedBlockJson.encodeToString(NoteBlockSerializer, block) }
            if (
                existingBlock == null ||
                existingBlock.updatedAt != block.updatedAt ||
                existingBlock.position != place.position ||
                existingBlock.movedAt != place.movedAt ||
                existingBlock.isDeleted != block.isDeleted ||
                (placesFromSync != null && existingBlock.blockDataJson != blockDataJson)
            ) {
                entitiesToUpsert.add(
                    NoteBlockEntity(
                        blockId = block.id,
                        noteId = noteId,
                        position = place.position,
                        movedAt = place.movedAt,
                        blockDataJson = blockDataJson,
                        updatedAt = block.updatedAt,
                        isDeleted = block.isDeleted
                    )
                )
            }
        }

        // A block removed from this note (deleted, or moved to another note) still has its old row
        // here. Tombstone it instead of hard-deleting so the change still converges through sync,
        // and re-encode the JSON because the load path reads isDeleted from there, not the row flag.
        for (entity in currentEntities.values) {
            if (entity.isDeleted || entity.blockId in presentIds) continue
            val tombstonedJson = markJsonDeleted(entity.blockDataJson, now) ?: continue
            entitiesToUpsert.add(
                entity.copy(blockDataJson = tombstonedJson, isDeleted = true, updatedAt = now)
            )
        }

        if (entitiesToUpsert.isNotEmpty()) {
            blockDao.insertOrUpdateBlocks(entitiesToUpsert)
        }

        return SavedNoteContent.blocksTheNoteHoldsAfterSaving(
            blocksBeingSaved = content.blocks,
            blocksAlreadyStored = currentEntities.values.mapNotNull { decodeStoredBlockOrNull(it.blockDataJson) },
            removedAt = now
        )
    }

    private fun savedPlacesOf(blocks: List<NoteBlock>, savedEntities: Map<String, NoteBlockEntity>): Map<String, BlockPlace> =
        blocks.mapNotNull { block ->
            val savedEntity = savedEntities[block.id] ?: return@mapNotNull null
            val savedIndentationLevel = if (savedEntity.updatedAt == block.updatedAt) {
                block.indentationLevel
            } else {
                decodeStoredBlockOrNull(savedEntity.blockDataJson)?.indentationLevel ?: block.indentationLevel
            }
            block.id to BlockPlace(savedEntity.position, savedEntity.movedAt, savedIndentationLevel)
        }.toMap()

    // Flips isDeleted on a serialised block without a typed copy for every NoteBlock subtype.
// The "type" discriminator and all other fields are preserved, so decode still resolves the
// right subtype. Returns null on unparseable JSON - the load-side decode already drops those.
    private fun markJsonDeleted(blockJson: String, now: Long): String? =
        try {
            val obj = storedBlockJson.parseToJsonElement(blockJson).jsonObject
            buildJsonObject {
                obj.forEach { (k, v) -> if (k != "isDeleted" && k != "updatedAt") put(k, v) }
                put("isDeleted", true)
                put("updatedAt", now)
            }.toString()
        } catch (_: Exception) { null }

    override suspend fun saveDailyNote(
        dateString: String,
        content: NoteContent,
        updatedAt: Long?,
        remoteMeta: NoteMetadataEntity?,
        placesFromSync: Map<String, BlockPlace>?
    ) =
        withContext(Dispatchers.IO) {

            val spaceId = remoteMeta?.spaceId ?: ACCOUNT_SPACE_ID
            val existing = noteDao.getDailyNoteMetadata(spaceId, dateString)

            val adoptableRemoteNoteId = remoteMeta?.noteId?.let { remoteNoteId ->
                val spaceHoldingThatId = noteDao.getNoteById(remoteNoteId)?.spaceId
                if (spaceHoldingThatId == null || spaceHoldingThatId == spaceId) remoteNoteId else null
            }

            val noteId = existing?.noteId ?: adoptableRemoteNoteId ?: UUID.randomUUID().toString()

            val previewText = generateDailyNoteSnippet(content.blocks)

            val baseMeta = remoteMeta ?: existing

            val metadata = NoteMetadataEntity(
                noteId = noteId,
                title = "Daily: $dateString",
                folderId = baseMeta?.folderId,
                isDaily = true,
                dateString = dateString,
                createdAt = baseMeta?.createdAt ?: System.currentTimeMillis(),
                updatedAt = updatedAt ?: System.currentTimeMillis(),
                filePath = "",
                snippet = previewText,
                isFavorite = baseMeta?.isFavorite ?: false,
                coverImagePath = baseMeta?.coverImagePath,
                trashedAt = baseMeta?.trashedAt,
                spaceId = spaceId
            )
            noteDao.insertOrUpdateMetadata(metadata)

            cacheSavedContent(spaceId, noteId, dateString, NoteContent(blocks = upsertChangedBlocks(noteId, content, placesFromSync)))

            AutoSyncTrigger.requestSync()

            syncMediaReferences(noteId, content.blocks)

            // Sync projection tables — these are flat Room tables that allow
            // TasksScreen, ImagesScreen, DocumentsScreen, and BookmarksScreen
            // to query their content without scanning every note's block list.
            if (dateString != "global_pinned") {
                syncCalendarTasks(
                    spaceId = spaceId,
                    noteId = noteId,
                    blocks = content.blocks,
                    sourceType = TaskSource.DAILY,
                    dailyDateString = dateString
                )
                syncImageBlocks(
                    noteId        = noteId,
                    blocks        = content.blocks,
                    sourceType    = TaskSource.DAILY,
                    noteCreatedAt = metadata.createdAt
                )
                syncDocumentBlocks(
                    noteId        = noteId,
                    blocks        = content.blocks,
                    sourceType    = TaskSource.DAILY,
                    noteCreatedAt = metadata.createdAt
                )
                syncBookmarkBlocks(
                    noteId        = noteId,
                    blocks        = content.blocks,
                    sourceType    = TaskSource.DAILY,
                    noteUpdatedAt = metadata.lastEditedAtForDisplay()
                )
                syncMovieBlocks(noteId = noteId, blocks = content.blocks)
            }
        }

    override fun getAllNotes(): Flow<List<NoteMetadataEntity>> = activeSpaceStore.inActiveSpace { noteDao.getAllNotes(it) }

    override suspend fun getAllNotesAcrossSpaces(): List<NoteMetadataEntity> =
        withContext(Dispatchers.IO) { noteDao.getAllNotesAcrossSpaces() }

    override fun getNotesInFolder(folderId: String): Flow<List<NoteMetadataEntity>> = noteDao.getNotesInFolder(folderId)

    override fun getNoteCountsByFolder(): Flow<Map<String, Int>> =
        activeSpaceStore.inActiveSpace { spaceId ->
            noteDao.getNoteCountsByFolder(spaceId).map { rows -> rows.associate { it.folderId to it.noteCount } }
        }

    override fun getFavoriteNotes(): Flow<List<NoteMetadataEntity>> = activeSpaceStore.inActiveSpace { noteDao.getFavoriteNotes(it) }

    override fun getTrashedNotes(): Flow<List<NoteMetadataEntity>> = activeSpaceStore.inActiveSpaceAndAccount { noteDao.getTrashedNotes(it) }

    override suspend fun getNoteContent(noteId: String): NoteContent? =
        withContext(Dispatchers.IO) {
            // Return from cache if available — same reasoning as getDailyNote.
            noteContentCache.value[noteId]?.let { return@withContext it }

            val entities = blockDao.getAllBlocksForNoteIncludingDeleted(noteId)
            if (entities.isEmpty()) return@withContext null

            val blocks = entities.mapNotNull { entity -> decodeStoredBlockOrNull(entity.blockDataJson) }
            val content = NoteContent(blocks = blocks)

            // Populate cache on first DB read so future reads and observers are live.
            noteContentCache.update { it + (noteId to content) }
            content
        }

    override suspend fun getSavedBlockPositions(noteId: String): List<SavedBlockPosition> =
        withContext(Dispatchers.IO) {
            blockDao.getAllBlocksForNoteIncludingDeleted(noteId).map { entity ->
                SavedBlockPosition(entity.blockId, entity.position, entity.movedAt)
            }
        }

    override fun refreshNoteContentCache(noteId: String, content: NoteContent) {
        noteContentCache.update { it + (noteId to content) }
    }

    override suspend fun refreshProjectionsForNote(metadata: NoteMetadataEntity, blocks: List<NoteBlock>) =
        withContext(Dispatchers.IO) {
            syncMediaReferences(metadata.noteId, blocks)

            if (metadata.isDaily) {
                val dateString = metadata.dateString
                if (dateString != null && dateString != "global_pinned") {
                    syncCalendarTasks(
                        spaceId = metadata.spaceId,
                        noteId = metadata.noteId,
                        blocks = blocks,
                        sourceType = TaskSource.DAILY,
                        dailyDateString = dateString
                    )
                    syncImageBlocks(noteId = metadata.noteId, blocks = blocks, sourceType = TaskSource.DAILY, noteCreatedAt = metadata.createdAt)
                    syncDocumentBlocks(noteId = metadata.noteId, blocks = blocks, sourceType = TaskSource.DAILY, noteCreatedAt = metadata.createdAt)
                    syncBookmarkBlocks(noteId = metadata.noteId, blocks = blocks, sourceType = TaskSource.DAILY, noteUpdatedAt = metadata.lastEditedAtForDisplay())
                    syncMovieBlocks(noteId = metadata.noteId, blocks = blocks)
                }
            } else {
                syncCalendarTasks(spaceId = metadata.spaceId, noteId = metadata.noteId, blocks = blocks, sourceType = TaskSource.NOTE, dailyDateString = null)
                syncImageBlocks(noteId = metadata.noteId, blocks = blocks, sourceType = TaskSource.NOTE, noteCreatedAt = metadata.createdAt)
                syncDocumentBlocks(noteId = metadata.noteId, blocks = blocks, sourceType = TaskSource.NOTE, noteCreatedAt = metadata.createdAt)
                syncBookmarkBlocks(noteId = metadata.noteId, blocks = blocks, sourceType = TaskSource.NOTE, noteUpdatedAt = metadata.lastEditedAtForDisplay())
                syncMovieBlocks(noteId = metadata.noteId, blocks = blocks)
            }
        }

    override suspend fun findNewestWatchState(spaceId: String, titleKey: String): WatchState? =
        withContext(Dispatchers.IO) { movieBlockDao.getNewestMovieBlockOfTitle(spaceId, titleKey)?.watchState() }

    private suspend fun syncMovieBlocks(noteId: String, blocks: List<NoteBlock>) {
        movieBlockDao.deleteByNoteId(noteId)

        val movieBlocks = blocks
            .filterIsInstance<MovieBlock>()
            .filter { !it.isDeleted }
            .mapNotNull { block ->
                val titleKey = block.titleKey() ?: return@mapNotNull null
                MovieBlockEntity(
                    blockId = block.id,
                    noteId = noteId,
                    titleKey = titleKey,
                    watchStatus = block.watchStatus,
                    ratingHalfStars = block.ratingHalfStars,
                    watchStateChangedAt = block.watchStateChangedAt
                )
            }

        if (movieBlocks.isNotEmpty()) {
            movieBlockDao.upsertMovieBlocks(movieBlocks)
        }
    }

    override suspend fun shareWatchStateWithOtherNotes(
        spaceId: String,
        titleKey: String,
        state: WatchState,
        blockIdsAlreadyChanged: Set<String>
    ) = withContext(Dispatchers.IO) {
        try {
            movieBlockDao.getMovieBlocksOfTitle(spaceId, titleKey)
                .filter { row -> row.blockId !in blockIdsAlreadyChanged && row.watchStateChangedAt < state.changedAt }
                .map { it.noteId }
                .distinct()
                .forEach { noteId -> rewriteWatchStateInNote(noteId, titleKey, state) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /** Gives the movies with this title in a note the new watch state, unless theirs changed later. */
    private suspend fun rewriteWatchStateInNote(noteId: String, titleKey: String, state: WatchState) {
        val now = System.currentTimeMillis()
        rewriteBlocksInNote(noteId) { block ->
            if (block is MovieBlock && !block.isDeleted && block.titleKey() == titleKey && block.watchStateChangedAt < state.changedAt) {
                block.withWatchState(state, now)
            } else {
                block
            }
        }
    }

    /** Applies a change to each block of a note or daily page, and saves it only when a block changed. */
    private suspend fun rewriteBlocksInNote(noteId: String, changeBlock: (NoteBlock) -> NoteBlock) {
        val metadata = noteDao.getNoteById(noteId) ?: return
        val dailyDateString = metadata.dateString?.takeIf { metadata.isDaily }
        val blocks = (if (dailyDateString != null) getDailyNote(dailyDateString) else getNoteContent(noteId))
            ?.blocks ?: return
        val updatedBlocks = blocks.map(changeBlock)
        if (updatedBlocks == blocks) return
        val updatedContent = NoteContent(blocks = updatedBlocks)
        if (dailyDateString != null) {
            saveDailyNote(dailyDateString, updatedContent)
        } else {
            saveNote(metadata, updatedContent)
        }
    }

    /** Finds every live block showing a book in a space, by the note it is in; trashed notes and templates are left out. */
    private suspend fun findBookBlocks(spaceId: String, openLibraryId: String): Map<String, List<BookBlock>> =
        blockDao.findLiveBlocksInSpaceContaining(spaceId, "\"openLibraryId\":\"$openLibraryId\"")
            .groupBy { it.noteId }
            .filterKeys { noteId -> noteDao.getNoteById(noteId)?.let { it.trashedAt == null && !it.isTemplate } == true }
            .mapValues { (_, entities) ->
                entities.mapNotNull { decodeStoredBlockOrNull(it.blockDataJson) as? BookBlock }.filter { it.showsBook(openLibraryId) }
            }

    /** Reads the newest status and rating of a book in a space. */
    override suspend fun findNewestReadingState(spaceId: String, openLibraryId: String): ReadingState? =
        withContext(Dispatchers.IO) { findBookBlocks(spaceId, openLibraryId).values.flatten().newestReadingStateOf(openLibraryId) }

    /** Rewrites the notes whose copy of the book has an older status. */
    override suspend fun shareReadingStateWithOtherNotes(
        spaceId: String,
        openLibraryId: String,
        state: ReadingState,
        blockIdsAlreadyChanged: Set<String>
    ) = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            findBookBlocks(spaceId, openLibraryId)
                .filterValues { books -> books.any { it.id !in blockIdsAlreadyChanged && it.readingStateChangedAt < state.changedAt } }
                .keys
                .forEach { noteId ->
                    rewriteBlocksInNote(noteId) { block ->
                        if (block is BookBlock && block.showsBook(openLibraryId) && block.readingStateChangedAt < state.changedAt) {
                            block.withReadingState(state, now)
                        } else {
                            block
                        }
                    }
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override suspend fun saveNote(
        metadata: NoteMetadataEntity,
        content: NoteContent,
        stampUpdatedAt: Boolean,
        placesFromSync: Map<String, BlockPlace>?
    ) = saveNoteResolvingSpace(metadata, content, stampUpdatedAt, null, placesFromSync)

    override suspend fun saveNoteInSpace(
        spaceId: String,
        metadata: NoteMetadataEntity,
        content: NoteContent,
        stampUpdatedAt: Boolean,
        placesFromSync: Map<String, BlockPlace>?
    ) = saveNoteResolvingSpace(metadata, content, stampUpdatedAt, requestedSpaceId = spaceId, placesFromSync = placesFromSync)

    /** Builds an empty sub-note with no folder and saves it where its mention or link block lives. */
    override suspend fun createLinkedSubNote(noteId: String, title: String, spaceId: String?): NoteMetadataEntity {
        val now = System.currentTimeMillis()
        val metadata = NoteMetadataEntity(
            noteId = noteId,
            title = title,
            folderId = null,
            isDaily = false,
            dateString = null,
            createdAt = now,
            updatedAt = now,
            filePath = "note_$noteId.json",
            isSubNote = true
        )
        val emptyContent = NoteContent(blocks = emptyList())
        if (spaceId == null) {
            saveNote(metadata, emptyContent)
        } else {
            saveNoteInSpace(spaceId, metadata, emptyContent)
        }
        return metadata
    }

    private suspend fun saveNoteResolvingSpace(
        metadata: NoteMetadataEntity,
        content: NoteContent,
        stampUpdatedAt: Boolean,
        requestedSpaceId: String?,
        placesFromSync: Map<String, BlockPlace>? = null
    ) =
        withContext(Dispatchers.IO) {

            val existingMetadata = noteDao.getNoteById(metadata.noteId)
            val resolvedSpaceId = existingMetadata?.spaceId ?: requestedSpaceId ?: activeSpaceStore.currentActiveSpaceId()
            val spacedMetadata = metadata.copy(spaceId = resolvedSpaceId).withNewerDetailsFrom(existingMetadata)

            val stampedMetadata =
                if (stampUpdatedAt) spacedMetadata.copy(updatedAt = System.currentTimeMillis()) else spacedMetadata
            noteDao.insertOrUpdateMetadata(stampedMetadata.copy(filePath = ""))

            val persistedBlocks = upsertChangedBlocks(metadata.noteId, content, placesFromSync)

            cacheSavedContent(
                resolvedSpaceId,
                metadata.noteId,
                metadata.dateString?.takeIf { metadata.isDaily },
                NoteContent(blocks = persistedBlocks)
            )

            AutoSyncTrigger.requestSync()
            refreshProjectionsForNote(stampedMetadata, content.blocks)
        }

    override suspend fun deleteNote(noteId: String, filePath: String) =
        permanentlyDeleteNote(noteId, deletedAt = System.currentTimeMillis())

    /** Deletes a note for good and records the deletion, so other devices delete it too. */
    private suspend fun permanentlyDeleteNote(noteId: String, deletedAt: Long) {
        withContext(Dispatchers.IO) {
            // Captured before the row is gone - without this, another device that hasn't seen the
            // deletion yet has no way to tell "permanently deleted" apart from "never existed here",
            // so its own next manifest upload would silently resurrect the note everywhere.
            val metadata = noteDao.getNoteById(noteId)
            val previousTombstone = selfHostDeletedNoteDao.getTombstoneByNoteId(noteId)
            val blocksOfNote = blockDao.getAllBlocksForNoteIncludingDeleted(noteId)
                .mapNotNull { decodeStoredBlockOrNull(it.blockDataJson) }
            if (metadata?.kind != NoteKind.DATABASE) parkViewsOfDatabasesNoOtherNoteShows(noteId, blocksOfNote)
            parkCanvasBlocksNoOtherNoteShows(noteId, blocksOfNote)
            parkListBlocksNoOtherNoteShows(noteId, blocksOfNote)
            hardDeleteLocalNote(noteId)
            selfHostDeletedNoteDao.upsertTombstone(
                SelfHostDeletedNoteEntity(
                    noteId = noteId,
                    isDaily = metadata?.isDaily ?: previousTombstone?.isDaily ?: false,
                    dateString = metadata?.dateString ?: previousTombstone?.dateString,
                    deletedAt = deletedAt,
                    spaceId = metadata?.spaceId ?: previousTombstone?.spaceId ?: activeSpaceStore.currentActiveSpaceId()
                )
            )
            AutoSyncTrigger.requestSync()
        }
    }

    private suspend fun parkViewsOfDatabasesNoOtherNoteShows(noteId: String, blocksOfNote: List<NoteBlock>) {
        val views = blocksOfNote.filterIsInstance<DatabaseBlock>().filterNot { it.holdsSharedSettings }
        if (views.isEmpty()) return
        val databaseBlocksInOtherNotes = blockDao.findBlocksContainingIncludingDeleted(DatabaseRowCleanup.DATABASE_BLOCK_JSON_MARKER)
            .filter { it.noteId != noteId }
            .mapNotNull { decodeStoredBlockOrNull(it.blockDataJson) as? DatabaseBlock }
        val databaseIdsNoOtherNoteShows = DatabaseRowCleanup.databasesNoLiveBlockUses(views.mapTo(HashSet()) { it.databaseId }, databaseBlocksInOtherNotes)
        val now = System.currentTimeMillis()
        views.filter { it.databaseId in databaseIdsNoOtherNoteShows }.forEach { view -> parkDatabaseView(view, now) }
    }

    private suspend fun parkDatabaseView(view: DatabaseBlock, now: Long) {
        createMissingDatabaseNote(view.databaseId)
        SyncCoordinator.mutex.withLock {
            val databaseNote = noteDao.getNoteById(databaseNoteId(view.databaseId)) ?: return@withLock
            val blocks = getNoteContent(databaseNote.noteId)?.blocks.orEmpty()
            val parkedView = view.copy(isDeleted = true, updatedAt = if (view.isDeleted) view.updatedAt else now)
            saveNote(databaseNote, NoteContent(blocks = blocks.filterNot { it.id == parkedView.id } + parkedView))
        }
    }

    private suspend fun parkCanvasBlocksNoOtherNoteShows(noteId: String, blocksOfNote: List<NoteBlock>) {
        val canvasBlocks = blocksOfNote.filterIsInstance<CanvasBlock>().filter { it.canvasNoteId != noteId }
        if (canvasBlocks.isEmpty()) return
        val canvasBlocksInOtherNotes = blockDao.findBlocksContainingIncludingDeleted(EmbeddedCanvasCleanup.CANVAS_NOTE_ID_FIELD)
            .filter { it.noteId != noteId }
            .mapNotNull { decodeStoredBlockOrNull(it.blockDataJson) as? CanvasBlock }
        val canvasIdsNoOtherNoteShows = EmbeddedCanvasCleanup.canvasesNoLiveBlockUses(canvasBlocks.mapTo(HashSet()) { it.canvasNoteId }, canvasBlocksInOtherNotes)
        val now = System.currentTimeMillis()
        canvasBlocks.filter { it.canvasNoteId in canvasIdsNoOtherNoteShows }.forEach { canvasBlock -> parkCanvasBlock(canvasBlock, now) }
    }

    private suspend fun parkCanvasBlock(canvasBlock: CanvasBlock, now: Long) {
        SyncCoordinator.mutex.withLock {
            val canvasNote = noteDao.getNoteById(canvasBlock.canvasNoteId)?.takeIf { it.isEmbeddedCanvas } ?: return@withLock
            val blocks = getNoteContent(canvasNote.noteId)?.blocks.orEmpty()
            val parkedBlock = canvasBlock.copy(isDeleted = true, updatedAt = if (canvasBlock.isDeleted) canvasBlock.updatedAt else now)
            saveNote(canvasNote, NoteContent(blocks = blocks.filterNot { it.id == parkedBlock.id } + parkedBlock))
        }
    }

    /** Loads every watchlist and reading list block in the database, deleted ones too, with the note each one is in. */
    private suspend fun findListBlocksIncludingDeleted(): List<Pair<String, NoteBlock>> =
        HIDDEN_LIST_NOTE_ID_FIELDS
            .flatMap { field -> blockDao.findBlocksContainingIncludingDeleted(field) }
            .mapNotNull { entity ->
                val block = decodeStoredBlockOrNull(entity.blockDataJson) ?: return@mapNotNull null
                if (block.hiddenListNoteIdOrNull() == null) null else entity.noteId to block
            }

    /** Before a note is deleted, moves its list blocks into the lists' hidden notes, so the cleanup can still find those lists. */
    private suspend fun parkListBlocksNoOtherNoteShows(noteId: String, blocksOfNote: List<NoteBlock>) {
        val listBlocks = blocksOfNote.filter { block -> block.hiddenListNoteIdOrNull().let { it != null && it != noteId } }
        if (listBlocks.isEmpty()) return
        val listBlocksInOtherNotes = findListBlocksIncludingDeleted()
            .filter { (hostNoteId, _) -> hostNoteId != noteId }
            .map { (_, block) -> block }
        val listNoteIds = listBlocks.mapNotNullTo(HashSet()) { it.hiddenListNoteIdOrNull() }
        val listNoteIdsNoOtherNoteShows = HiddenListCleanup.listNotesNoLiveBlockUses(listNoteIds, listBlocksInOtherNotes)
        val now = System.currentTimeMillis()
        listBlocks.filter { it.hiddenListNoteIdOrNull() in listNoteIdsNoOtherNoteShows }.forEach { listBlock -> parkListBlock(listBlock, now) }
    }

    /** Saves a removed list block inside its own hidden note, keeping the time it was removed. */
    private suspend fun parkListBlock(listBlock: NoteBlock, now: Long) {
        val listNoteId = listBlock.hiddenListNoteIdOrNull() ?: return
        SyncCoordinator.mutex.withLock {
            val listNote = noteDao.getNoteById(listNoteId)?.takeIf { it.isSubNote } ?: return@withLock
            val blocks = getNoteContent(listNote.noteId)?.blocks.orEmpty()
            val parkedBlock = listBlock.withDeleted(true, if (listBlock.isDeleted) listBlock.updatedAt else now)
            saveNote(listNote, NoteContent(blocks = blocks.filterNot { it.id == parkedBlock.id } + parkedBlock))
        }
    }

    override suspend fun deleteAllContentInSpace(spaceId: String) {
        withContext(Dispatchers.IO) {
            noteDao.getAllNotesForBackup()
                .filter { it.spaceId == spaceId && !it.isSubNote }
                .forEach { note -> deleteNote(note.noteId, note.filePath) }
            SyncCoordinator.mutex.withLock { moveSubNotesOfAccountNotesToAccount() }
            noteDao.getAllNotesForBackup()
                .filter { it.spaceId == spaceId }
                .forEach { note -> deleteNote(note.noteId, note.filePath) }

            folderDao.getAllFoldersAcrossSpaces().first()
                .filter { it.spaceId == spaceId && !it.isDeleted }
                .forEach { folder -> deleteFolder(folder.folderId) }

            categoryDao.getAllCategoriesOnceAcrossSpaces()
                .filter { it.spaceId == spaceId && !it.isDeleted }
                .forEach { category -> deleteCategory(category.categoryId) }
        }
    }

    override suspend fun hardDeleteLocalNote(noteId: String) {
        withContext(Dispatchers.IO) {
            val metadata = noteDao.getNoteById(noteId)
            val dailyCacheKeyToEvict =
                if (metadata != null && metadata.isDaily && metadata.dateString != null) {
                    dailyCacheKey(metadata.spaceId, metadata.dateString)
                } else {
                    null
                }

            // Evict from cache so no observer gets a stale emission after deletion,
            // and so a future note created with the same ID starts with a clean slate.
            noteContentCache.update { it - noteId }
            dailyCacheKeyToEvict?.let { cacheKey -> dailyNoteCache.update { it - cacheKey } }

            deleteCalendarProjectionsForNote(metadata)
            noteDao.deleteNoteMetadata(noteId)
            blockDao.deleteAllBlocksForNote(noteId)
            canvasDao.deleteAllNodesForNote(noteId)
            canvasDao.deleteAllEdgesForNote(noteId)
            canvasDao.deleteAllStrokesForNote(noteId)
            mediaReferenceDao.deleteByNoteId(noteId)
            noteIndexer.deleteNoteFromIndex(noteId)
        }
    }

    private suspend fun deleteCalendarProjectionsForNote(metadata: NoteMetadataEntity?) {
        if (metadata == null) return
        val now = System.currentTimeMillis()
        calendarTaskDao.getTasksForNote(metadata.spaceId, metadata.noteId).forEach { task ->
            taskOccurrenceChangeDao.softDeleteChangesForBlock(task.blockId, now)
        }
        calendarTaskDao.deleteTasksByNoteId(metadata.spaceId, metadata.noteId)
    }

    override suspend fun getNoteTombstonesModifiedSince(timestamp: Long): List<SelfHostDeletedNoteEntity> =
        selfHostDeletedNoteDao.getTombstonesModifiedSince(timestamp)

    override suspend fun getNoteTombstoneInSpace(spaceId: String, entityId: String): SelfHostDeletedNoteEntity? =
        selfHostDeletedNoteDao.getTombstoneByNoteId(entityId)
            ?: selfHostDeletedNoteDao.getTombstoneByDateString(spaceId, entityId)

    override suspend fun applyRemoteNoteTombstone(
        spaceId: String,
        noteId: String,
        isDaily: Boolean,
        dateString: String?,
        deletedAt: Long
    ) =
        withContext(Dispatchers.IO) {
            val local = if (isDaily && dateString != null) {
                noteDao.getDailyNoteMetadata(spaceId, dateString)
            } else {
                noteDao.getNoteById(noteId)
            }
            // A local edit strictly newer than the tombstone means someone is genuinely still using
            // this note elsewhere - don't destroy a live edit, let LWW push it back out instead.
            if (local != null && local.updatedAt <= deletedAt) {
                hardDeleteLocalNote(local.noteId)
            }
            selfHostDeletedNoteDao.upsertTombstone(
                SelfHostDeletedNoteEntity(
                    noteId = noteId,
                    isDaily = isDaily,
                    dateString = dateString,
                    deletedAt = deletedAt,
                    spaceId = local?.spaceId ?: spaceId
                )
            )
        }

    override suspend fun getNoteById(noteId: String): NoteMetadataEntity? = noteDao.getNoteById(noteId)

    override fun observeNotesByIds(noteIds: List<String>): Flow<List<NoteMetadataEntity>> =
        noteDao.observeNotesByIds(noteIds)

    override fun getAllFolders(): Flow<List<FolderEntity>> = activeSpaceStore.inActiveSpace { folderDao.getAllFolders(it) }

    override suspend fun getAllFoldersAcrossSpaces(): List<FolderEntity> = folderDao.getAllFoldersAcrossSpaces().first()

    override fun observeFoldersInEverySpace(): Flow<List<FolderEntity>> = folderDao.getAllFoldersAcrossSpaces()

    override suspend fun getFoldersModifiedSince(timestamp: Long): List<FolderEntity> =
        folderDao.getFoldersModifiedSince(timestamp)

    override suspend fun insertFolder(folder: FolderEntity, stampUpdatedAt: Boolean) =
        insertFolderResolvingSpace(folder, null, stampUpdatedAt)

    override suspend fun insertFolderInSpace(spaceId: String, folder: FolderEntity) =
        insertFolderResolvingSpace(folder, spaceId, stampUpdatedAt = true)

    private suspend fun insertFolderResolvingSpace(folder: FolderEntity, requestedSpaceId: String?, stampUpdatedAt: Boolean) =
        withContext(Dispatchers.IO) {
            val resolvedSpaceId =
                folderDao.getFolderById(folder.folderId)?.spaceId ?: requestedSpaceId ?: activeSpaceStore.currentActiveSpaceId()
            val updatedAt = if (stampUpdatedAt) System.currentTimeMillis() else folder.updatedAt
            folderDao.insertFolder(
                folder.copy(updatedAt = updatedAt, spaceId = resolvedSpaceId)
            )
            AutoSyncTrigger.requestSync()
        }

    // Strictly greater, not >= - see applyRemoteCategory's identical reasoning.
    override suspend fun applyRemoteFolder(folder: FolderEntity) =
        withContext(Dispatchers.IO) {
            val local = folderDao.getFolderById(folder.folderId)
            if (local == null || folder.updatedAt > local.updatedAt) {
                folderDao.insertFolder(folder)
            }
        }

    override suspend fun deleteFolder(folderId: String) =
        withContext(Dispatchers.IO) {
            folderDao.markFolderDeleted(folderId, System.currentTimeMillis())
            AutoSyncTrigger.requestSync()
        }

    override suspend fun restoreNote(noteId: String) =
        withContext(Dispatchers.IO) {
            noteDao.restoreNote(noteId, System.currentTimeMillis())
            AutoSyncTrigger.requestSync()
        }

    override suspend fun cleanupOldTrashedNotes() = withContext(Dispatchers.IO) {
        val thirtyDaysInMillis = 30L * 24 * 60 * 60 * 1000
        val cutoffTime = System.currentTimeMillis() - thirtyDaysInMillis
        val oldNotes = noteDao.getOldTrashedNotes(cutoffTime)
        var deletedAny = false
        for (note in oldNotes) {
            permanentlyDeleteNote(note.noteId, deletedAt = maxOf(note.updatedAt, note.trashedAt ?: 0L))
            deletedAny = true
        }

        if (deletedAny) {
            AutoSyncTrigger.requestSync()
        }
    }

    override fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories(ACCOUNT_SPACE_ID)

    override suspend fun insertOrUpdateCategory(categoryId: String, name: String, colorHex: String) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            // Preserve the original createdAt across edits so renames don't look like new
            // categories - only updatedAt should move, since that's what sync filters on.
            val existing = categoryDao.getCategoryById(categoryId)
            categoryDao.insertOrUpdateCategory(
                CategoryEntity(
                    categoryId = categoryId,
                    name = name,
                    colorHex = colorHex,
                    spaceId = ACCOUNT_SPACE_ID,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                    isDeleted = false
                )
            )
            AutoSyncTrigger.requestSync()
        }

    override suspend fun deleteCategory(categoryId: String) =
        withContext(Dispatchers.IO) {
            categoryDao.markCategoryDeleted(categoryId, System.currentTimeMillis())
            AutoSyncTrigger.requestSync()
        }

    override suspend fun getCategoriesModifiedSince(timestamp: Long): List<CategoryEntity> =
        categoryDao.getCategoriesModifiedSince(timestamp)

    // Last-write-wins against whatever's already local, mirroring how note/folder sync
    // resolves conflicts elsewhere in this file.
    override suspend fun applyRemoteCategory(category: CategoryEntity) =
        withContext(Dispatchers.IO) {
            val local = categoryDao.getCategoryById(category.categoryId)
            // Strictly greater, not >= - an exact-millisecond tie must not let an incoming remote
            // write silently overwrite a local edit that landed at the same instant.
            if (local == null || category.updatedAt > local.updatedAt) {
                categoryDao.insertOrUpdateCategory(category)
            }
        }

    /** Watches the rows of a database with their cells, times, cover, first image and the names of people they mention. */
    override fun observeDatabaseRows(databaseId: String): Flow<List<DatabaseRow>> =
        combine(
            noteDao.observeRowNotesInTable(databaseId),
            blockDao.observeLivePropertyBlocksOfRowsInTable(databaseId),
            noteDao.observePeople(ACCOUNT_SPACE_ID),
            imageBlockDao.observeImagesOfRowsInTable(databaseId)
        ) { rowNotes, propertyBlockEntities, people, rowImages ->
            val personNamesById = people.personNamesById()
            val firstImagePathByNoteId = rowImages.firstImagePathByNoteId()
            val blocksByRowNoteId = propertyBlockEntities.groupBy(
                keySelector = { it.noteId },
                valueTransform = { decodeStoredBlockOrNull(it.blockDataJson) }
            )
            rowNotes.map { rowNote ->
                buildDatabaseRow(
                    noteId = rowNote.noteId,
                    title = rowNote.title,
                    createdAt = rowNote.createdAt,
                    blocks = blocksByRowNoteId[rowNote.noteId].orEmpty().filterNotNull(),
                    lastEditedAt = rowNote.lastEditedAtForDisplay(),
                    icon = rowNote.icon,
                    coverImagePath = rowNote.coverImagePath,
                    firstImagePath = firstImagePathByNoteId[rowNote.noteId],
                    personNamesById = personNamesById
                )
            }
        }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    /** Returns each note's first image path, from images already listed note by note in the order they appear. */
    private fun List<NoteImagePath>.firstImagePathByNoteId(): Map<String, String> =
        distinctBy { it.noteId }.associate { it.noteId to it.localFilePath }

    override suspend fun createDatabaseRow(
        database: DatabaseBlock,
        templateNoteId: String?,
        cellPreset: DatabaseCellPreset?
    ): DatabaseRowChange.RowPresence =
        withContext(Dispatchers.IO) {
            val rowNoteId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val placeholderValues by lazy { templatePlaceholderValuesProvider.valuesNow() }
            val databaseSpaceId = spaceIdOfDatabase(database.databaseId)
            val template = templateNoteId?.let { noteDao.getNoteById(it) }?.takeIf { it.isTemplate && it.trashedAt == null }
            val blocksBeforePreset = if (template == null) {
                database.newRowBlocks(rowNoteId, now)
            } else {
                val templateBlocks = getNoteContent(template.noteId)?.blocks.orEmpty()
                val blocksFromTemplate = database.rowBlocksFromTemplate(templateBlocks, template.noteId, rowNoteId, now)
                    .withTemplatePlaceholdersFilled(placeholderValues)
                copySubNotesIn(NoteContent(blocks = blocksFromTemplate), databaseSpaceId).blocks
            }
            val blocksMatchingFilters = blocksBeforePreset.withCellsMatchingFilters(database, rowNoteId, now, todayInThisTimeZone())
            val rowBlocks = cellPreset?.let { blocksMatchingFilters.withCellPreset(database, it, rowNoteId, now) } ?: blocksMatchingFilters
            val rowTitle = database.titleMatchingFilters(template?.let { it.title.withTemplatePlaceholdersFilled(placeholderValues) }.orEmpty())
            val rowNote = newRowMetadata(rowNoteId, database, template, title = rowTitle, now = now)
            SyncCoordinator.mutex.withLock {
                saveNoteResolvingSpace(rowNote, NoteContent(blocks = rowBlocks), stampUpdatedAt = true, requestedSpaceId = databaseSpaceId)
            }
            DatabaseRowChange.RowPresence(rowNoteId, wasInTable = false, isInTable = true)
        }

    override suspend fun createRepeatedDatabaseRow(database: DatabaseBlock, rowToCreate: RepeatedRowToCreate): Boolean =
        withContext(Dispatchers.IO) {
            if (noteDao.getNoteById(rowToCreate.rowNoteId) != null) return@withContext false
            val template = noteDao.getNoteById(rowToCreate.templateNoteId)?.takeIf { it.isTemplate && it.trashedAt == null }
                ?: return@withContext false
            val now = System.currentTimeMillis()
            val placeholderValuesForRepeatedRow = templatePlaceholderValuesForDate(rowToCreate.date)
            val templateBlocks = getNoteContent(template.noteId)?.blocks.orEmpty()
            val rowBlocks = database.rowBlocksFromTemplate(
                templateBlocks,
                template.noteId,
                rowToCreate.rowNoteId,
                now,
                keepsBlockIdsSameOnEveryDevice = true
            ).withTemplatePlaceholdersFilled(placeholderValuesForRepeatedRow)
            val databaseSpaceId = spaceIdOfDatabase(database.databaseId)
            val rowContent = copySubNotesIn(NoteContent(blocks = rowBlocks), databaseSpaceId)
            val rowTitle = if (template.title.contains(TemplatePlaceholder.DATE.text)) {
                template.title.withTemplatePlaceholdersFilled(placeholderValuesForRepeatedRow).trim()
            } else {
                repeatedRowTitle(template.title, rowToCreate.date)
            }
            val rowNote = newRowMetadata(
                rowToCreate.rowNoteId,
                database,
                template,
                title = rowTitle,
                now = now
            )
            SyncCoordinator.mutex.withLock {
                if (noteDao.getNoteById(rowToCreate.rowNoteId) != null) return@withLock false
                saveNoteResolvingSpace(rowNote, rowContent, stampUpdatedAt = true, requestedSpaceId = databaseSpaceId)
                true
            }
        }

    private fun newRowMetadata(
        rowNoteId: String,
        database: DatabaseBlock,
        template: NoteMetadataEntity?,
        title: String,
        now: Long
    ) = NoteMetadataEntity(
        noteId = rowNoteId,
        title = title,
        icon = template?.icon,
        coverImagePath = template?.coverImagePath,
        showWordCount = template?.showWordCount ?: false,
        folderId = null,
        isDaily = false,
        dateString = null,
        createdAt = now,
        updatedAt = now,
        filePath = "",
        isSubNote = true,
        databaseId = database.databaseId
    )

    override suspend fun updateDatabaseCell(
        database: DatabaseBlock,
        rowNoteId: String,
        column: DatabaseColumnTarget,
        update: (PropertyBlock) -> PropertyBlock
    ): DatabaseRowChange.Cell? =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val rowNote = noteDao.getNoteById(rowNoteId) ?: return@withLock null
                val blocks = getNoteContent(rowNoteId)?.blocks.orEmpty()
                val now = System.currentTimeMillis()
                val cellBefore = blocks.databaseCellOrNull(column, rowNoteId)
                val cellToEdit = blocks.databaseCellForEditing(database, column, rowNoteId, now) ?: return@withLock null
                val cellAfter = update(cellToEdit).copy(isDeleted = false, updatedAt = now)
                if (cellBefore?.copy(updatedAt = 0L) == cellAfter.copy(updatedAt = 0L)) return@withLock null

                saveNote(rowNote, NoteContent(blocks = blocks.withDatabaseCellPlaced(cellAfter)))
                DatabaseRowChange.Cell(rowNoteId, before = cellBefore, after = cellAfter)
            }
        }

    override suspend fun renameDatabaseRow(rowNoteId: String, title: String): DatabaseRowChange.Title? =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val rowNote = noteDao.getNoteById(rowNoteId) ?: return@withLock null
                if (rowNote.title == title) return@withLock null

                saveRowNoteKeepingItsBlocks(rowNote.copy(title = title, titleUpdatedAt = System.currentTimeMillis()))
                DatabaseRowChange.Title(rowNoteId, before = rowNote.title, after = title)
            }
        }

    /** Saves a new icon for a row's note, or removes it when [icon] is null. */
    override suspend fun setDatabaseRowIcon(rowNoteId: String, icon: String?) =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val rowNote = noteDao.getNoteById(rowNoteId) ?: return@withLock
                if (rowNote.icon == icon) return@withLock

                saveRowNoteKeepingItsBlocks(rowNote.copy(icon = icon, iconUpdatedAt = System.currentTimeMillis()))
            }
        }

    override suspend fun trashDatabaseRow(rowNoteId: String): DatabaseRowChange.RowPresence? =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val rowNote = noteDao.getNoteById(rowNoteId) ?: return@withLock null
                if (rowNote.trashedAt != null) return@withLock null

                saveRowNoteKeepingItsBlocks(rowNote.copy(trashedAt = System.currentTimeMillis()))
                DatabaseRowChange.RowPresence(rowNoteId, wasInTable = true, isInTable = false)
            }
        }

    override suspend fun turnDatabaseRowIntoPage(rowNoteId: String, spaceId: String, folderId: String?): Boolean =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val rowNote = noteDao.getNoteById(rowNoteId) ?: return@withLock false
                if (rowNote.databaseId == null || rowNote.trashedAt != null || rowNote.spaceId != spaceId) return@withLock false
                if (isRowOfLockedTable(rowNote)) return@withLock false

                val now = System.currentTimeMillis()
                saveRowNoteKeepingItsBlocks(
                    rowNote.copy(databaseId = null, isSubNote = false, folderId = folderId, folderUpdatedAt = now, updatedAt = now)
                )
                true
            }
        }

    override suspend fun moveNoteToTable(noteId: String, targetDatabaseId: String): List<TagPoolCopy>? =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val note = noteDao.getNoteById(noteId) ?: return@withLock null
                if (!note.canMoveIntoTableOrNote() || note.databaseId == targetDatabaseId) return@withLock null
                if (isRowOfLockedTable(note)) return@withLock null
                if (spaceIdOfDatabase(targetDatabaseId) != note.spaceId) return@withLock null
                val target = storedDatabaseSettings(targetDatabaseId) ?: return@withLock null
                if (target.isLocked) return@withLock null

                val now = System.currentTimeMillis()
                val noteBlocks = getNoteContent(noteId)?.blocks.orEmpty()
                val move = fittedIntoTable(note, noteBlocks, target, now) ?: return@withLock null
                takePageOutOfItsNotes(note, now)
                if (move.targetSettings != target) {
                    changeDatabaseSettingsWhileLocked(targetDatabaseId) { storedTarget ->
                        move.targetSettings.copy(updatedAt = now).withSettingTimesStamped(before = storedTarget, now)
                    }
                }
                saveNote(
                    note.copy(databaseId = targetDatabaseId, isSubNote = true, folderId = null, folderUpdatedAt = now, updatedAt = now),
                    NoteContent(blocks = move.rowBlocks)
                )
                move.tagPoolCopies
            }
        }

    /** Fits a row's cells, or a note's properties, into the target table; null when the row's table is gone or the note itself shows the target. */
    private suspend fun fittedIntoTable(note: NoteMetadataEntity, noteBlocks: List<NoteBlock>, target: DatabaseBlock, now: Long): RowMoveToTable? {
        val newPropertyId = { UUID.randomUUID().toString() }
        val sourceDatabaseId = note.databaseId
        if (sourceDatabaseId != null) {
            val source = storedDatabaseSettings(sourceDatabaseId) ?: return null
            return rowMovedToTable(note.noteId, noteBlocks, source, target, now, newPropertyId)
        }
        val showsTarget = noteBlocks.any { block -> block is DatabaseBlock && !block.isDeleted && block.databaseId == target.databaseId }
        if (showsTarget) return null
        return noteMovedIntoTable(note.noteId, noteBlocks, target, now, newPropertyId)
    }

    override suspend fun duplicateDatabaseRow(rowNoteId: String): DatabaseRowChange.RowPresence? =
        withContext(Dispatchers.IO) {
            val sourceRow = noteDao.getNoteById(rowNoteId)?.takeIf { it.trashedAt == null } ?: return@withContext null
            val databaseId = sourceRow.databaseId ?: return@withContext null
            val copyRowNoteId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val databaseSpaceId = spaceIdOfDatabase(databaseId)
            val sourceBlocks = getNoteContent(rowNoteId)?.blocks.orEmpty()
            val copiedContent = copySubNotesIn(NoteContent(blocks = sourceBlocks.copiedForRow(rowNoteId, copyRowNoteId)), databaseSpaceId)
            SyncCoordinator.mutex.withLock {
                saveNoteResolvingSpace(
                    rowCopyMetadata(sourceRow, copyRowNoteId, databaseId, createdAt = now, now = now),
                    copiedContent,
                    stampUpdatedAt = true,
                    requestedSpaceId = databaseSpaceId
                )
            }
            DatabaseRowChange.RowPresence(copyRowNoteId, wasInTable = false, isInTable = true)
        }

    override suspend fun addDatabaseColumnToRows(database: DatabaseBlock, column: DatabaseColumnTarget): List<DatabaseRowChange.Cell> =
        changeColumnInEveryRow(database.databaseId, column) { blocks, rowNoteId, now ->
            blocks.withDatabaseColumnShown(database, column, rowNoteId, now)
        }

    override suspend fun removeDatabaseColumnFromRows(databaseId: String, column: DatabaseColumnTarget): List<DatabaseRowChange.Cell> =
        changeColumnInEveryRow(databaseId, column) { blocks, rowNoteId, now ->
            blocks.withDatabaseColumnRemoved(column, rowNoteId, now)
        }

    override suspend fun renameDatabasePropertyInRows(
        databaseId: String,
        propertyId: String,
        newName: String
    ): List<DatabaseRowChange.Cell> =
        changeColumnInEveryRow(databaseId, DatabaseColumnTarget.CustomProperty(propertyId)) { blocks, rowNoteId, now ->
            blocks.withDatabaseCellRenamed(propertyId, rowNoteId, newName, now)
        }

    private suspend fun changeColumnInEveryRow(
        databaseId: String,
        column: DatabaseColumnTarget,
        changeRowBlocks: (blocks: List<NoteBlock>, rowNoteId: String, now: Long) -> List<NoteBlock>
    ): List<DatabaseRowChange.Cell> =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val now = System.currentTimeMillis()
                noteDao.getAllRowNotesIncludingTrashed(databaseId).mapNotNull { rowNote ->
                    val blocks = getNoteContent(rowNote.noteId)?.blocks.orEmpty()
                    val changedBlocks = changeRowBlocks(blocks, rowNote.noteId, now)
                    if (changedBlocks === blocks) return@mapNotNull null
                    val cellAfter = changedBlocks.databaseCellOrNull(column, rowNote.noteId) ?: return@mapNotNull null

                    saveNote(rowNote, NoteContent(blocks = changedBlocks))
                    DatabaseRowChange.Cell(
                        rowNoteId = rowNote.noteId,
                        before = blocks.databaseCellOrNull(column, rowNote.noteId),
                        after = cellAfter
                    )
                }
            }
        }

    override suspend fun applyDatabaseRowChanges(changes: List<DatabaseRowChange>, direction: HistoryDirection) =
        withContext(Dispatchers.IO) {
            val changesInApplyOrder = if (direction == HistoryDirection.UNDO) changes.asReversed() else changes
            SyncCoordinator.mutex.withLock {
                val now = System.currentTimeMillis()
                changesInApplyOrder.groupBy { it.rowNoteId }.forEach { (rowNoteId, rowChanges) ->
                    val rowNote = noteDao.getNoteById(rowNoteId) ?: return@forEach
                    val blocks = getNoteContent(rowNoteId)?.blocks.orEmpty()
                    var updatedRowNote = rowNote
                    var updatedBlocks = blocks

                    rowChanges.forEach { change ->
                        when (change) {
                            is DatabaseRowChange.Cell -> {
                                val currentCell = updatedBlocks.firstOrNull { it.id == change.after.id } as? PropertyBlock
                                change.cellToWrite(direction, currentCell, now)?.let { cellToWrite ->
                                    updatedBlocks = updatedBlocks.withDatabaseCellPlaced(cellToWrite)
                                }
                            }
                            is DatabaseRowChange.Title -> {
                                change.titleToWrite(direction, updatedRowNote.title)?.let { titleToWrite ->
                                    updatedRowNote = updatedRowNote.copy(title = titleToWrite, titleUpdatedAt = now)
                                }
                            }
                            is DatabaseRowChange.RowPresence -> {
                                change.inTableStateToWrite(direction, isCurrentlyInTable = updatedRowNote.trashedAt == null)
                                    ?.let { shouldBeInTable ->
                                        updatedRowNote = updatedRowNote.copy(trashedAt = if (shouldBeInTable) null else now)
                                    }
                            }
                        }
                    }

                    if (updatedRowNote != rowNote || updatedBlocks !== blocks) {
                        saveNote(updatedRowNote, NoteContent(blocks = updatedBlocks))
                    }
                }
            }
        }

    override fun observeDatabaseSettings(databaseId: String): Flow<DatabaseBlock?> =
        blockDao.observeBlocksForNote(databaseNoteId(databaseId))
            .map { entities ->
                entities.firstNotNullOfOrNull { entity ->
                    (decodeStoredBlockOrNull(entity.blockDataJson) as? DatabaseBlock)?.takeIf { it.holdsSharedSettings && it.databaseId == databaseId }
                }
            }
            .transform { settings ->
                if (settings == null && createMissingDatabaseNote(databaseId)) return@transform
                emit(settings)
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)

    override suspend fun changeDatabaseSettings(databaseId: String, change: (DatabaseBlock) -> DatabaseBlock?): Boolean =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock { changeDatabaseSettingsWhileLocked(databaseId, change) }
        }

    /** Saves the table's changed settings, renaming its settings note to match; the caller must hold the sync lock. */
    private suspend fun changeDatabaseSettingsWhileLocked(databaseId: String, change: (DatabaseBlock) -> DatabaseBlock?): Boolean {
        val note = noteDao.getNoteById(databaseNoteId(databaseId)) ?: return false
        val blocks = getNoteContent(note.noteId)?.blocks.orEmpty()
        val settings = blocks.settingsBlockOf(databaseId) ?: return false
        val changedSettings = change(settings) ?: return false
        if (changedSettings == settings) return false

        val renamedNote = if (note.title == changedSettings.title) note else {
            note.copy(title = changedSettings.title, titleUpdatedAt = System.currentTimeMillis())
        }
        saveNote(renamedNote, NoteContent(blocks = blocks.map { if (it.id == settings.id) changedSettings else it }))
        return true
    }

    /** True when the note is a row of a locked table, which keeps its rows; the caller must hold the sync lock. */
    private suspend fun isRowOfLockedTable(note: NoteMetadataEntity): Boolean {
        val databaseId = note.databaseId ?: return false
        val settings = storedDatabaseSettings(databaseId) ?: return false
        return settings.isLocked
    }

    /** Reads the table's shared settings from its settings note, or null when it has none. */
    private suspend fun storedDatabaseSettings(databaseId: String): DatabaseBlock? =
        getNoteContent(databaseNoteId(databaseId))?.blocks.orEmpty().settingsBlockOf(databaseId)

    /** Finds the block holding the table's shared settings among a settings note's blocks. */
    private fun List<NoteBlock>.settingsBlockOf(databaseId: String): DatabaseBlock? =
        firstOrNull { it.id == databaseSettingsBlockId(databaseId) } as? DatabaseBlock

    override suspend fun createDatabase(databaseId: String, spaceId: String?) =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                saveDatabaseNote(newDatabaseSettings(databaseId, System.currentTimeMillis()), spaceId)
            }
        }

    private suspend fun spaceIdOfDatabase(databaseId: String): String? = noteDao.getNoteById(databaseNoteId(databaseId))?.spaceId

    override suspend fun createMissingDatabaseNotes() =
        withContext(Dispatchers.IO) {
            try {
                blockDao.findBlocksContainingIncludingDeleted(DatabaseRowCleanup.DATABASE_BLOCK_JSON_MARKER)
                    .filter { !it.isDeleted }
                    .mapNotNull { (decodeStoredBlockOrNull(it.blockDataJson) as? DatabaseBlock)?.takeUnless { block -> block.holdsSharedSettings }?.databaseId }
                    .distinct()
                    .forEach { databaseId -> createMissingDatabaseNote(databaseId) }
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                cause.printStackTrace()
            }
        }

    private suspend fun createMissingDatabaseNote(databaseId: String): Boolean =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                if (noteDao.getNoteById(databaseNoteId(databaseId)) != null) return@withLock false
                val (hostNoteId, viewWithSettings) = blockDao.findBlocksContainingIncludingDeleted(databaseId)
                    .filter { !it.isDeleted }
                    .mapNotNull { entity ->
                        val databaseBlock = decodeStoredBlockOrNull(entity.blockDataJson) as? DatabaseBlock ?: return@mapNotNull null
                        if (databaseBlock.databaseId != databaseId || databaseBlock.holdsSharedSettings || databaseBlock.isDeleted) return@mapNotNull null
                        entity.noteId to databaseBlock
                    }
                    .maxWithOrNull(compareBy<Pair<String, DatabaseBlock>>({ (_, view) -> view.keepsSharedSettingsInside() }, { (_, view) -> view.updatedAt }))
                    ?: return@withLock false
                saveDatabaseNote(viewWithSettings.sharedSettingsMovedOut(), spaceId = noteDao.getNoteById(hostNoteId)?.spaceId)
                true
            }
        }

    private suspend fun copyDatabaseSettings(sourceDatabaseId: String, copyDatabaseId: String, spaceId: String?) {
        createMissingDatabaseNote(sourceDatabaseId)
        val now = System.currentTimeMillis()
        val sourceSettings = getNoteContent(databaseNoteId(sourceDatabaseId))?.blocks.orEmpty()
            .firstOrNull { it.id == databaseSettingsBlockId(sourceDatabaseId) } as? DatabaseBlock
        val copySettings = sourceSettings?.sharedSettingsCopiedTo(copyDatabaseId, now) ?: newDatabaseSettings(copyDatabaseId, now)
        SyncCoordinator.mutex.withLock {
            saveDatabaseNote(copySettings, spaceId)
        }
    }

    private suspend fun saveDatabaseNote(settings: DatabaseBlock, spaceId: String?) {
        val now = System.currentTimeMillis()
        val databaseNote = NoteMetadataEntity(
            noteId = databaseNoteId(settings.databaseId),
            title = settings.title,
            folderId = null,
            isDaily = false,
            dateString = null,
            createdAt = now,
            updatedAt = now,
            filePath = "",
            isSubNote = true,
            kind = NoteKind.DATABASE
        )
        val content = NoteContent(blocks = listOf(settings))
        if (spaceId == null) saveNote(databaseNote, content) else saveNoteInSpace(spaceId, databaseNote, content)
    }

    override suspend fun getLinkableDatabases(): List<LinkableDatabase> =
        withContext(Dispatchers.IO) {
            shownTablesIn(activeSpaceStore.activeSpaceAndAccountIds())
                .map { shown -> LinkableDatabase(shown.view.databaseId, shown.settings?.title ?: shown.view.title, shown.note.title) }
                .distinctBy { it.databaseId }
        }

    override suspend fun getTablesToMoveInto(noteIds: Collection<String>): List<TableDestination> =
        withContext(Dispatchers.IO) {
            val notes = noteDao.getNotesByIds(noteIds.toList()).filter { note -> note.canMoveIntoTableOrNote() }
            val spaceId = notes.firstOrNull()?.spaceId ?: return@withContext emptyList()
            val shownTables = shownTablesIn(listOf(spaceId))
            val tablesOfTheNotes = notes.mapNotNull { note -> note.databaseId }
            val tablesShownInTheNotes = shownTables.filter { shown -> shown.note.noteId in noteIds }.map { shown -> shown.view.databaseId }
            val leftOutTables = (tablesOfTheNotes + tablesShownInTheNotes).toSet()
            shownTables
                .filter { shown -> shown.view.databaseId !in leftOutTables && !shown.note.isTemplate && shown.settings?.isLocked == false }
                .map { shown -> TableDestination(shown.view.databaseId, spaceId, shown.settings?.title.orEmpty()) }
                .distinctBy { it.databaseId }
        }

    /** A table view in a live note, with the table's shared settings when they were found. */
    private data class ShownTable(val note: NoteMetadataEntity, val view: DatabaseBlock, val settings: DatabaseBlock?)

    /** Finds every table view in a live note of spaceIds, newest note first. */
    private suspend fun shownTablesIn(spaceIds: Collection<String>): List<ShownTable> {
        val databaseBlocksWithNoteIds = blockDao.findBlocksContainingIncludingDeleted(DatabaseRowCleanup.DATABASE_BLOCK_JSON_MARKER)
            .filter { !it.isDeleted }
            .mapNotNull { entity ->
                val databaseBlock = decodeStoredBlockOrNull(entity.blockDataJson) as? DatabaseBlock ?: return@mapNotNull null
                if (databaseBlock.isDeleted) return@mapNotNull null
                entity.noteId to databaseBlock
            }
        val settingsByDatabaseId = databaseBlocksWithNoteIds
            .filter { (_, databaseBlock) -> databaseBlock.holdsSharedSettings }
            .associate { (_, settings) -> settings.databaseId to settings }
        val views = databaseBlocksWithNoteIds.filterNot { (_, databaseBlock) -> databaseBlock.holdsSharedSettings }
        if (views.isEmpty()) return emptyList()
        val notesById = noteDao.getNotesByIds(views.map { (noteId, _) -> noteId }.distinct())
            .filter { it.trashedAt == null && it.spaceId in spaceIds }
            .associateBy { it.noteId }
        return views
            .mapNotNull { (noteId, view) -> notesById[noteId]?.let { note -> ShownTable(note, view, settingsByDatabaseId[view.databaseId]) } }
            .sortedByDescending { shown -> shown.note.updatedAt }
    }

    private suspend fun saveRowNoteKeepingItsBlocks(rowNote: NoteMetadataEntity) {
        saveNote(rowNote, getNoteContent(rowNote.noteId) ?: NoteContent(blocks = emptyList()))
    }

    override fun getAllTemplates(): Flow<List<NoteMetadataEntity>> = activeSpaceStore.inActiveSpace { noteDao.getAllTemplates(it) }

    override fun getAllDatabaseTemplates(): Flow<List<NoteMetadataEntity>> = activeSpaceStore.inActiveSpace { noteDao.getAllDatabaseTemplates(it) }

    override suspend fun createDatabaseTemplate(database: DatabaseBlock): String =
        withContext(Dispatchers.IO) {
            val templateNoteId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val templateNote = NoteMetadataEntity(
                noteId = templateNoteId,
                title = "",
                folderId = null,
                isDaily = false,
                dateString = null,
                createdAt = now,
                updatedAt = now,
                filePath = "",
                isTemplate = true,
                isDatabaseTemplate = true
            )
            SyncCoordinator.mutex.withLock {
                saveNote(templateNote, NoteContent(blocks = database.newRowBlocks(templateNoteId, now)))
            }
            templateNoteId
        }

    override suspend fun deleteTemplate(templateId: String) =
        withContext(Dispatchers.IO) {
            val existing = noteDao.getNoteById(templateId) ?: return@withContext
            val now = System.currentTimeMillis()
            noteDao.insertOrUpdateMetadata(existing.copy(trashedAt = now, updatedAt = now))
            AutoSyncTrigger.requestSync()
        }

    override suspend fun getNotesModifiedSince(timestamp: Long): List<NoteMetadataEntity> {
        return noteDao.getNotesModifiedSince(timestamp)
    }

    override suspend fun indexNote(metadata: NoteMetadataEntity, content: NoteContent) =
        withContext(Dispatchers.IO) {
            try {
                noteIndexer.indexNote(
                    metadata = metadata,
                    content = withDatabaseTitlesFilledIn(content),
                    rowLocation = databaseRowLocationOf(metadata),
                    personNamesById = personNamesLinkedIn(content.blocks, noteDao::getNoteById)
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

    override suspend fun indexNotesShowingDatabase(databaseId: String) =
        withContext(Dispatchers.IO) {
            noteDao.getSearchableNotesByIds(blockDao.noteIdsShowingDatabase(databaseId)).forEach { note ->
                val content = getNoteContent(note.noteId) ?: return@forEach
                indexNote(note, content)
            }
        }

    private suspend fun withDatabaseTitlesFilledIn(content: NoteContent): NoteContent {
        val databaseIds = content.blocks.filterIsInstance<DatabaseBlock>().map { it.databaseId }.distinct()
        if (databaseIds.isEmpty()) return content
        val titlesByDatabaseId = databaseIds.mapNotNull { databaseId ->
            val settings = getNoteContent(databaseNoteId(databaseId))?.blocks.orEmpty()
                .firstOrNull { it.id == databaseSettingsBlockId(databaseId) } as? DatabaseBlock
            settings?.let { databaseId to it.title }
        }.toMap()
        return content.copy(blocks = content.blocks.withDatabaseTitles(titlesByDatabaseId))
    }

    private suspend fun databaseRowLocationOf(rowNote: NoteMetadataEntity): DatabaseRowLocation? {
        val databaseId = rowNote.databaseId ?: return null
        val databaseBlocksWithNoteIds = blockDao.findBlocksContainingIncludingDeleted(databaseId)
            .filter { !it.isDeleted }
            .mapNotNull { entity ->
                val databaseBlock = decodeStoredBlockOrNull(entity.blockDataJson) as? DatabaseBlock ?: return@mapNotNull null
                if (databaseBlock.databaseId != databaseId) return@mapNotNull null
                entity.noteId to databaseBlock
            }
        val (hostNoteId, view) = databaseBlocksWithNoteIds.firstOrNull { (_, databaseBlock) -> !databaseBlock.holdsSharedSettings } ?: return null
        val settings = databaseBlocksWithNoteIds.firstOrNull { (_, databaseBlock) -> databaseBlock.holdsSharedSettings }?.second
        return DatabaseRowLocation(
            databaseTitle = (settings ?: view).title,
            hostNoteTitle = noteDao.getNoteById(hostNoteId)?.title
        )
    }

    override suspend fun indexCanvas(noteId: String, canvas: CanvasContent) =
        withContext(Dispatchers.IO) {
            try {
                val metadata = noteDao.getNoteById(noteId) ?: return@withContext
                val ownerNoteTitle = if (metadata.isSubNote) {
                    blockDao.noteIdsContainingCanvas(noteId).firstNotNullOfOrNull { ownerId ->
                        noteDao.getNoteById(ownerId)?.title?.takeIf { it.isNotBlank() }
                    }
                } else {
                    null
                }
                noteIndexer.indexCanvas(metadata, canvas, ownerNoteTitle)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

    override suspend fun indexStoredCanvas(noteId: String) =
        withContext(Dispatchers.IO) {
            val storedCanvas = CanvasContent(
                nodes = canvasDao.getAllNodesForNoteIncludingDeleted(noteId),
                edges = canvasDao.getAllEdgesForNoteIncludingDeleted(noteId),
                strokes = canvasDao.getAllStrokesForNoteIncludingDeleted(noteId)
            )
            indexCanvas(noteId, storedCanvas)
        }

    override suspend fun getAllCanvasNotesAcrossSpaces(): List<NoteMetadataEntity> =
        withContext(Dispatchers.IO) { noteDao.getAllCanvasNotesAcrossSpaces() }

    override suspend fun indexDailyNote(dateString: String, content: NoteContent, metadata: NoteMetadataEntity) =
        withContext(Dispatchers.IO) {
            try {
                noteIndexer.indexNote(
                    metadata = metadata,
                    content = withDatabaseTitlesFilledIn(content),
                    personNamesById = personNamesLinkedIn(content.blocks, noteDao::getNoteById)
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

    private fun extractActiveCheckboxes(blocks: List<NoteBlock>): List<CheckboxBlock> =
        blocks.filterIsInstance<CheckboxBlock>().filter { !it.isDeleted }

    /** Rebuilds this note's rows in calendar_tasks on every save, so the calendar, Tasks and widgets read to-dos without parsing block JSON. */
    private suspend fun syncCalendarTasks(
        spaceId: String,
        noteId: String,
        blocks: List<NoteBlock>,
        sourceType: TaskSource,
        dailyDateString: String? = null
    ) {
        val allCheckboxes = extractActiveCheckboxes(blocks)
        val parentTaskIdsBySubtaskId = blocks.parentTaskIdsBySubtaskId()
        val tasksToInsert = allCheckboxes.map { block ->
            val targetDate = when (sourceType) {
                TaskSource.DAILY -> dailyDateString ?: ""
                TaskSource.NOTE -> {
                    if (block.reminderTimestamp != null) {
                        val instant = Instant.fromEpochMilliseconds(block.reminderTimestamp)
                        val dt = instant.toLocalDateTime(TimeZone.currentSystemDefault())
                        val monthStr = dt.month.number.toString().padStart(2, '0')
                        val dayStr = dt.day.toString().padStart(2, '0')
                        "${dt.year}-${monthStr}-${dayStr}"
                    } else ""
                }
            }

            val (recurrenceFrequency, recurrenceInterval, recurrenceDaysOfWeek) =
                block.recurrenceRule?.toEntityColumns() ?: Triple(null, 1, null)

            CalendarTaskEntity(
                blockId = block.id,
                noteId = noteId,
                text = block.text,
                isChecked = block.isChecked,
                targetDate = targetDate,
                reminderTimestamp = block.reminderTimestamp,
                sourceType = sourceType,
                categoryId = block.categoryId,
                durationMinutes = block.durationMinutes,
                url = block.url,
                description = block.description,
                location = block.location,
                locationLatitude = block.locationCoordinates?.latitude,
                locationLongitude = block.locationCoordinates?.longitude,
                recurrenceFrequency = recurrenceFrequency,
                recurrenceInterval = recurrenceInterval,
                recurrenceDaysOfWeek = recurrenceDaysOfWeek,
                recurrenceUntil = block.recurrenceRule?.untilDateString,
                recurrenceMonthlyKind = block.recurrenceRule?.monthlyKind,
                spaceId = spaceId,
                isAllDay = block.allDay != null,
                allDayLengthInDays = block.allDay?.lengthInDays ?: 1,
                isAllDayReminderOn = block.allDay?.isReminderOn ?: true,
                personNoteIds = block.personNoteIds.toPersonNoteIdsColumn(),
                priority = block.priority,
                isInProgress = block.countsAsInProgress,
                parentBlockId = parentTaskIdsBySubtaskId[block.id],
                reminderMinutesBefore = block.reminderMinutesBefore.toReminderMinutesColumn()
            )
        }

        calendarTaskDao.replaceTasksForNote(spaceId, noteId, tasksToInsert)
    }

    override suspend fun blockIdsSavedBefore(blockIds: Collection<String>): Set<String> =
        withContext(Dispatchers.IO) {
            blockIds.distinct().chunked(SQL_VARIABLES_PER_QUERY).flatMap { chunk -> blockDao.findSavedBlockIdsIncludingDeleted(chunk) }.toSet()
        }

    override suspend fun liveBlockIdsAmong(blockIds: Collection<String>): Set<String> =
        withContext(Dispatchers.IO) {
            blockIds.distinct().chunked(SQL_VARIABLES_PER_QUERY).flatMap { chunk -> blockDao.findLiveBlockIds(chunk) }.toSet()
        }

    private suspend fun syncMediaReferences(noteId: String, blocks: List<NoteBlock>) {
        mediaReferenceDao.deleteByNoteId(noteId)

        val references = MediaReferenceScanner.extractMediaFileNames(blocks)
            .map { fileName -> MediaReferenceEntity(noteId = noteId, fileName = fileName) }

        if (references.isNotEmpty()) {
            mediaReferenceDao.upsertReferences(references)
        }
    }

    // Rebuilds the ImageBlockEntity projection table for a given note on every save.
    // ImagesScreen reads from this table via getAllImagesFlow() — a Room Flow that
    // emits automatically whenever this table changes.
    private suspend fun syncImageBlocks(
        noteId: String,
        blocks: List<NoteBlock>,
        sourceType: TaskSource,
        noteCreatedAt: Long
    ) {
        imageBlockDao.deleteByNoteId(noteId)

        val images = blocks
            .filterIsInstance<ImageBlock>()
            .filter { !it.isDeleted && it.localFilePath != null }
            .map { block ->
                ImageBlockEntity(
                    blockId = block.id,
                    noteId = noteId,
                    localFilePath = block.localFilePath!!,
                    noteCreatedAt = noteCreatedAt,
                    sourceType = sourceType,
                    sourceUrl = block.sourceUrl
                )
            }

        if (images.isNotEmpty()) {
            imageBlockDao.upsertImages(images)
        }
    }

    override fun getAllImagesFlow(): Flow<List<ImageBlockEntity>> = activeSpaceStore.inActiveSpaceAndAccount { imageBlockDao.getAllImagesFlow(it) }

    // Rebuilds the DocumentBlockEntity projection table for a given note on every save.
    // DocumentsScreen reads from this via getAllDocumentsFlow().
    private suspend fun syncDocumentBlocks(
        noteId: String,
        blocks: List<NoteBlock>,
        sourceType: TaskSource,
        noteCreatedAt: Long
    ) {
        documentBlockDao.deleteByNoteId(noteId)

        val documents = blocks
            .filterIsInstance<DocumentBlock>()
            .filter { !it.isDeleted && it.localFilePath != null }
            .map { block ->
                DocumentBlockEntity(
                    blockId = block.id,
                    noteId = noteId,
                    localFilePath = block.localFilePath!!,
                    fileName = block.fileName,
                    mimeType = block.mimeType,
                    fileSizeString = block.fileSizeString,
                    noteCreatedAt = noteCreatedAt,
                    sourceType = sourceType
                )
            }

        if (documents.isNotEmpty()) {
            documentBlockDao.upsertDocuments(documents)
        }
    }

    override fun getAllDocumentsFlow(): Flow<List<DocumentBlockEntity>> =
        activeSpaceStore.inActiveSpaceAndAccount { documentBlockDao.getAllDocumentsFlow(it) }

    // Rebuilds the BookmarkBlockEntity projection table for a given note on every save.
    // BookmarksScreen reads from this via getAllBookmarksFlow().
    private suspend fun syncBookmarkBlocks(
        noteId: String,
        blocks: List<NoteBlock>,
        sourceType: TaskSource,
        noteUpdatedAt: Long
    ) {
        bookmarkBlockDao.deleteByNoteId(noteId)

        val bookmarks = blocks
            .filterIsInstance<BookmarkBlock>()
            .filter { !it.isDeleted && it.url.isNotBlank() }
            .map { block ->
                BookmarkBlockEntity(
                    blockId = block.id,
                    noteId = noteId,
                    url = block.url,
                    title = block.title,
                    description = block.description,
                    previewImageUrl = block.previewImageUrl,
                    noteUpdatedAt = noteUpdatedAt,
                    sourceType = sourceType
                )
            }

        if (bookmarks.isNotEmpty()) {
            bookmarkBlockDao.upsertBookmarks(bookmarks)
        }
    }

    override fun getAllBookmarksFlow(): Flow<List<BookmarkBlockEntity>> =
        activeSpaceStore.inActiveSpaceAndAccount { bookmarkBlockDao.getAllBookmarksFlow(it) }

    override fun getImagesCount(): Flow<Int> = activeSpaceStore.inActiveSpaceAndAccount { imageBlockDao.getImagesCount(it) }
    override fun getDocumentsCount(): Flow<Int> = activeSpaceStore.inActiveSpaceAndAccount { documentBlockDao.getDocumentsCount(it) }
    override fun getBookmarksCount(): Flow<Int> = activeSpaceStore.inActiveSpaceAndAccount { bookmarkBlockDao.getBookmarksCount(it) }

    /** Reads the open space's notes that can be linked to, without the hidden notes behind lists. */
    override fun getAllLinkableNotes(): Flow<List<NoteMetadataEntity>> =
        activeSpaceStore.inActiveSpace { noteDao.getLinkableNotesInSpaces(listOf(it)) }
            .map { notes -> notes.withoutHiddenListNotes() }
            .flowOn(Dispatchers.IO)

    /** Reads the open space's linkable notes together with the account space's, where daily-page notes live. */
    override fun getLinkableNotesWithDailyPageNotes(): Flow<List<NoteMetadataEntity>> =
        activeSpaceStore.inActiveSpaceAndAccount { noteDao.getLinkableNotesInSpaces(it) }
            .map { notes -> notes.withoutHiddenListNotes() }
            .flowOn(Dispatchers.IO)

    /** Reads every space's notes for mention titles, skipping updates that change nothing a mention shows. */
    override fun getNotesInEverySpaceForMentions(): Flow<List<NoteMetadataEntity>> =
        noteDao.getNotesInEverySpace()
            .distinctUntilChanged { old, new -> old.mentionDetails() == new.mentionDetails() }
            .flowOn(Dispatchers.IO)

    /** Turns the every-space note list into an id-to-title map for mention previews. */
    override fun getNoteTitlesInEverySpace(): Flow<Map<String, String>> =
        getNotesInEverySpaceForMentions().map { notes -> notes.associate { note -> note.noteId to note.title } }

    /** The parts of each note a mention shows: its id, title and whether it is in the Trash. */
    private fun List<NoteMetadataEntity>.mentionDetails(): List<MentionDetails> =
        map { note -> MentionDetails(noteId = note.noteId, title = note.title, isTrashed = note.trashedAt != null) }

    /** Leaves out the hidden notes behind watchlists and reading lists, which have no title of their own. */
    private suspend fun List<NoteMetadataEntity>.withoutHiddenListNotes(): List<NoteMetadataEntity> {
        if (none { it.isSubNote && it.title.isEmpty() }) return this
        val listNoteIds = findListBlocksIncludingDeleted().mapNotNullTo(HashSet()) { (_, block) -> block.hiddenListNoteIdOrNull() }
        return filterNot { it.noteId in listNoteIds }
    }

    override suspend fun getLinkableCanvases(): List<NoteMetadataEntity> =
        withContext(Dispatchers.IO) { noteDao.getLinkableCanvases(activeSpaceStore.activeSpaceAndAccountIds()) }

    override fun observeNoteMetadata(noteId: String): Flow<NoteMetadataEntity?> = noteDao.observeNoteById(noteId)

    override suspend fun copyEmbeddedCanvasesIn(content: NoteContent): NoteContent = copyEmbeddedCanvasesIn(content, spaceId = null)

    private suspend fun copySubNotesIn(content: NoteContent, spaceId: String?): NoteContent =
        copyListsIn(
            copyDatabasesIn(copyEmbeddedCanvasesIn(content, spaceId), spaceId, copyIdsBySourceDatabaseId = mutableMapOf(), copyRowIdsBySourceDatabaseId = mutableMapOf()),
            spaceId
        )

    /** Gives the watchlists and reading lists in this content their own copies of their titles. */
    override suspend fun copyListsIn(content: NoteContent): NoteContent = copyListsIn(content, spaceId = null)

    /** Copies each list's hidden note once and points the blocks at the copies; the copies go to the given space. */
    private suspend fun copyListsIn(content: NoteContent, spaceId: String?): NoteContent = withContext(Dispatchers.IO) {
        val copyIdsBySourceListNoteId = mutableMapOf<String, String>()
        val blocks = content.blocks.map { block ->
            val listNoteId = block.hiddenListNoteIdOrNull()
            if (listNoteId == null || block.isDeleted) return@map block
            val copiedListNoteId = copyIdsBySourceListNoteId.getOrPut(listNoteId) {
                copyHiddenListNote(listNoteId, spaceId) ?: listNoteId
            }
            block.withHiddenListNoteId(copiedListNoteId)
        }
        content.copy(blocks = blocks)
    }

    /** Copies a list's hidden note with the movies or books in it, and returns the copy's id, or null when the note is missing. */
    private suspend fun copyHiddenListNote(sourceListNoteId: String, spaceId: String?): String? {
        val source = noteDao.getNoteById(sourceListNoteId)?.takeIf { it.isSubNote } ?: return null
        val copiedBlocks = getNoteContent(sourceListNoteId)?.blocks.orEmpty()
            .filter { (it is MovieBlock || it is BookBlock) && !it.isDeleted }
            .map { it.deepCopyWithNewIds() }
        val copyNoteId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val copyMetadata = NoteMetadataEntity(
            noteId = copyNoteId,
            title = source.title,
            folderId = null,
            isDaily = false,
            dateString = null,
            createdAt = now,
            updatedAt = now,
            filePath = "note_$copyNoteId.json",
            isSubNote = true
        )
        SyncCoordinator.mutex.withLock {
            saveNoteResolvingSpace(copyMetadata, NoteContent(blocks = copiedBlocks), stampUpdatedAt = true, requestedSpaceId = spaceId)
        }
        return copyNoteId
    }

    private suspend fun copyEmbeddedCanvasesIn(content: NoteContent, spaceId: String?): NoteContent = withContext(Dispatchers.IO) {
        val copyIdsBySourceCanvasId = mutableMapOf<String, String>()
        val blocks = content.blocks.map { block ->
            if (block !is CanvasBlock || block.isDeleted) return@map block
            val copiedCanvasNoteId = copyIdsBySourceCanvasId.getOrPut(block.canvasNoteId) {
                copyEmbeddedCanvas(block.canvasNoteId, spaceId) ?: block.canvasNoteId
            }
            block.copy(canvasNoteId = copiedCanvasNoteId)
        }
        content.copy(blocks = blocks)
    }

    private suspend fun copyEmbeddedCanvas(sourceCanvasNoteId: String, spaceId: String?): String? {
        val source = noteDao.getNoteById(sourceCanvasNoteId)?.takeIf { it.isEmbeddedCanvas } ?: return null
        val copyNoteId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val copiedCanvas = canvasCopiedTo(sourceCanvasNoteId, copyNoteId, now)
        val copyMetadata = NoteMetadataEntity(
            noteId = copyNoteId,
            title = source.title,
            folderId = null,
            isDaily = false,
            dateString = null,
            createdAt = now,
            updatedAt = now,
            filePath = "note_$copyNoteId.json",
            isSubNote = true,
            kind = NoteKind.CANVAS
        )
        SyncCoordinator.mutex.withLock {
            saveNoteResolvingSpace(copyMetadata, NoteContent(blocks = emptyList()), stampUpdatedAt = true, requestedSpaceId = spaceId)
            saveCanvas(copiedCanvas)
        }
        return copyNoteId
    }

    /** Reads a canvas's live cards, links and drawings with fresh ids that belong to copyNoteId. */
    private suspend fun canvasCopiedTo(sourceCanvasNoteId: String, copyNoteId: String, now: Long): CanvasContent =
        CanvasContent(
            nodes = canvasDao.getAllNodesForNoteIncludingDeleted(sourceCanvasNoteId),
            edges = canvasDao.getAllEdgesForNoteIncludingDeleted(sourceCanvasNoteId),
            strokes = canvasDao.getAllStrokesForNoteIncludingDeleted(sourceCanvasNoteId)
        ).copiedForNote(copyNoteId, now) { UUID.randomUUID().toString() }

    /** Writes a canvas's cards, links and drawings to the database. */
    private suspend fun saveCanvas(canvas: CanvasContent) {
        canvasDao.upsertNodes(canvas.nodes)
        canvasDao.upsertEdges(canvas.edges)
        canvasDao.upsertStrokes(canvas.strokes)
    }

    override suspend fun duplicateNote(noteId: String): String? =
        withContext(Dispatchers.IO) {
            val source = noteDao.getNoteById(noteId) ?: return@withContext null
            if (!source.canBeDuplicated()) return@withContext null
            val titlesInSameFolder = noteDao.getAllNotes(source.spaceId).first()
                .filter { note -> note.folderId == source.folderId }
                .mapTo(HashSet()) { note -> note.title }
            val copyMetadata = metadataForCopy(source).copy(
                title = duplicateNoteTitle(source.title, titlesInSameFolder),
                sortOrder = sortOrderRightBelow(source)
            )
            saveCopyOf(source, copyMetadata)
        }

    override suspend fun copyNoteToSpace(noteId: String, spaceId: String, folderId: String?, parentNoteId: String?): String? =
        withContext(Dispatchers.IO) {
            val source = noteDao.getNoteById(noteId) ?: return@withContext null
            if (!source.canBeMoved()) return@withContext null
            if (parentNoteId == null) return@withContext saveCopyOf(source, metadataForCopy(source).copy(spaceId = spaceId, folderId = folderId))

            val parent = noteDao.getNoteById(parentNoteId) ?: return@withContext null
            if (!source.canMoveIntoTableOrNote() || !parent.canHoldMovedNotes() || parent.spaceId != spaceId) return@withContext null
            val copyNoteId = saveCopyOf(source, metadataForCopy(source).copy(spaceId = spaceId, folderId = null, isSubNote = true))
            SyncCoordinator.mutex.withLock { linkPageAtEndOf(parentNoteId, copyNoteId, System.currentTimeMillis()) }
            copyNoteId
        }

    /** Builds a copy's details with a fresh id: the source's title, look, kind, folder and space, not placed by hand. */
    private fun metadataForCopy(source: NoteMetadataEntity): NoteMetadataEntity {
        val now = System.currentTimeMillis()
        return NoteMetadataEntity(
            noteId = UUID.randomUUID().toString(),
            title = source.title,
            icon = source.icon,
            folderId = source.folderId,
            isDaily = false,
            dateString = null,
            createdAt = now,
            updatedAt = now,
            filePath = "",
            snippet = source.snippet,
            coverImagePath = source.coverImagePath,
            showWordCount = source.showWordCount,
            spaceId = source.spaceId,
            kind = source.kind
        )
    }

    /** Places the copy right below the source in a hand-sorted list; 0 stays 0, meaning "never placed by hand". */
    private fun sortOrderRightBelow(source: NoteMetadataEntity): Int =
        if (source.sortOrder == 0) 0 else source.sortOrder + 1

    /** Saves the source's blocks, or its canvas, as the note copyMetadata describes, indexes it for search and returns its id. */
    private suspend fun saveCopyOf(source: NoteMetadataEntity, copyMetadata: NoteMetadataEntity): String {
        val copyNoteId = copyMetadata.noteId
        val copiedContent = copiedLiveBlocksOf(source, copyMetadata.spaceId)
        val copiedCanvas = if (source.kind == NoteKind.CANVAS) canvasCopiedTo(source.noteId, copyNoteId, copyMetadata.createdAt) else null
        SyncCoordinator.mutex.withLock {
            saveNoteResolvingSpace(copyMetadata, copiedContent, stampUpdatedAt = true, requestedSpaceId = copyMetadata.spaceId)
            if (copiedCanvas != null) saveCanvas(copiedCanvas)
        }
        if (copiedCanvas != null) indexStoredCanvas(copyNoteId) else indexNote(copyMetadata, copiedContent)
        return copyNoteId
    }

    /** Copies the note's live blocks with fresh ids, giving its tables, embedded canvases and watchlists copies of their own in spaceId. */
    private suspend fun copiedLiveBlocksOf(source: NoteMetadataEntity, spaceId: String): NoteContent {
        val liveBlocks = getNoteContent(source.noteId)?.blocks.orEmpty().filterNot { block -> block.isDeleted }
        return copySubNotesIn(NoteContent(blocks = liveBlocks).deepCopyWithNewIds(), spaceId)
    }

    override suspend fun moveNoteToFolder(noteId: String, folderId: String?) {
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val note = noteDao.getNoteById(noteId) ?: return@withLock
                val isPage = note.isPageInsideNote()
                if (!isPage && note.folderId == folderId) return@withLock
                val content = getNoteContent(noteId) ?: NoteContent(blocks = emptyList())
                val now = System.currentTimeMillis()
                takePageOutOfItsNotes(note, now)
                val isSubNote = if (isPage) false else note.isSubNote
                saveNote(note.copy(folderId = folderId, isSubNote = isSubNote, folderUpdatedAt = now, updatedAt = now), content)
            }
        }
    }

    override suspend fun moveNoteIntoNote(noteId: String, parentNoteId: String): Boolean =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val note = noteDao.getNoteById(noteId) ?: return@withLock false
                val parent = noteDao.getNoteById(parentNoteId) ?: return@withLock false
                if (!note.canMoveIntoTableOrNote() || !parent.canHoldMovedNotes()) return@withLock false
                if (note.spaceId != parent.spaceId || isSameOrPageInside(parentNoteId, noteId, note.spaceId)) return@withLock false
                if (isRowOfLockedTable(note)) return@withLock false

                val now = System.currentTimeMillis()
                takePageOutOfItsNotes(note, now)
                val content = getNoteContent(noteId) ?: NoteContent(blocks = emptyList())
                saveNote(note.copy(isSubNote = true, databaseId = null, folderId = null, folderUpdatedAt = now, updatedAt = now), content)
                linkPageAtEndOf(parentNoteId, noteId, now)
                true
            }
        }

    override suspend fun getNoteTargetsIn(spaceIds: Collection<String>): List<NoteTarget> =
        withContext(Dispatchers.IO) {
            val notes = noteDao.getLinkableNotesInSpaces(spaceIds.toList()).first().filter { note -> note.canHoldMovedNotes() }
            val parentIdsByPageId = linkingNoteIdsByLinkedNoteId(spaceIds)
            notes.mapNotNull { note ->
                if (!note.isSubNote) return@mapNotNull NoteTarget(note.noteId, note.spaceId, note.title, note.folderId, parentNoteId = null, updatedAt = note.updatedAt)
                val parentNoteId = parentIdsByPageId[note.noteId] ?: return@mapNotNull null
                NoteTarget(note.noteId, note.spaceId, note.title, folderId = null, parentNoteId = parentNoteId, updatedAt = note.updatedAt)
            }
        }

    /** Adds a link block to the page as the parent note's last block. */
    private suspend fun linkPageAtEndOf(parentNoteId: String, pageNoteId: String, now: Long) {
        val parent = noteDao.getNoteById(parentNoteId) ?: return
        val blocks = getNoteContent(parentNoteId)?.blocks.orEmpty()
        val link = LinkedNoteBlock(id = UUID.randomUUID().toString(), linkedNoteId = pageNoteId, updatedAt = now)
        saveNote(parent.copy(updatedAt = now), NoteContent(blocks = blocks + link))
    }

    /** Takes a page out of the notes it is inside by deleting their link blocks to it; notes that aren't pages keep every link to them. */
    private suspend fun takePageOutOfItsNotes(note: NoteMetadataEntity, now: Long) {
        if (!note.isPageInsideNote()) return
        for (parentNoteId in noteIdsLinkingTo(note.noteId, note.spaceId)) {
            val parent = noteDao.getNoteById(parentNoteId) ?: continue
            val blocks = getNoteContent(parentNoteId)?.blocks.orEmpty().map { block ->
                if (block is LinkedNoteBlock && block.linkedNoteId == note.noteId && !block.isDeleted) block.copy(isDeleted = true, updatedAt = now) else block
            }
            saveNote(parent.copy(updatedAt = now), NoteContent(blocks = blocks))
        }
    }

    /** Finds the notes of spaceId that hold a live link block to noteId. */
    private suspend fun noteIdsLinkingTo(noteId: String, spaceId: String): List<String> =
        blockDao.findLiveBlocksInSpaceContaining(spaceId, noteId)
            .filter { entity -> (decodeStoredBlockOrNull(entity.blockDataJson) as? LinkedNoteBlock)?.linkedNoteId == noteId }
            .map { entity -> entity.noteId }
            .distinct()

    /** Maps each note linked from a live link block in spaceIds to the note holding that link, taking the newest link when there are several. */
    private suspend fun linkingNoteIdsByLinkedNoteId(spaceIds: Collection<String>): Map<String, String> =
        spaceIds.flatMap { spaceId -> blockDao.findLiveBlocksInSpaceContaining(spaceId, LINKED_NOTE_BLOCK_JSON_MARKER) }
            .mapNotNull { entity ->
                val link = decodeStoredBlockOrNull(entity.blockDataJson) as? LinkedNoteBlock ?: return@mapNotNull null
                link to entity.noteId
            }
            .groupBy { (link, _) -> link.linkedNoteId }
            .mapValues { (_, links) -> links.maxBy { (link, _) -> link.updatedAt }.second }

    /** True when noteId is ancestorNoteId itself or a page somewhere inside it, following the notes each page is linked inside. */
    private suspend fun isSameOrPageInside(noteId: String, ancestorNoteId: String, spaceId: String): Boolean {
        val parentIdsByPageId = linkingNoteIdsByLinkedNoteId(listOf(spaceId))
        val visitedNoteIds = HashSet<String>()
        var currentNoteId: String? = noteId
        while (currentNoteId != null && visitedNoteIds.add(currentNoteId)) {
            if (currentNoteId == ancestorNoteId) return true
            val current = noteDao.getNoteById(currentNoteId) ?: return false
            currentNoteId = if (current.isPageInsideNote()) parentIdsByPageId[currentNoteId] else null
        }
        return false
    }

    override suspend fun copyDatabasesIn(content: NoteContent): NoteContent = withContext(Dispatchers.IO) {
        copyDatabasesIn(content, spaceId = null, copyIdsBySourceDatabaseId = mutableMapOf(), copyRowIdsBySourceDatabaseId = mutableMapOf())
    }

    private suspend fun copyDatabasesIn(
        content: NoteContent,
        spaceId: String?,
        copyIdsBySourceDatabaseId: MutableMap<String, String>,
        copyRowIdsBySourceDatabaseId: MutableMap<String, Map<String, String>>
    ): NoteContent {
        val liveSourceDatabaseIds = content.blocks.filterIsInstance<DatabaseBlock>()
            .filterNot { it.isDeleted || it.isLinkedDatabase }
            .mapTo(HashSet()) { it.databaseId }
        val blocks = content.blocks.map { block ->
            if (block !is DatabaseBlock) return@map block
            if (block.isLinkedDatabase && block.databaseId !in liveSourceDatabaseIds) return@map block
            val copiedDatabaseId = copyIdsBySourceDatabaseId[block.databaseId] ?: UUID.randomUUID().toString().also { copiedDatabaseId ->
                copyIdsBySourceDatabaseId[block.databaseId] = copiedDatabaseId
                copyRowIdsBySourceDatabaseId[block.databaseId] = if (block.databaseId in liveSourceDatabaseIds) {
                    copyDatabaseSettings(block.databaseId, copiedDatabaseId, spaceId)
                    copyDatabaseRows(block.databaseId, copiedDatabaseId, spaceId, copyIdsBySourceDatabaseId, copyRowIdsBySourceDatabaseId)
                } else {
                    emptyMap()
                }
            }
            block.copy(databaseId = copiedDatabaseId).withRowIdsReplaced(copyRowIdsBySourceDatabaseId[block.databaseId].orEmpty())
        }
        return content.copy(blocks = blocks)
    }

    private suspend fun copyDatabaseRows(
        sourceDatabaseId: String,
        copyDatabaseId: String,
        spaceId: String?,
        copyIdsBySourceDatabaseId: MutableMap<String, String>,
        copyRowIdsBySourceDatabaseId: MutableMap<String, Map<String, String>>
    ): Map<String, String> {
        val copyIdsBySourceRowId = mutableMapOf<String, String>()
        val sourceRows = noteDao.getAllRowNotesIncludingTrashed(sourceDatabaseId)
            .filter { it.trashedAt == null }
            .sortedWith(compareBy({ it.createdAt }, { it.noteId }))
        val now = System.currentTimeMillis()
        sourceRows.forEachIndexed { index, sourceRow ->
            val copyRowNoteId = UUID.randomUUID().toString()
            copyIdsBySourceRowId[sourceRow.noteId] = copyRowNoteId
            val sourceBlocks = getNoteContent(sourceRow.noteId)?.blocks.orEmpty()
            val copiedContent = copyDatabasesIn(
                copyEmbeddedCanvasesIn(NoteContent(blocks = sourceBlocks.copiedForRow(sourceRow.noteId, copyRowNoteId)), spaceId),
                spaceId,
                copyIdsBySourceDatabaseId,
                copyRowIdsBySourceDatabaseId
            )
            SyncCoordinator.mutex.withLock {
                saveNoteResolvingSpace(
                    rowCopyMetadata(sourceRow, copyRowNoteId, copyDatabaseId, createdAt = now + index, now = now),
                    copiedContent,
                    stampUpdatedAt = true,
                    requestedSpaceId = spaceId
                )
            }
        }
        return copyIdsBySourceRowId
    }

    private fun rowCopyMetadata(
        sourceRow: NoteMetadataEntity,
        copyRowNoteId: String,
        copyDatabaseId: String,
        createdAt: Long,
        now: Long
    ) = NoteMetadataEntity(
        noteId = copyRowNoteId,
        title = sourceRow.title,
        icon = sourceRow.icon,
        coverImagePath = sourceRow.coverImagePath,
        showWordCount = sourceRow.showWordCount,
        folderId = null,
        isDaily = false,
        dateString = null,
        createdAt = createdAt,
        updatedAt = now,
        filePath = "",
        isSubNote = true,
        databaseId = copyDatabaseId
    )

    override suspend fun updateNoteSortOrder(noteId: String, order: Int) =
        withContext(Dispatchers.IO) {
            noteDao.updateNoteSortOrder(noteId, order, System.currentTimeMillis())
            AutoSyncTrigger.requestSync()
        }

    override suspend fun addNoteToFavorites(noteId: String) =
        withContext(Dispatchers.IO) {
            noteDao.addNoteToFavorites(noteId, System.currentTimeMillis())
            AutoSyncTrigger.requestSync()
        }

    override suspend fun removeNoteFromFavoritesAndMoveToRoot(noteId: String) =
        withContext(Dispatchers.IO) {
            noteDao.removeNoteFromFavoritesAndMoveToRoot(noteId, System.currentTimeMillis())
            AutoSyncTrigger.requestSync()
        }

    override suspend fun updateFolderSortOrder(folderId: String, order: Int) =
        withContext(Dispatchers.IO) {
            folderDao.updateFolderSortOrder(folderId, order)
        }

    // clear cache after import
    override fun clearCaches() {
        noteContentCache.value = emptyMap()
        dailyNoteCache.value = emptyMap()
    }
}

/** What a mention shows of a note, compared to skip updates that change nothing visible. */
private data class MentionDetails(val noteId: String, val title: String, val isTrashed: Boolean)
