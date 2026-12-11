package com.emberr.domain.repository

import com.emberr.data.local.room.dao.BlockDao
import com.emberr.data.local.room.dao.BookmarkBlockDao
import com.emberr.data.local.room.dao.CalendarEventExceptionDao
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.data.local.room.dao.CanvasDao
import com.emberr.data.local.room.dao.CategoryDao
import com.emberr.data.local.room.dao.DocumentBlockDao
import com.emberr.data.local.room.dao.FolderDao
import com.emberr.data.local.room.dao.ImageBlockDao
import com.emberr.data.local.room.dao.MediaReferenceDao
import com.emberr.data.local.room.dao.MovieBlockDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.dao.PropertyTagDao
import com.emberr.data.local.room.dao.CustomPropertyDao
import com.emberr.data.local.room.dao.SelfHostDeletedNoteDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.BookmarkBlockEntity
import com.emberr.data.local.room.entity.MovieBlockEntity
import com.emberr.data.local.room.entity.CalendarEventExceptionEntity
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.DocumentBlockEntity
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.ImageBlockEntity
import com.emberr.data.local.room.entity.MediaReferenceEntity
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.PropertyTagEntity
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.data.local.room.entity.SelfHostDeletedNoteEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.data.local.room.entity.toEntityColumns
import com.emberr.data.local.room.entity.locationCoordinates
import com.emberr.data.local.room.entity.personNoteIdList
import com.emberr.data.local.room.entity.toPersonNoteIdsColumn
import com.emberr.data.local.room.entity.shownOnDateString
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.data.local.room.entity.toAllDaySpan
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
import com.emberr.domain.database.DatabaseCellPreset
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.DatabaseRowChange
import com.emberr.domain.database.DatabaseRowCleanup
import com.emberr.domain.database.RepeatedRowToCreate
import com.emberr.domain.database.repeatedRowTitle
import com.emberr.domain.database.HistoryDirection
import com.emberr.domain.database.LinkableDatabase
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
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import com.emberr.domain.people.personNamesById
import com.emberr.domain.people.personNamesLinkedIn
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.BookmarkBlock
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CanvasBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.CodeBlock
import com.emberr.domain.model.CredentialsBlock
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DocumentBlock
import com.emberr.domain.model.HeadingBlock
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
import com.emberr.domain.model.NoteSearchResult
import com.emberr.domain.model.NumberedListBlock
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceEngine
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.RecurrenceSeriesShift
import com.emberr.domain.model.shiftRecurringSeries
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.generateDailyNoteSnippet
import com.emberr.domain.model.holdsOnlyEmptyTextLines
import com.emberr.domain.model.markDeleted
import com.emberr.domain.model.withPropertyTagReplaced
import com.emberr.domain.model.withCustomPropertyRenamed
import com.emberr.domain.model.withCustomPropertyRemoved
import com.emberr.domain.model.valueAsText
import com.emberr.domain.model.searchableText
import com.emberr.domain.model.lastDate
import com.emberr.domain.reminders.PastEventMarking
import com.emberr.domain.reminders.PastEventMarks
import com.emberr.domain.sample.lastEditedAtForDisplay
import com.emberr.domain.search.LINKED_NOTE_BLOCK_JSON_MARKER
import com.emberr.domain.movie.WatchlistCleanup
import com.emberr.domain.search.latestParentByChildId
import com.emberr.domain.search.subNoteParentTitles
import com.emberr.domain.search.withSubNoteParents
import com.emberr.domain.selfhost.media.MediaReferenceScanner
import com.emberr.domain.util.search.containsForSearch
import com.emberr.domain.util.search.searchGlobPattern
import com.emberr.domain.util.sync.DailyDaysOpenInEditor
import com.emberr.domain.util.sync.SyncCoordinator
import com.emberr.domain.util.sync.SyncEventBus
import com.emberr.domain.util.sync.withSyncCoordinatorWaitingAtMost
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.time.Instant
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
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

private const val daysSearchedForNextRepeatDay = 366
private const val SQL_VARIABLES_PER_QUERY = 500
private val EMPTY_DAILY_NOTE_CLEANUP_MAX_WAIT = 5.seconds

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class NoteRepositoryImpl(
    private val activeSpaceStore: com.emberr.domain.space.ActiveSpaceStore,
    private val noteDao: NoteDao,
    private val folderDao: FolderDao,
    private val blockDao: BlockDao,
    private val noteIndexer: NoteIndexer,
    private val calendarTaskDao: CalendarTaskDao,
    private val calendarEventExceptionDao: CalendarEventExceptionDao,
    private val imageBlockDao: ImageBlockDao,
    private val documentBlockDao: DocumentBlockDao,
    private val bookmarkBlockDao: BookmarkBlockDao,
    private val categoryDao: CategoryDao,
    private val propertyTagDao: PropertyTagDao,
    private val customPropertyDao: CustomPropertyDao,
    private val selfHostDeletedNoteDao: SelfHostDeletedNoteDao,
    private val mediaReferenceDao: MediaReferenceDao,
    private val canvasDao: CanvasDao,
    private val movieBlockDao: MovieBlockDao,
    private val templatePlaceholderValuesProvider: TemplatePlaceholderValuesProvider = twelveHourTemplatePlaceholderValuesProvider
) : NoteRepository {

    private val jsonFormat = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun <T> inActiveSpace(scopedQuery: (String) -> Flow<T>): Flow<T> =
        activeSpaceStore.activeSpaceId.flatMapLatest { spaceId -> scopedQuery(spaceId) }

    private fun activeSpaceId(): String = activeSpaceStore.currentActiveSpaceId()

    private fun <T> inActiveSpaceAndAccount(scopedQuery: (List<String>) -> Flow<T>): Flow<T> =
        activeSpaceStore.activeSpaceId.flatMapLatest { spaceId -> scopedQuery(listOf(spaceId, ACCOUNT_SPACE_ID)) }

    private fun activeSpaceAndAccountIds(): List<String> = listOf(activeSpaceId(), ACCOUNT_SPACE_ID)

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

            val blocks = entities.mapNotNull { entity -> decodeBlockOrNull(entity.blockDataJson) }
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
        val decodedBlocks = mergedBlocks.mapNotNull { entity -> decodeBlockOrNull(entity.blockDataJson) }

        noteDao.insertOrUpdateMetadata(winner.copy(filePath = ""))
        blockDao.insertOrUpdateBlocks(mergedBlocks)
        syncImageBlocks(winner.noteId, decodedBlocks, TaskSource.DAILY, winner.createdAt)
        syncDocumentBlocks(winner.noteId, decodedBlocks, TaskSource.DAILY, winner.createdAt)
        syncBookmarkBlocks(winner.noteId, decodedBlocks, TaskSource.DAILY, winner.lastEditedAtForDisplay())
        syncMovieBlocks(winner.noteId, decodedBlocks)
        syncMediaReferences(winner.noteId, decodedBlocks)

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
        LINKED_NOTE_BLOCK_JSON_MARKER,
        WatchlistCleanup.WATCHLIST_NOTE_ID_FIELD
    )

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

    private fun subNotePointersIn(blocks: List<NoteBlockEntity>): List<SubNotePointer> =
        blocks.distinctBy { it.noteId to it.blockId }.mapNotNull { entity ->
            val block = decodeBlockOrNull(entity.blockDataJson)?.takeUnless { it.isDeleted }
            val group = when (block) {
                is CanvasBlock -> SubNoteGroup.SingleNote(block.canvasNoteId)
                is LinkedNoteBlock -> SubNoteGroup.SingleNote(block.linkedNoteId)
                is WatchlistBlock -> SubNoteGroup.SingleNote(block.watchlistNoteId)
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
        val blocks = blockDao.getAllBlocksForNoteIncludingDeleted(note.noteId).mapNotNull { decodeBlockOrNull(it.blockDataJson) }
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

        notesOnDate.map { it.spaceId }.distinct().filter { it != ACCOUNT_SPACE_ID }.forEach { oldSpaceId ->
            calendarTaskDao.deleteTasksByNoteId(oldSpaceId, dateString)
        }
        val mergedBlocks = blockDao.getAllBlocksForNoteIncludingDeleted(survivor.noteId)
            .mapNotNull { entity -> decodeBlockOrNull(entity.blockDataJson) }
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
                        generateDailyNoteSnippet(backupBlocks.mapNotNull { decodeBlockOrNull(it.blockDataJson) })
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
                                .mapNotNull { decodeBlockOrNull(it.blockDataJson) }
                                .filterNot { it.isDeleted }
                        )
                    } else {
                        localNote.snippet
                    }
                    localNote.copy(updatedAt = System.currentTimeMillis(), snippet = snippet).also { noteDao.insertOrUpdateMetadata(it) }
                }

                val savedBlocks = blockDao.getAllBlocksForNoteIncludingDeleted(savedNote.noteId)
                    .mapNotNull { entity -> decodeBlockOrNull(entity.blockDataJson) }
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
            calendarEventExceptionDao.getOverrideCategoryIdsUsedBy(deletedIds) +
            pinnedCheckboxCategoryIds).toSet()
    }

    private class RewrittenCategoryReferences(val rewroteAnything: Boolean, val dailyNoteDates: Set<String>)

    private suspend fun pointCategoryReferencesToSurvivor(removedId: String, survivorId: String): RewrittenCategoryReferences {
        val now = System.currentTimeMillis()
        val rewrittenNoteIds = LinkedHashSet<String>()
        val rewrittenDailyNoteDates = LinkedHashSet<String>()
        for (entity in blockDao.findBlocksContainingIncludingDeleted(removedId)) {
            val checkbox = decodeBlockOrNull(entity.blockDataJson) as? CheckboxBlock ?: continue
            if (checkbox.categoryId != removedId) continue
            val rewrittenCheckbox = checkbox.copy(categoryId = survivorId, updatedAt = now)
            blockDao.insertOrUpdateBlock(
                entity.copy(blockDataJson = jsonFormat.encodeToString(NoteBlockSerializer, rewrittenCheckbox), updatedAt = now)
            )
            rewrittenNoteIds.add(entity.noteId)
        }

        for (noteId in rewrittenNoteIds) {
            val metadata = noteDao.getNoteById(noteId) ?: continue
            val updatedMetadata = metadata.copy(updatedAt = now)
            noteDao.insertOrUpdateMetadata(updatedMetadata)
            val blocks = blockDao.getAllBlocksForNoteIncludingDeleted(noteId).mapNotNull { decodeBlockOrNull(it.blockDataJson) }
            refreshProjectionsForNote(updatedMetadata, blocks)
            noteContentCache.update { it - noteId }
            metadata.dateString?.takeIf { metadata.isDaily }?.let { dailyDateString ->
                dailyNoteCache.update { it - dailyCacheKey(metadata.spaceId, dailyDateString) }
                rewrittenDailyNoteDates.add(dailyDateString)
            }
        }

        val rewrittenExceptionCount = calendarEventExceptionDao.replaceOverrideCategoryId(removedId, survivorId, now)
        return RewrittenCategoryReferences(
            rewroteAnything = rewrittenNoteIds.isNotEmpty() || rewrittenExceptionCount > 0,
            dailyNoteDates = rewrittenDailyNoteDates
        )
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
            val blockDataJson by lazy { jsonFormat.encodeToString(NoteBlockSerializer, block) }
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
            blocksAlreadyStored = currentEntities.values.mapNotNull { decodeBlockOrNull(it.blockDataJson) },
            removedAt = now
        )
    }

    private fun savedPlacesOf(blocks: List<NoteBlock>, savedEntities: Map<String, NoteBlockEntity>): Map<String, BlockPlace> =
        blocks.mapNotNull { block ->
            val savedEntity = savedEntities[block.id] ?: return@mapNotNull null
            val savedIndentationLevel = if (savedEntity.updatedAt == block.updatedAt) {
                block.indentationLevel
            } else {
                decodeBlockOrNull(savedEntity.blockDataJson)?.indentationLevel ?: block.indentationLevel
            }
            block.id to BlockPlace(savedEntity.position, savedEntity.movedAt, savedIndentationLevel)
        }.toMap()

    private fun decodeBlockOrNull(blockDataJson: String): NoteBlock? =
        try {
            jsonFormat.decodeFromString(NoteBlockSerializer, blockDataJson)
        } catch (_: Exception) {
            null
        }

    // Flips isDeleted on a serialised block without a typed copy for every NoteBlock subtype.
// The "type" discriminator and all other fields are preserved, so decode still resolves the
// right subtype. Returns null on unparseable JSON - the load-side decode already drops those.
    private fun markJsonDeleted(blockJson: String, now: Long): String? =
        try {
            val obj = jsonFormat.parseToJsonElement(blockJson).jsonObject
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
                    noteId = dateString,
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

    override fun searchDailyNotes(query: String): Flow<List<NoteMetadataEntity>> =
        noteDao.searchDailyNotes(ACCOUNT_SPACE_ID, query)

    // The fast half of cross-note search: one indexed-ish LIKE over note_metadata only. No block
    // JSON is touched, so the sidebar can paint these hits while the content scan is still running.
    override suspend fun searchNoteTitlesAndSnippets(query: String): List<NoteSearchResult> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            val results = noteDao.searchNotesByTitleOrSnippet(activeSpaceAndAccountIds(), searchGlobPattern(query)).map { metadata ->
                NoteSearchResult(
                    note = metadata,
                    matchedText = metadata.snippet.ifBlank { metadata.title }
                )
            }
            resolveSubNoteParents(results)
        }

    // Cross-note search. Runs the two DAO queries added for this feature:
    // 1) a title/snippet LIKE match (cheap, covers most everyday searches), and
    // 2) a content LIKE match over the raw block JSON, which only tells us *which* notes
    //    matched - so for those we still have to decode blocks to find the actual matching
    //    text to show/highlight. That decode only happens for notes not already found by (1),
    //    keeping the expensive part proportional to result size, not corpus size.
    override suspend fun searchNotes(query: String): List<NoteSearchResult> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()

            val spaceIds = activeSpaceAndAccountIds()
            val metadataResults = searchNoteTitlesAndSnippets(query)
            val matchedIds = metadataResults.mapTo(mutableSetOf()) { it.note.noteId }

            val contentMatchIds = blockDao.findNoteIdsMatchingSearchPattern(spaceIds, searchGlobPattern(query))
                .filterNot { it in matchedIds }

            val contentMatches = if (contentMatchIds.isEmpty()) {
                emptyList()
            } else {
                noteDao.getSearchableNotesByIds(contentMatchIds).mapNotNull { metadata ->
                    val matchedText = findMatchingBlockText(metadata.noteId, query) ?: return@mapNotNull null
                    NoteSearchResult(note = metadata, matchedText = matchedText)
                }
            }

            val alreadyFoundIds = matchedIds + contentMatches.map { it.note.noteId }
            val canvasMatches = findCanvasTextMatches(spaceIds, query).filterNot { it.note.noteId in alreadyFoundIds }
            val alreadyFoundOrCanvasIds = alreadyFoundIds + canvasMatches.map { it.note.noteId }
            val databaseMatches = findDatabaseTitleMatches(spaceIds, query, contentMatchIds).filterNot { it.note.noteId in alreadyFoundOrCanvasIds }

            (metadataResults + resolveSubNoteParents(contentMatches + canvasMatches + databaseMatches))
                .distinctBy { it.note.noteId }
                .sortedByDescending { it.note.updatedAt }
        }

    private suspend fun resolveSubNoteParents(results: List<NoteSearchResult>): List<NoteSearchResult> {
        if (results.none { it.note.isSubNote }) return results
        val loadLiveParents: suspend (List<String>) -> List<NoteMetadataEntity> = { noteIds ->
            noteDao.getNotesByIds(noteIds).filter { it.trashedAt == null }
        }
        val parentsByDatabaseId = parentsOf(DatabaseRowCleanup.DATABASE_BLOCK_JSON_MARKER, loadLiveParents) { it.shownDatabaseIdOrNull() }
        val parentsByLinkedNoteId = parentsOf(LINKED_NOTE_BLOCK_JSON_MARKER, loadLiveParents) { (it as? LinkedNoteBlock)?.linkedNoteId }
        val parentsByWatchlistId = parentsOf(WatchlistCleanup.WATCHLIST_NOTE_ID_FIELD, loadLiveParents) { (it as? WatchlistBlock)?.watchlistNoteId }
        return results
            .withSubNoteParents(parentsByDatabaseId, parentsByLinkedNoteId)
            .map { result -> parentsByWatchlistId[result.note.noteId]?.let { parent -> result.copy(note = parent, parentTitle = null) } ?: result }
            .distinctBy { it.note.noteId }
    }

    override suspend fun parentTitlesOfSubNotes(notes: List<NoteMetadataEntity>): Map<String, String> =
        withContext(Dispatchers.IO) {
            if (notes.none { it.isSubNote }) return@withContext emptyMap()
            val loadAnyParents: suspend (List<String>) -> List<NoteMetadataEntity> = { noteIds ->
                noteDao.getNotesByIdsIncludingTemplates(noteIds)
            }
            val parentsByDatabaseId = parentsOf(DatabaseRowCleanup.DATABASE_BLOCK_JSON_MARKER, loadAnyParents) { it.shownDatabaseIdOrNull() }
            val parentsByLinkedOrWatchlistNoteId = parentsOf(LINKED_NOTE_BLOCK_JSON_MARKER, loadAnyParents) { (it as? LinkedNoteBlock)?.linkedNoteId } +
                parentsOf(WatchlistCleanup.WATCHLIST_NOTE_ID_FIELD, loadAnyParents) { (it as? WatchlistBlock)?.watchlistNoteId }
            notes.subNoteParentTitles(parentsByDatabaseId, parentsByLinkedOrWatchlistNoteId)
        }

    private fun NoteBlock.shownDatabaseIdOrNull(): String? = (this as? DatabaseBlock)?.takeUnless { it.holdsSharedSettings }?.databaseId

    private suspend fun parentsOf(
        blockJsonMarker: String,
        loadParents: suspend (List<String>) -> List<NoteMetadataEntity>,
        childIdOf: (NoteBlock) -> String?
    ): Map<String, NoteMetadataEntity> {
        val parentNoteIdByChildId = blockDao.findBlocksContainingIncludingDeleted(blockJsonMarker)
            .filter { !it.isDeleted }
            .mapNotNull { entity ->
                val childId = decodeBlockOrNull(entity.blockDataJson)?.let(childIdOf) ?: return@mapNotNull null
                childId to entity.noteId
            }
        if (parentNoteIdByChildId.isEmpty()) return emptyMap()
        val parentsByNoteId = loadParents(parentNoteIdByChildId.map { it.second }.distinct()).associateBy { it.noteId }
        return parentNoteIdByChildId
            .mapNotNull { (childId, parentNoteId) -> parentsByNoteId[parentNoteId]?.let { parent -> childId to parent } }
            .latestParentByChildId()
    }

    private suspend fun findCanvasTextMatches(spaceIds: List<String>, query: String): List<NoteSearchResult> {
        val resultsByNoteId = LinkedHashMap<String, NoteSearchResult>()
        val pattern = searchGlobPattern(query)
        for (canvasNoteId in canvasDao.findCanvasNoteIdsWithTextMatching(spaceIds, pattern)) {
            val matchedText = canvasDao.findFirstNodeTextMatching(canvasNoteId, pattern) ?: continue
            val canvasMetadata = noteDao.getNoteById(canvasNoteId) ?: continue
            val resultNoteIds = if (canvasMetadata.isSubNote) notesContainingCanvas(canvasNoteId) else listOf(canvasNoteId)
            if (resultNoteIds.isEmpty()) continue
            noteDao.getSearchableNotesByIds(resultNoteIds)
                .filter { it.spaceId in spaceIds }
                .forEach { note -> resultsByNoteId.putIfAbsent(note.noteId, NoteSearchResult(note = note, matchedText = matchedText)) }
        }
        return resultsByNoteId.values.toList()
    }

    private suspend fun findDatabaseTitleMatches(spaceIds: List<String>, query: String, contentMatchIds: List<String>): List<NoteSearchResult> {
        val resultsByNoteId = LinkedHashMap<String, NoteSearchResult>()
        for (databaseNote in noteDao.getNotesByIdsIncludingTemplates(contentMatchIds).filter { it.kind == NoteKind.DATABASE }) {
            val settings = blockDao.findMatchingBlocksForNote(databaseNote.noteId, searchGlobPattern(query))
                .firstNotNullOfOrNull { entity -> (decodeBlockOrNull(entity.blockDataJson) as? DatabaseBlock)?.takeIf { it.holdsSharedSettings } }
                ?: continue
            if (!settings.title.containsForSearch(query)) continue
            noteDao.getSearchableNotesByIds(notesShowingDatabase(settings.databaseId))
                .filter { it.spaceId in spaceIds }
                .forEach { note -> resultsByNoteId.putIfAbsent(note.noteId, NoteSearchResult(note = note, matchedText = settings.title)) }
        }
        return resultsByNoteId.values.toList()
    }

    private suspend fun notesShowingDatabase(databaseId: String): List<String> =
        blockDao.findBlocksContainingIncludingDeleted("\"databaseId\":\"$databaseId\"")
            .filter { entity ->
                if (entity.isDeleted) return@filter false
                val view = decodeBlockOrNull(entity.blockDataJson) as? DatabaseBlock ?: return@filter false
                view.databaseId == databaseId && !view.holdsSharedSettings && !view.isDeleted
            }
            .map { it.noteId }
            .distinct()

    private suspend fun notesContainingCanvas(canvasNoteId: String): List<String> =
        blockDao.findBlocksContainingIncludingDeleted(canvasNoteId)
            .filter { !it.isDeleted && it.noteId != canvasNoteId }
            .map { it.noteId }
            .distinct()

    // Returns the flattened text of the first live block whose text contains the query
    // (case-insensitive). SQLite has already narrowed this to blocks whose raw JSON holds the
    // query, so only a handful of rows ever reach the decoder.
    private suspend fun findMatchingBlockText(noteId: String, query: String): String? {
        val entities = blockDao.findMatchingBlocksForNote(noteId, searchGlobPattern(query))
        for (entity in entities) {
            val block = decodeBlockOrNull(entity.blockDataJson) ?: continue
            if (block.isDeleted) continue
            val text = flattenBlockText(block) ?: continue
            if (text.containsForSearch(query)) return text
        }
        return null
    }

    // Reduces any block type down to its searchable plain text, mirroring the
    // per-block-type switch already used for the (unused) filter in HomeViewModel.notes.
    private fun flattenBlockText(block: NoteBlock): String? = when (block) {
        is TextBlock -> block.text
        is HeadingBlock -> block.text
        is CheckboxBlock -> block.text
        is BulletedListBlock -> block.text
        is NumberedListBlock -> block.text
        is ToggleBlock -> block.text
        is CalloutBlock -> block.text
        is CodeBlock -> block.code
        is BookmarkBlock -> block.title?.takeIf { it.isNotBlank() } ?: block.url
        is DocumentBlock -> block.fileName
        is PropertyBlock -> block.valueAsText()
        is DatabaseBlock -> block.title
        is MovieBlock -> block.details?.title
        is WatchlistBlock -> block.title
        is CredentialsBlock -> block.searchableText()
        else -> null
    }.let { text -> text?.takeIf { it.isNotBlank() } }

    override fun getAllNotes(): Flow<List<NoteMetadataEntity>> = inActiveSpace { noteDao.getAllNotes(it) }

    override suspend fun getAllNotesAcrossSpaces(): List<NoteMetadataEntity> =
        withContext(Dispatchers.IO) { noteDao.getAllNotesAcrossSpaces() }

    override fun getNotesInFolder(folderId: String): Flow<List<NoteMetadataEntity>> = noteDao.getNotesInFolder(folderId)

    override fun getNoteCountsByFolder(): Flow<Map<String, Int>> =
        inActiveSpace { spaceId ->
            noteDao.getNoteCountsByFolder(spaceId).map { rows -> rows.associate { it.folderId to it.noteCount } }
        }

    override fun getFavoriteNotes(): Flow<List<NoteMetadataEntity>> = inActiveSpace { noteDao.getFavoriteNotes(it) }

    override fun getTrashedNotes(): Flow<List<NoteMetadataEntity>> = inActiveSpaceAndAccount { noteDao.getTrashedNotes(it) }

    override suspend fun getNoteContent(noteId: String): NoteContent? =
        withContext(Dispatchers.IO) {
            // Return from cache if available — same reasoning as getDailyNote.
            noteContentCache.value[noteId]?.let { return@withContext it }

            val entities = blockDao.getAllBlocksForNoteIncludingDeleted(noteId)
            if (entities.isEmpty()) return@withContext null

            val blocks = entities.mapNotNull { entity -> decodeBlockOrNull(entity.blockDataJson) }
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
                        noteId = dateString,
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

    private suspend fun rewriteWatchStateInNote(noteId: String, titleKey: String, state: WatchState) {
        val metadata = noteDao.getNoteById(noteId) ?: return
        val dailyDateString = metadata.dateString?.takeIf { metadata.isDaily }
        val blocks = (if (dailyDateString != null) getDailyNote(dailyDateString) else getNoteContent(noteId))
            ?.blocks ?: return
        val now = System.currentTimeMillis()
        val updatedBlocks = blocks.map { block ->
            if (block is MovieBlock && !block.isDeleted && block.titleKey() == titleKey && block.watchStateChangedAt < state.changedAt) {
                block.withWatchState(state, now)
            } else {
                block
            }
        }
        if (updatedBlocks == blocks) return
        val updatedContent = NoteContent(blocks = updatedBlocks)
        if (dailyDateString != null) {
            saveDailyNote(dailyDateString, updatedContent)
        } else {
            saveNote(metadata, updatedContent)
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

    private suspend fun saveNoteResolvingSpace(
        metadata: NoteMetadataEntity,
        content: NoteContent,
        stampUpdatedAt: Boolean,
        requestedSpaceId: String?,
        placesFromSync: Map<String, BlockPlace>? = null
    ) =
        withContext(Dispatchers.IO) {

            val existingMetadata = noteDao.getNoteById(metadata.noteId)
            val resolvedSpaceId = existingMetadata?.spaceId ?: requestedSpaceId ?: activeSpaceId()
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

    private suspend fun permanentlyDeleteNote(noteId: String, deletedAt: Long) {
        withContext(Dispatchers.IO) {
            // Captured before the row is gone - without this, another device that hasn't seen the
            // deletion yet has no way to tell "permanently deleted" apart from "never existed here",
            // so its own next manifest upload would silently resurrect the note everywhere.
            val metadata = noteDao.getNoteById(noteId)
            val previousTombstone = selfHostDeletedNoteDao.getTombstoneByNoteId(noteId)
            val blocksOfNote = blockDao.getAllBlocksForNoteIncludingDeleted(noteId)
                .mapNotNull { decodeBlockOrNull(it.blockDataJson) }
            if (metadata?.kind != NoteKind.DATABASE) parkViewsOfDatabasesNoOtherNoteShows(noteId, blocksOfNote)
            parkCanvasBlocksNoOtherNoteShows(noteId, blocksOfNote)
            parkWatchlistBlocksNoOtherNoteShows(noteId, blocksOfNote)
            hardDeleteLocalNote(noteId)
            selfHostDeletedNoteDao.upsertTombstone(
                SelfHostDeletedNoteEntity(
                    noteId = noteId,
                    isDaily = metadata?.isDaily ?: previousTombstone?.isDaily ?: false,
                    dateString = metadata?.dateString ?: previousTombstone?.dateString,
                    deletedAt = deletedAt,
                    spaceId = metadata?.spaceId ?: previousTombstone?.spaceId ?: activeSpaceId()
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
            .mapNotNull { decodeBlockOrNull(it.blockDataJson) as? DatabaseBlock }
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
            .mapNotNull { decodeBlockOrNull(it.blockDataJson) as? CanvasBlock }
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

    private suspend fun parkWatchlistBlocksNoOtherNoteShows(noteId: String, blocksOfNote: List<NoteBlock>) {
        val watchlistBlocks = blocksOfNote.filterIsInstance<WatchlistBlock>().filter { it.watchlistNoteId != noteId }
        if (watchlistBlocks.isEmpty()) return
        val watchlistBlocksInOtherNotes = blockDao.findBlocksContainingIncludingDeleted(WatchlistCleanup.WATCHLIST_NOTE_ID_FIELD)
            .filter { it.noteId != noteId }
            .mapNotNull { decodeBlockOrNull(it.blockDataJson) as? WatchlistBlock }
        val watchlistIdsNoOtherNoteShows = WatchlistCleanup.watchlistsNoLiveBlockUses(watchlistBlocks.mapTo(HashSet()) { it.watchlistNoteId }, watchlistBlocksInOtherNotes)
        val now = System.currentTimeMillis()
        watchlistBlocks.filter { it.watchlistNoteId in watchlistIdsNoOtherNoteShows }.forEach { watchlistBlock -> parkWatchlistBlock(watchlistBlock, now) }
    }

    private suspend fun parkWatchlistBlock(watchlistBlock: WatchlistBlock, now: Long) {
        SyncCoordinator.mutex.withLock {
            val watchlistNote = noteDao.getNoteById(watchlistBlock.watchlistNoteId)?.takeIf { it.isSubNote } ?: return@withLock
            val blocks = getNoteContent(watchlistNote.noteId)?.blocks.orEmpty()
            val parkedBlock = watchlistBlock.copy(isDeleted = true, updatedAt = if (watchlistBlock.isDeleted) watchlistBlock.updatedAt else now)
            saveNote(watchlistNote, NoteContent(blocks = blocks.filterNot { it.id == parkedBlock.id } + parkedBlock))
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
        val taskNoteKey = if (metadata.isDaily) metadata.dateString ?: return else metadata.noteId

        calendarTaskDao.getTasksForNote(metadata.spaceId, taskNoteKey).forEach { task ->
            calendarEventExceptionDao.deleteExceptionsForBlock(task.blockId)
        }
        calendarTaskDao.deleteTasksByNoteId(metadata.spaceId, taskNoteKey)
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

    override fun getAllFolders(): Flow<List<FolderEntity>> = inActiveSpace { folderDao.getAllFolders(it) }

    override suspend fun getAllFoldersAcrossSpaces(): List<FolderEntity> = folderDao.getAllFoldersAcrossSpaces().first()

    override suspend fun getFoldersModifiedSince(timestamp: Long): List<FolderEntity> =
        folderDao.getFoldersModifiedSince(timestamp)

    override suspend fun insertFolder(folder: FolderEntity, stampUpdatedAt: Boolean) =
        insertFolderResolvingSpace(folder, null, stampUpdatedAt)

    override suspend fun insertFolderInSpace(spaceId: String, folder: FolderEntity) =
        insertFolderResolvingSpace(folder, spaceId, stampUpdatedAt = true)

    private suspend fun insertFolderResolvingSpace(folder: FolderEntity, requestedSpaceId: String?, stampUpdatedAt: Boolean) =
        withContext(Dispatchers.IO) {
            val resolvedSpaceId =
                folderDao.getFolderById(folder.folderId)?.spaceId ?: requestedSpaceId ?: activeSpaceId()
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

    override suspend fun countEventsInCategory(categoryId: String?): Int =
        withContext(Dispatchers.IO) { eventsInCategory(categoryId).size }

    override suspend fun deleteCategoryAndEvents(categoryId: String): List<String> =
        withContext(Dispatchers.IO) {
            val deletedBlockIds = clearEventsInCategory(categoryId)
            deleteCategory(categoryId)
            deletedBlockIds
        }

    override suspend fun clearEventsInCategory(categoryId: String?): List<String> =
        withContext(Dispatchers.IO) { deleteEventTasks { eventsInCategory(categoryId) } }

    override suspend fun deleteEventBlocks(blockIds: Set<String>): List<String> =
        withContext(Dispatchers.IO) {
            if (blockIds.isEmpty()) return@withContext emptyList()
            deleteEventTasks { calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpaces().filter { task -> task.blockId in blockIds } }
        }

    private suspend fun deleteEventTasks(findEventsToDelete: suspend () -> List<CalendarTaskEntity>): List<String> {
        waitUntilDailyNotesAreInAccount()
        return SyncCoordinator.mutex.withLock {
            val events = findEventsToDelete()
            changeEventBlocksInTheirNotes(events) { block -> block.markDeleted() }
            events.forEach { event -> calendarEventExceptionDao.deleteExceptionsForBlock(event.blockId) }
            events.map { it.blockId }
        }
    }

    private suspend fun changeEventBlocksInTheirNotes(events: List<CalendarTaskEntity>, change: (NoteBlock) -> NoteBlock) {
        events.groupBy { it.sourceType to it.noteId }.values.forEach { eventsInOneNote ->
            val owner = eventsInOneNote.first()
            val blockIdsToChange = eventsInOneNote.map { it.blockId }.toSet()
            saveOwnerBlocks(owner, loadOwnerBlocks(owner).map { block -> if (block.id in blockIdsToChange) change(block) else block })
            SyncEventBus.emitSyncCompleted(owner.noteId)
        }
    }

    private suspend fun eventsInCategory(categoryId: String?): List<CalendarTaskEntity> {
        val events = calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpaces().filter { task -> task.reminderTimestamp != null }
        if (categoryId != null) return events.filter { task -> task.categoryId == categoryId }
        val existingCategoryIds = categoryDao.getAllCategoriesOnce(ACCOUNT_SPACE_ID).map { it.categoryId }.toSet()
        return events.filter { task -> task.categoryId == null || task.categoryId !in existingCategoryIds }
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

    override fun getPropertyTags(propertyKey: String): Flow<List<PropertyTagEntity>> =
        inActiveSpace { propertyTagDao.getAllTags(it) }
            .map { tags -> tags.filter { it.propertyKey == propertyKey } }

    override fun getAllPropertyTags(): Flow<List<PropertyTagEntity>> = inActiveSpace { propertyTagDao.getAllTags(it) }

    override suspend fun createPropertyTag(propertyKey: String, name: String) =
        withContext(Dispatchers.IO) {
            propertyTagDao.insertOrUpdateTag(newPropertyTagAtTheEnd(propertyKey, name, System.currentTimeMillis()))
            AutoSyncTrigger.requestSync()
        }

    override suspend fun createPropertyTagsInSpace(spaceId: String, propertyKey: String, names: List<String>): List<PropertyTagEntity> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val savedTags = propertyTagDao.getAllTagsOnce(spaceId).filter { it.propertyKey == propertyKey }
            val newNames = names
                .filter { name -> savedTags.none { it.name.equals(name, ignoreCase = true) } }
                .distinctBy { it.lowercase() }
            if (newNames.isEmpty()) return@withContext emptyList()

            val firstSortOrder = (savedTags.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val newTags = newNames.mapIndexed { position, name ->
                PropertyTagEntity(
                    tagId = UUID.randomUUID().toString(),
                    propertyKey = propertyKey,
                    name = name,
                    createdAt = now,
                    updatedAt = now,
                    spaceId = spaceId,
                    sortOrder = firstSortOrder + position
                )
            }
            newTags.forEach { tag -> propertyTagDao.insertOrUpdateTag(tag) }
            AutoSyncTrigger.requestSync()
            newTags
        }

    override suspend fun reorderPropertyTags(propertyKey: String, orderedNames: List<String>) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val savedTags = propertyTagDao.getAllTagsOnce(activeSpaceId()).filter { it.propertyKey == propertyKey }
            orderedNames.forEachIndexed { position, name ->
                val matchingTags = savedTags.filter { it.name.equals(name, ignoreCase = true) }
                if (matchingTags.isEmpty()) {
                    propertyTagDao.insertOrUpdateTag(newPropertyTagAtTheEnd(propertyKey, name, now).copy(sortOrder = position))
                }
                matchingTags.filter { it.sortOrder != position }.forEach { tag ->
                    propertyTagDao.insertOrUpdateTag(tag.copy(sortOrder = position, updatedAt = now))
                }
            }
            AutoSyncTrigger.requestSync()
        }

    override suspend fun setPropertyTagColor(propertyKey: String, name: String, colorName: String?) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val matchingTags = liveTagsNamed(propertyKey, name)
            if (matchingTags.isEmpty()) {
                propertyTagDao.insertOrUpdateTag(newPropertyTagAtTheEnd(propertyKey, name, now).copy(colorName = colorName))
            }
            matchingTags.filter { it.colorName != colorName }.forEach { tag ->
                propertyTagDao.insertOrUpdateTag(tag.copy(colorName = colorName, updatedAt = now))
            }
            AutoSyncTrigger.requestSync()
        }

    private suspend fun newPropertyTagAtTheEnd(propertyKey: String, name: String, now: Long): PropertyTagEntity {
        val lastSortOrder = propertyTagDao.getAllTagsOnce(activeSpaceId())
            .filter { it.propertyKey == propertyKey }
            .maxOfOrNull { it.sortOrder }
        return PropertyTagEntity(
            tagId = UUID.randomUUID().toString(),
            propertyKey = propertyKey,
            name = name,
            createdAt = now,
            updatedAt = now,
            spaceId = activeSpaceId(),
            sortOrder = (lastSortOrder ?: -1) + 1
        )
    }

    override suspend fun renamePropertyTag(propertyKey: String, oldName: String, newName: String) =
        withContext(Dispatchers.IO) {
            val rewrittenNotes = SyncCoordinator.mutex.withLock {
                val now = System.currentTimeMillis()
                val matchingTags = liveTagsNamed(propertyKey, oldName)
                if (matchingTags.isEmpty()) {
                    propertyTagDao.insertOrUpdateTag(newPropertyTagAtTheEnd(propertyKey, newName, now))
                } else {
                    matchingTags.forEach { propertyTagDao.insertOrUpdateTag(it.copy(name = newName, updatedAt = now)) }
                }
                rewritePropertyBlocksInNotes { block, rewriteTime ->
                    block.withPropertyTagReplaced(propertyKey, oldName, newName, rewriteTime)
                }
            }
            AutoSyncTrigger.requestSync()
            reindexNotes(rewrittenNotes)
        }

    override suspend fun deletePropertyTag(propertyKey: String, name: String) =
        withContext(Dispatchers.IO) {
            val rewrittenNotes = SyncCoordinator.mutex.withLock {
                val now = System.currentTimeMillis()
                liveTagsNamed(propertyKey, name).forEach {
                    propertyTagDao.insertOrUpdateTag(it.copy(isDeleted = true, updatedAt = now))
                }
                rewritePropertyBlocksInNotes { block, rewriteTime ->
                    block.withPropertyTagReplaced(propertyKey, name, null, rewriteTime)
                }
            }
            AutoSyncTrigger.requestSync()
            reindexNotes(rewrittenNotes)
        }

    private suspend fun liveTagsNamed(propertyKey: String, name: String): List<PropertyTagEntity> =
        propertyTagDao.getAllTagsOnce(activeSpaceId())
            .filter { it.propertyKey == propertyKey && it.name.equals(name, ignoreCase = true) }

    private suspend fun rewritePropertyBlocksInNotes(
        rewrite: (NoteBlock, Long) -> NoteBlock
    ): List<Pair<NoteMetadataEntity, NoteContent>> {
        val rewrittenNotes = mutableListOf<Pair<NoteMetadataEntity, NoteContent>>()
        val noteIds = (
            blockDao.findNoteIdsMatchingContent(activeSpaceAndAccountIds(), "\"type\":\"property\"") +
                blockDao.findNoteIdsMatchingContent(activeSpaceAndAccountIds(), "\"type\":\"database\"")
            ).distinct()
        for (noteId in noteIds) {
            val metadata = noteDao.getNoteById(noteId) ?: continue
            val dailyDateString = metadata.dateString?.takeIf { metadata.isDaily }
            val blocks = (if (dailyDateString != null) getDailyNote(dailyDateString) else getNoteContent(noteId))
                ?.blocks ?: continue
            val now = System.currentTimeMillis()
            val updatedBlocks = blocks.map { rewrite(it, now) }
            if (updatedBlocks == blocks) continue
            val updatedContent = NoteContent(blocks = updatedBlocks)
            if (dailyDateString != null) {
                saveDailyNote(dailyDateString, updatedContent)
            } else {
                saveNote(metadata, updatedContent)
            }
            rewrittenNotes.add(metadata to updatedContent)
        }
        return rewrittenNotes
    }

    private suspend fun reindexNotes(notes: List<Pair<NoteMetadataEntity, NoteContent>>) {
        notes.forEach { (metadata, content) -> indexNote(metadata, content) }
    }

    override suspend fun getPropertyTagsModifiedSince(timestamp: Long): List<PropertyTagEntity> =
        propertyTagDao.getTagsModifiedSince(timestamp)

    override suspend fun applyRemotePropertyTag(tag: PropertyTagEntity) =
        withContext(Dispatchers.IO) {
            val local = propertyTagDao.getTagById(tag.tagId)
            if (local == null || tag.updatedAt > local.updatedAt) {
                propertyTagDao.insertOrUpdateTag(tag)
            }
        }

    override fun getCustomProperties(): Flow<List<CustomPropertyEntity>> =
        inActiveSpace { customPropertyDao.getAllProperties(it) }

    override suspend fun createCustomProperty(name: String, valueType: PropertyValueType): CustomPropertyEntity =
        createCustomPropertyInSpace(activeSpaceId(), name, valueType)

    override suspend fun findCustomPropertyInSpace(spaceId: String, name: String): CustomPropertyEntity? =
        withContext(Dispatchers.IO) {
            customPropertyDao.getAllProperties(spaceId).first().firstOrNull { it.name.equals(name, ignoreCase = true) }
        }

    override suspend fun createCustomPropertyInSpace(
        spaceId: String,
        name: String,
        valueType: PropertyValueType
    ): CustomPropertyEntity =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val newProperty = CustomPropertyEntity(
                propertyId = UUID.randomUUID().toString(),
                name = name,
                valueType = valueType,
                createdAt = now,
                updatedAt = now,
                spaceId = spaceId
            )
            customPropertyDao.insertOrUpdateProperty(newProperty)
            AutoSyncTrigger.requestSync()
            newProperty
        }

    override suspend fun renameCustomProperty(propertyId: String, newName: String) =
        withContext(Dispatchers.IO) {
            val rewrittenNotes = SyncCoordinator.mutex.withLock {
                val existing = customPropertyDao.getPropertyById(propertyId) ?: return@withLock emptyList()
                customPropertyDao.insertOrUpdateProperty(
                    existing.copy(name = newName, updatedAt = System.currentTimeMillis())
                )
                rewritePropertyBlocksInNotes { block, rewriteTime ->
                    block.withCustomPropertyRenamed(propertyId, newName, rewriteTime)
                }
            }
            AutoSyncTrigger.requestSync()
            reindexNotes(rewrittenNotes)
        }

    override suspend fun deleteCustomProperty(propertyId: String) =
        withContext(Dispatchers.IO) {
            val rewrittenNotes = SyncCoordinator.mutex.withLock {
                val now = System.currentTimeMillis()
                val existing = customPropertyDao.getPropertyById(propertyId)
                if (existing != null) {
                    customPropertyDao.insertOrUpdateProperty(existing.copy(isDeleted = true, updatedAt = now))
                }
                propertyTagDao.getAllTagsOnce(activeSpaceId())
                    .filter { it.propertyKey == propertyId }
                    .forEach { propertyTagDao.insertOrUpdateTag(it.copy(isDeleted = true, updatedAt = now)) }
                rewritePropertyBlocksInNotes { block, rewriteTime ->
                    block.withCustomPropertyRemoved(propertyId, rewriteTime)
                }
            }
            AutoSyncTrigger.requestSync()
            reindexNotes(rewrittenNotes)
        }

    override suspend fun deleteCustomPropertiesAndTags(propertyIds: List<String>, tagIds: List<String>) =
        withContext(Dispatchers.IO) {
            if (propertyIds.isEmpty() && tagIds.isEmpty()) return@withContext
            val now = System.currentTimeMillis()
            propertyIds.forEach { propertyId ->
                customPropertyDao.getPropertyById(propertyId)?.let { property ->
                    customPropertyDao.insertOrUpdateProperty(property.copy(isDeleted = true, updatedAt = now))
                }
            }
            tagIds.forEach { tagId ->
                propertyTagDao.getTagById(tagId)?.let { tag ->
                    propertyTagDao.insertOrUpdateTag(tag.copy(isDeleted = true, updatedAt = now))
                }
            }
            AutoSyncTrigger.requestSync()
        }

    override suspend fun getCustomPropertiesModifiedSince(timestamp: Long): List<CustomPropertyEntity> =
        customPropertyDao.getPropertiesModifiedSince(timestamp)

    override suspend fun applyRemoteCustomProperty(property: CustomPropertyEntity) =
        withContext(Dispatchers.IO) {
            val local = customPropertyDao.getPropertyById(property.propertyId)
            if (local == null || property.updatedAt > local.updatedAt) {
                customPropertyDao.insertOrUpdateProperty(property)
            }
        }

    override fun observeDatabaseRows(databaseId: String): Flow<List<DatabaseRow>> =
        combine(
            noteDao.observeRowNotesInTable(databaseId),
            blockDao.observeLivePropertyBlocksOfRowsInTable(databaseId),
            noteDao.observePeople(ACCOUNT_SPACE_ID)
        ) { rowNotes, propertyBlockEntities, people ->
            val personNamesById = people.personNamesById()
            val blocksByRowNoteId = propertyBlockEntities.groupBy(
                keySelector = { it.noteId },
                valueTransform = { decodeBlockOrNull(it.blockDataJson) }
            )
            rowNotes.map { rowNote ->
                buildDatabaseRow(
                    noteId = rowNote.noteId,
                    title = rowNote.title,
                    createdAt = rowNote.createdAt,
                    blocks = blocksByRowNoteId[rowNote.noteId].orEmpty().filterNotNull(),
                    icon = rowNote.icon,
                    coverImagePath = rowNote.coverImagePath,
                    personNamesById = personNamesById
                )
            }
        }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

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

    override suspend fun trashDatabaseRow(rowNoteId: String): DatabaseRowChange.RowPresence? =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val rowNote = noteDao.getNoteById(rowNoteId) ?: return@withLock null
                if (rowNote.trashedAt != null) return@withLock null

                saveRowNoteKeepingItsBlocks(rowNote.copy(trashedAt = System.currentTimeMillis()))
                DatabaseRowChange.RowPresence(rowNoteId, wasInTable = true, isInTable = false)
            }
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

    override suspend fun deleteSavedTagsOf(propertyKey: String) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            propertyTagDao.getAllTagsOnce(activeSpaceId())
                .filter { it.propertyKey == propertyKey }
                .forEach { propertyTagDao.insertOrUpdateTag(it.copy(isDeleted = true, updatedAt = now)) }
            AutoSyncTrigger.requestSync()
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
                    (decodeBlockOrNull(entity.blockDataJson) as? DatabaseBlock)?.takeIf { it.holdsSharedSettings && it.databaseId == databaseId }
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
            SyncCoordinator.mutex.withLock {
                val note = noteDao.getNoteById(databaseNoteId(databaseId)) ?: return@withLock false
                val blocks = getNoteContent(note.noteId)?.blocks.orEmpty()
                val settings = blocks.firstOrNull { it.id == databaseSettingsBlockId(databaseId) } as? DatabaseBlock ?: return@withLock false
                val changedSettings = change(settings) ?: return@withLock false
                if (changedSettings == settings) return@withLock false

                val renamedNote = if (note.title == changedSettings.title) note else {
                    note.copy(title = changedSettings.title, titleUpdatedAt = System.currentTimeMillis())
                }
                saveNote(renamedNote, NoteContent(blocks = blocks.map { if (it.id == settings.id) changedSettings else it }))
                true
            }
        }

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
                    .mapNotNull { (decodeBlockOrNull(it.blockDataJson) as? DatabaseBlock)?.takeUnless { block -> block.holdsSharedSettings }?.databaseId }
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
                        val databaseBlock = decodeBlockOrNull(entity.blockDataJson) as? DatabaseBlock ?: return@mapNotNull null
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
            val databaseBlocksWithNoteIds = blockDao.findBlocksContainingIncludingDeleted(DatabaseRowCleanup.DATABASE_BLOCK_JSON_MARKER)
                .filter { !it.isDeleted }
                .mapNotNull { entity ->
                    val databaseBlock = decodeBlockOrNull(entity.blockDataJson) as? DatabaseBlock ?: return@mapNotNull null
                    if (databaseBlock.isDeleted) return@mapNotNull null
                    entity.noteId to databaseBlock
                }
            val titlesByDatabaseId = databaseBlocksWithNoteIds
                .filter { (_, databaseBlock) -> databaseBlock.holdsSharedSettings }
                .associate { (_, settings) -> settings.databaseId to settings.title }
            val views = databaseBlocksWithNoteIds.filterNot { (_, databaseBlock) -> databaseBlock.holdsSharedSettings }
            if (views.isEmpty()) return@withContext emptyList()
            val spaceIds = activeSpaceAndAccountIds()
            val notesById = noteDao.getNotesByIds(views.map { (noteId, _) -> noteId }.distinct())
                .filter { it.trashedAt == null && it.spaceId in spaceIds }
                .associateBy { it.noteId }
            views
                .mapNotNull { (noteId, view) -> notesById[noteId]?.let { note -> note to view } }
                .sortedByDescending { (note, _) -> note.updatedAt }
                .map { (note, view) -> LinkableDatabase(view.databaseId, titlesByDatabaseId[view.databaseId] ?: view.title, note.title) }
                .distinctBy { it.databaseId }
        }

    private suspend fun saveRowNoteKeepingItsBlocks(rowNote: NoteMetadataEntity) {
        saveNote(rowNote, getNoteContent(rowNote.noteId) ?: NoteContent(blocks = emptyList()))
    }

    override fun getAllTemplates(): Flow<List<NoteMetadataEntity>> = inActiveSpace { noteDao.getAllTemplates(it) }

    override fun getAllDatabaseTemplates(): Flow<List<NoteMetadataEntity>> = inActiveSpace { noteDao.getAllDatabaseTemplates(it) }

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
            noteDao.getSearchableNotesByIds(notesShowingDatabase(databaseId)).forEach { note ->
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
                val databaseBlock = decodeBlockOrNull(entity.blockDataJson) as? DatabaseBlock ?: return@mapNotNull null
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
                    notesContainingCanvas(noteId).firstNotNullOfOrNull { ownerId ->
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

    // Rebuilds the CalendarTaskEntity projection table for a given note on every save.
    // TasksScreen and the calendar strip both read from this table, so they always
    // reflect the latest checkbox state without scanning raw block JSON.
    private suspend fun syncCalendarTasks(
        spaceId: String,
        noteId: String,
        blocks: List<NoteBlock>,
        sourceType: TaskSource,
        dailyDateString: String? = null
    ) {
        calendarTaskDao.deleteTasksByNoteId(spaceId, noteId)
        val allCheckboxes = extractActiveCheckboxes(blocks)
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
                personNoteIds = block.personNoteIds.toPersonNoteIdsColumn()
            )
        }

        if (tasksToInsert.isNotEmpty()) {
            calendarTaskDao.upsertTasks(tasksToInsert)
        }
    }

    // Recurring rows in calendar_tasks store only their anchor occurrence - this expands them
    // into one synthetic row per occurrence date that falls in [rangeStart, rangeEnd], applying
    // any per-occurrence exception (cancellation, completion, or field override) on top. Both
    // Calendar and the Daily screen's virtual-occurrence materialization read through this.
    private fun expandOccurrences(
        tasks: List<CalendarTaskEntity>,
        exceptions: List<CalendarEventExceptionEntity>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate
    ): List<CalendarTaskEntity> {
        val range = rangeStart..rangeEnd
        val exceptionsByKey = exceptions.associateBy { it.blockId to it.occurrenceDate }
        val exceptionsByBlock = exceptions.groupBy { it.blockId }
        val exceptionsWithOverriddenTimeByBlock = exceptions
            .filter { it.overrideTimestamp != null && !it.isCancelled }
            .groupBy { it.blockId }
        val result = mutableListOf<CalendarTaskEntity>()

        for (task in tasks) {
            val rule = task.toRecurrenceRule()
            if (rule == null) {
                if (task.isShownWithin(range)) result.add(task)
                continue
            }

            val anchor = task.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: continue
            val longestLengthInDays = longestAllDayLengthInDays(task, exceptionsByBlock[task.blockId].orEmpty())
            val searchStart = rangeStart.minus(longestLengthInDays - 1, DateTimeUnit.DAY)
            val searchRange = searchStart..rangeEnd

            for (occurrenceDate in RecurrenceEngine.occurrenceDatesInRange(rule, anchor, searchStart, rangeEnd)) {
                val occurrence = occurrenceRow(task, anchor, occurrenceDate, exceptionsByKey[task.blockId to occurrenceDate.toString()])
                if (occurrence != null && occurrence.isShownWithin(range)) result.add(occurrence)
            }

            for (exception in exceptionsWithOverriddenTimeByBlock[task.blockId].orEmpty()) {
                val occurrenceDate = runCatching { LocalDate.parse(exception.occurrenceDate) }.getOrNull() ?: continue
                if (occurrenceDate in searchRange || !RecurrenceEngine.occursOn(rule, anchor, occurrenceDate)) continue
                val occurrence = occurrenceRow(task, anchor, occurrenceDate, exception)
                if (occurrence != null && occurrence.isShownWithin(range)) result.add(occurrence)
            }
        }
        return result
    }

    private fun occurrenceRow(
        task: CalendarTaskEntity,
        anchor: LocalDate,
        occurrenceDate: LocalDate,
        exception: CalendarEventExceptionEntity?
    ): CalendarTaskEntity? {
        if (exception?.isCancelled == true) return null
        val occurrenceTimestamp = exception?.overrideTimestamp
            ?: task.reminderTimestamp?.let { retargetTimestampToDate(it, occurrenceDate) }
        return task.copy(
            targetDate = occurrenceDate.toString(),
            reminderTimestamp = occurrenceTimestamp,
            isChecked = exception?.isChecked ?: (occurrenceDate == anchor && task.isChecked),
            text = exception?.overrideText ?: task.text,
            categoryId = exception?.overrideCategoryId ?: task.categoryId,
            durationMinutes = exception?.overrideDurationMinutes ?: task.durationMinutes,
            url = exception?.overrideUrl ?: task.url,
            description = exception?.overrideDescription ?: task.description,
            location = exception?.overrideLocation ?: task.location,
            locationLatitude = if (exception?.overrideLocation != null) exception.overrideLocationLatitude else task.locationLatitude,
            locationLongitude = if (exception?.overrideLocation != null) exception.overrideLocationLongitude else task.locationLongitude,
            isAllDay = exception?.overrideIsAllDay ?: task.isAllDay,
            allDayLengthInDays = exception?.overrideAllDayLengthInDays ?: task.allDayLengthInDays,
            isAllDayReminderOn = exception?.overrideIsAllDayReminderOn ?: task.isAllDayReminderOn,
            personNoteIds = if (exception?.overridePersonNoteIds != null) {
                exception.overridePersonNoteIds.ifEmpty { null }
            } else {
                task.personNoteIds
            }
        )
    }

    private fun CalendarTaskEntity.isShownWithin(range: ClosedRange<LocalDate>): Boolean {
        val shownOn = shownOnDateString()?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return false
        val lastShownOn = toAllDaySpan()?.lastDate(shownOn) ?: shownOn
        return shownOn <= range.endInclusive && lastShownOn >= range.start
    }

    private fun longestAllDayLengthInDays(task: CalendarTaskEntity, blockExceptions: List<CalendarEventExceptionEntity>): Int {
        val taskLengthInDays = if (task.isAllDay) task.allDayLengthInDays else 1
        val overriddenLengthsInDays = blockExceptions.mapNotNull { it.overrideAllDayLengthInDays }
        return (overriddenLengthsInDays + taskLengthInDays).max().coerceAtLeast(1)
    }

    private fun retargetTimestampToDate(originalTimestamp: Long, newDate: LocalDate): Long {
        val originalDateTime = Instant.fromEpochMilliseconds(originalTimestamp).toLocalDateTime(TimeZone.currentSystemDefault())
        val retargeted = LocalDateTime(
            newDate.year, newDate.month.number, newDate.day,
            originalDateTime.hour, originalDateTime.minute, originalDateTime.second
        )
        return retargeted.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
    }

    override fun getCalendarTasksForMonth(yearMonth: String): Flow<List<CalendarTaskEntity>> {
        val (year, month) = yearMonth.split("-").map { it.toInt() }
        val monthStart = LocalDate(year, month, 1)
        val monthEnd = monthStart.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
        return combine(
            calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow(),
            calendarEventExceptionDao.getAllExceptionsFlow()
        ) { tasks, exceptions -> expandOccurrences(tasks, exceptions, monthStart, monthEnd) }
    }

    override fun getCalendarTasksForDate(dateString: String): Flow<List<CalendarTaskEntity>> {
        val date = LocalDate.parse(dateString)
        return combine(
            calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow(),
            calendarEventExceptionDao.getAllExceptionsFlow()
        ) { tasks, exceptions -> expandOccurrences(tasks, exceptions, date, date) }
    }

    override fun getCalendarTasksInRange(startDateString: String, endDateString: String): Flow<List<CalendarTaskEntity>> {
        val startDate = LocalDate.parse(startDateString)
        val endDate = LocalDate.parse(endDateString)
        return combine(
            calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow(),
            calendarEventExceptionDao.getAllExceptionsFlow()
        ) { tasks, exceptions -> expandOccurrences(tasks, exceptions, startDate, endDate) }
    }

    override fun getAllTasksFlow(): Flow<List<CalendarTaskEntity>> =
        calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow()

    override fun getTasksWithCurrentRepeatDays(today: LocalDate): Flow<List<CalendarTaskEntity>> =
        tasksWithCurrentRepeatDays(calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow(), today)

    override fun getTasksWithCurrentRepeatDaysInActiveSpaceAndAccount(today: LocalDate): Flow<List<CalendarTaskEntity>> =
        tasksWithCurrentRepeatDays(inActiveSpaceAndAccount { calendarTaskDao.getTasksOutsideTrashAndTemplatesInSpacesFlow(it) }, today)

    private fun tasksWithCurrentRepeatDays(tasksFlow: Flow<List<CalendarTaskEntity>>, today: LocalDate): Flow<List<CalendarTaskEntity>> =
        combine(
            tasksFlow,
            calendarEventExceptionDao.getAllExceptionsFlow()
        ) { tasks, exceptions ->
            val lastSearchedDay = today.plus(daysSearchedForNextRepeatDay, DateTimeUnit.DAY)
            tasks.flatMap { task ->
                val firstDay = task.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                if (task.toRecurrenceRule() == null || firstDay == null) return@flatMap listOf(task)
                val repeatDays = expandOccurrences(listOf(task), exceptions, firstDay, maxOf(firstDay, lastSearchedDay))
                    .sortedBy { day -> day.targetDate }
                listOfNotNull(
                    repeatDays.firstOrNull { day -> !day.isChecked },
                    repeatDays.lastOrNull { day -> day.isChecked }
                )
            }
        }

    override fun getCalendarTasksForSearch(today: LocalDate): Flow<List<CalendarTaskEntity>> =
        combine(
            calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow(),
            calendarEventExceptionDao.getAllExceptionsFlow()
        ) { tasks, exceptions ->
            val exceptionsByKey = exceptions.associateBy { it.blockId to it.occurrenceDate }
            val cancelledOccurrences = exceptions
                .filter { it.isCancelled }
                .map { it.blockId to it.occurrenceDate }
                .toSet()
            tasks.flatMap { task ->
                val rule = task.toRecurrenceRule() ?: return@flatMap listOf(task)
                val anchor = task.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?: return@flatMap emptyList()
                val occurrenceDate = RecurrenceEngine.nextOrLastOccurrence(rule, anchor, today) { date ->
                    (task.blockId to date.toString()) in cancelledOccurrences
                } ?: return@flatMap emptyList()
                listOfNotNull(occurrenceRow(task, anchor, occurrenceDate, exceptionsByKey[task.blockId to occurrenceDate.toString()]))
            }
        }

    override suspend fun upsertOccurrenceCompletion(blockId: String, occurrenceDate: String, isChecked: Boolean) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val existing = calendarEventExceptionDao.getException(blockId, occurrenceDate)
            calendarEventExceptionDao.upsert(
                (existing ?: CalendarEventExceptionEntity(
                    blockId = blockId,
                    occurrenceDate = occurrenceDate,
                    updatedAt = now
                )).copy(
                    isChecked = isChecked,
                    completedAt = if (isChecked) now else null,
                    updatedAt = now
                )
            )
            AutoSyncTrigger.requestSync()
        }

    override suspend fun applyRemoteEventException(exception: CalendarEventExceptionEntity) =
        withContext(Dispatchers.IO) {
            val local = calendarEventExceptionDao.getException(exception.blockId, exception.occurrenceDate)
            if (local == null || exception.updatedAt > local.updatedAt) {
                calendarEventExceptionDao.upsert(exception)
            }
        }

    override suspend fun toggleTaskCompletion(blockId: String, isChecked: Boolean) =
        withContext(Dispatchers.IO) {
            waitUntilDailyNotesAreInAccount()
            SyncCoordinator.mutex.withLock {
                val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock
                val blocks = loadOwnerBlocks(task)
                val now = System.currentTimeMillis()
                val updated = blocks.map { block ->
                    if (block.id == blockId && block is CheckboxBlock) {
                        block.copy(isChecked = isChecked, completedAt = if (isChecked) now else null, updatedAt = now)
                    } else block
                }
                saveOwnerBlocks(task, updated)
            }
        }

    override suspend fun blockIdsSavedBefore(blockIds: Collection<String>): Set<String> =
        withContext(Dispatchers.IO) {
            blockIds.distinct().chunked(SQL_VARIABLES_PER_QUERY).flatMap { chunk -> blockDao.findSavedBlockIdsIncludingDeleted(chunk) }.toSet()
        }

    override suspend fun getEventExceptions(blockIds: Collection<String>): List<CalendarEventExceptionEntity> =
        withContext(Dispatchers.IO) {
            val wantedBlockIds = blockIds.toSet()
            calendarEventExceptionDao.getAllExceptions().filter { it.blockId in wantedBlockIds }
        }

    override suspend fun saveEventExceptions(exceptions: List<CalendarEventExceptionEntity>) =
        withContext(Dispatchers.IO) {
            if (exceptions.isEmpty()) return@withContext
            calendarEventExceptionDao.upsertAll(exceptions)
            AutoSyncTrigger.requestSync()
        }

    override suspend fun countPastEventsToMark(markAsDone: Boolean): Int =
        withContext(Dispatchers.IO) { pastEventMarks(markAsDone).count }

    override suspend fun markPastEvents(markAsDone: Boolean): Int =
        withContext(Dispatchers.IO) {
            waitUntilDailyNotesAreInAccount()
            SyncCoordinator.mutex.withLock {
                val marks = pastEventMarks(markAsDone)
                val now = System.currentTimeMillis()
                changeEventBlocksInTheirNotes(marks.singleEvents) { block ->
                    if (block is CheckboxBlock) {
                        block.copy(isChecked = markAsDone, completedAt = if (markAsDone) now else null, updatedAt = now)
                    } else block
                }
                if (marks.repeatingDays.isNotEmpty()) {
                    val existingByBlockAndDate = calendarEventExceptionDao.getAllExceptions().associateBy { it.blockId to it.occurrenceDate }
                    calendarEventExceptionDao.upsertAll(
                        marks.repeatingDays.map { (task, date) ->
                            val occurrenceDate = date.toString()
                            (existingByBlockAndDate[task.blockId to occurrenceDate]
                                ?: CalendarEventExceptionEntity(blockId = task.blockId, occurrenceDate = occurrenceDate, updatedAt = now))
                                .copy(isChecked = markAsDone, completedAt = if (markAsDone) now else null, updatedAt = now)
                        }
                    )
                    AutoSyncTrigger.requestSync()
                }
                marks.count
            }
        }

    private suspend fun pastEventMarks(markAsDone: Boolean): PastEventMarks =
        PastEventMarking.plan(
            tasks = calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpaces(),
            exceptions = calendarEventExceptionDao.getAllExceptions(),
            markAsDone = markAsDone,
            now = Instant.fromEpochMilliseconds(System.currentTimeMillis())
        )

    override suspend fun updateTaskText(blockId: String, text: String) =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock
                val blocks = loadOwnerBlocks(task)
                val now = System.currentTimeMillis()
                val updated = blocks.map { block ->
                    if (block.id == blockId && block is CheckboxBlock) block.copy(text = text, updatedAt = now) else block
                }
                saveOwnerBlocks(task, updated)
            }
        }

    private suspend fun loadOwnerBlocks(task: CalendarTaskEntity): List<NoteBlock> = when (task.sourceType) {
        TaskSource.DAILY -> getDailyNote(task.noteId)?.blocks ?: emptyList()
        TaskSource.NOTE -> getNoteContent(task.noteId)?.blocks ?: emptyList()
    }

    private suspend fun saveOwnerBlocks(task: CalendarTaskEntity, blocks: List<NoteBlock>) {
        when (task.sourceType) {
            TaskSource.DAILY -> saveDailyNote(task.noteId, NoteContent(blocks = blocks))
            TaskSource.NOTE -> {
                val meta = getNoteById(task.noteId) ?: return
                saveNote(meta, NoteContent(blocks = blocks))
            }
        }
    }

    override suspend fun applyRecurrenceScopedDelete(blockId: String, occurrenceDate: String, scope: RecurrenceEditScope) =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock
                val rule = task.toRecurrenceRule()
                if (rule == null || scope == RecurrenceEditScope.ALL_EVENTS) {
                    deleteEntireSeries(task)
                    return@withLock
                }

                val anchor = task.targetDate?.let { LocalDate.parse(it) } ?: return@withLock
                keepAnchorCompletionAsException(task, anchor)
                val d = LocalDate.parse(occurrenceDate)

                when (scope) {
                    RecurrenceEditScope.THIS_EVENT -> {
                        upsertException(blockId, occurrenceDate) { it.copy(isCancelled = true) }
                    }
                    RecurrenceEditScope.ALL_FUTURE_EVENTS -> {
                        if (d == anchor) {
                            deleteEntireSeries(task)
                        } else {
                            val previous = RecurrenceEngine.previousOccurrence(rule, anchor, before = d)
                            truncateSeriesUntil(task, previous?.toString())
                            calendarEventExceptionDao.deleteExceptionsFrom(blockId, occurrenceDate)
                        }
                    }
                    RecurrenceEditScope.ALL_PAST_EVENTS -> {
                        val next = RecurrenceEngine.nextOccurrence(rule, anchor, after = d)
                        if (next == null) {
                            deleteEntireSeries(task)
                        } else {
                            moveSeriesAnchor(task, next)
                            calendarEventExceptionDao.deleteExceptionsUpTo(blockId, occurrenceDate)
                        }
                    }
                    RecurrenceEditScope.ALL_EVENTS -> Unit
                }
            }
        }

    override suspend fun applyRecurrenceScopedEdit(
        blockId: String,
        occurrenceDate: String,
        scope: RecurrenceEditScope,
        text: String,
        timestamp: Long,
        categoryId: String?,
        durationMinutes: Int,
        url: String?,
        description: String?,
        location: String?,
        locationCoordinates: PlaceCoordinates?,
        allDay: AllDaySpan?,
        personNoteIds: List<String>
    ) = withContext(Dispatchers.IO) {
        SyncCoordinator.mutex.withLock {
            val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock
            val rule = task.toRecurrenceRule()
            if (rule == null || scope == RecurrenceEditScope.ALL_EVENTS) {
                editEntireSeries(task, text, timestamp, categoryId, durationMinutes, url, description, location, locationCoordinates, allDay, personNoteIds)
                return@withLock
            }

            val anchor = task.targetDate?.let { LocalDate.parse(it) } ?: return@withLock
            keepAnchorCompletionAsException(task, anchor)
            val d = LocalDate.parse(occurrenceDate)

            when (scope) {
                RecurrenceEditScope.THIS_EVENT -> {
                    upsertException(blockId, occurrenceDate) {
                        it.copy(
                            overrideText = text,
                            overrideTimestamp = timestamp,
                            overrideCategoryId = categoryId,
                            overrideDurationMinutes = durationMinutes,
                            overrideUrl = url,
                            overrideDescription = description,
                            overrideLocation = location,
                            overrideLocationLatitude = locationCoordinates?.latitude,
                            overrideLocationLongitude = locationCoordinates?.longitude,
                            overrideIsAllDay = allDay != null,
                            overrideAllDayLengthInDays = allDay?.lengthInDays,
                            overrideIsAllDayReminderOn = allDay?.isReminderOn,
                            overridePersonNoteIds = personNoteIds.joinToString(",")
                        )
                    }
                }
                RecurrenceEditScope.ALL_FUTURE_EVENTS -> {
                    if (d == anchor) {
                        editEntireSeries(task, text, timestamp, categoryId, durationMinutes, url, description, location, locationCoordinates, allDay, personNoteIds)
                    } else {
                        val previous = RecurrenceEngine.previousOccurrence(rule, anchor, before = d)
                        truncateSeriesUntil(task, previous?.toString())
                        val newBlockId = createSplitSeries(
                            task, rule, anchor = d, until = rule.untilDateString,
                            text = text, timestamp = timestamp, categoryId = categoryId,
                            durationMinutes = durationMinutes, url = url, description = description, location = location,
                            locationCoordinates = locationCoordinates, allDay = allDay,
                            personNoteIds = personNoteIds
                        )
                        calendarEventExceptionDao.rekeyExceptionsFrom(blockId, newBlockId, occurrenceDate, System.currentTimeMillis())
                    }
                }
                RecurrenceEditScope.ALL_PAST_EVENTS -> {
                    val next = RecurrenceEngine.nextOccurrence(rule, anchor, after = d)
                    val newBlockId = createSplitSeries(
                        task, rule, anchor = anchor, until = occurrenceDate,
                        text = text, timestamp = timestamp, categoryId = categoryId,
                        durationMinutes = durationMinutes, url = url, description = description, location = location,
                        locationCoordinates = locationCoordinates, allDay = allDay,
                        personNoteIds = personNoteIds
                    )
                    calendarEventExceptionDao.rekeyExceptionsUpTo(blockId, newBlockId, occurrenceDate, System.currentTimeMillis())
                    if (next == null) {
                        deleteEntireSeries(task)
                    } else {
                        moveSeriesAnchor(task, next)
                    }
                }
                RecurrenceEditScope.ALL_EVENTS -> Unit
            }
        }
    }

    override suspend fun applyRecurrenceScopedMove(
        blockId: String,
        occurrenceDate: String,
        targetDate: String,
        scope: RecurrenceEditScope,
        timestamp: Long,
        allDay: AllDaySpan?
    ) = withContext(Dispatchers.IO) {
        SyncCoordinator.mutex.withLock {
            val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock
            val rule = task.toRecurrenceRule() ?: return@withLock
            val anchor = task.targetDate?.let { LocalDate.parse(it) } ?: return@withLock
            keepAnchorCompletionAsException(task, anchor)
            val draggedOccurrence = LocalDate.parse(occurrenceDate)
            val target = LocalDate.parse(targetDate)

            when (scope) {
                RecurrenceEditScope.THIS_EVENT -> {
                    upsertException(blockId, occurrenceDate) {
                        it.copy(
                            overrideTimestamp = timestamp,
                            overrideIsAllDay = allDay != null,
                            overrideAllDayLengthInDays = allDay?.lengthInDays,
                            overrideIsAllDayReminderOn = allDay?.isReminderOn
                        )
                    }
                }
                RecurrenceEditScope.ALL_EVENTS -> moveWholeSeries(task, rule, anchor, draggedOccurrence, target, timestamp, allDay)
                RecurrenceEditScope.ALL_FUTURE_EVENTS -> {
                    val previous = RecurrenceEngine.previousOccurrence(rule, anchor, before = draggedOccurrence)
                    if (previous == null) {
                        moveWholeSeries(task, rule, anchor, draggedOccurrence, target, timestamp, allDay)
                    } else {
                        val shift = shiftRecurringSeries(rule, draggedOccurrence, draggedOccurrence, target)
                        truncateSeriesUntil(task, previous.toString())
                        val newBlockId = createShiftedSeries(task, shift, timestamp, allDay)
                        copyShiftedExceptions(blockId, newBlockId, shift) { date -> date >= draggedOccurrence }
                        calendarEventExceptionDao.deleteExceptionsFrom(blockId, occurrenceDate)
                    }
                }
                RecurrenceEditScope.ALL_PAST_EVENTS -> {
                    val next = RecurrenceEngine.nextOccurrence(rule, anchor, after = draggedOccurrence)
                    if (next == null) {
                        moveWholeSeries(task, rule, anchor, draggedOccurrence, target, timestamp, allDay)
                    } else {
                        val pastRule = rule.copy(untilDateString = occurrenceDate)
                        val shift = shiftRecurringSeries(pastRule, anchor, draggedOccurrence, target)
                        val newBlockId = createShiftedSeries(task, shift, timestamp, allDay)
                        copyShiftedExceptions(blockId, newBlockId, shift) { date -> date <= draggedOccurrence }
                        calendarEventExceptionDao.deleteExceptionsUpTo(blockId, occurrenceDate)
                        moveSeriesAnchor(task, next)
                    }
                }
            }
        }
    }

    private suspend fun keepAnchorCompletionAsException(task: CalendarTaskEntity, anchor: LocalDate) {
        if (!task.isChecked) return
        val anchorDateString = anchor.toString()
        if (calendarEventExceptionDao.getException(task.blockId, anchorDateString) != null) return
        val now = System.currentTimeMillis()
        calendarEventExceptionDao.upsert(
            CalendarEventExceptionEntity(
                blockId = task.blockId,
                occurrenceDate = anchorDateString,
                isChecked = true,
                completedAt = now,
                updatedAt = now
            )
        )
    }

    private suspend fun moveWholeSeries(
        task: CalendarTaskEntity,
        rule: RecurrenceRule,
        anchor: LocalDate,
        draggedOccurrence: LocalDate,
        target: LocalDate,
        timestamp: Long,
        allDay: AllDaySpan?
    ) {
        val shift = shiftRecurringSeries(rule, anchor, draggedOccurrence, target)
        val newBlockId = createShiftedSeries(task, shift, timestamp, allDay)
        copyShiftedExceptions(task.blockId, newBlockId, shift) { true }
        deleteEntireSeries(task)
    }

    private suspend fun createShiftedSeries(
        task: CalendarTaskEntity,
        shift: RecurrenceSeriesShift,
        timestamp: Long,
        allDay: AllDaySpan?
    ): String =
        createSplitSeries(
            task, shift.rule, anchor = shift.anchor, until = shift.rule.untilDateString,
            text = task.text, timestamp = timestamp, categoryId = task.categoryId,
            durationMinutes = task.durationMinutes, url = task.url, description = task.description, location = task.location,
            locationCoordinates = task.locationCoordinates(), allDay = allDay, personNoteIds = task.personNoteIdList()
        )

    private suspend fun copyShiftedExceptions(
        fromBlockId: String,
        toBlockId: String,
        shift: RecurrenceSeriesShift,
        isIncluded: (LocalDate) -> Boolean
    ) {
        val now = System.currentTimeMillis()
        calendarEventExceptionDao.getExceptionsForBlock(fromBlockId)
            .map { exception -> exception to LocalDate.parse(exception.occurrenceDate) }
            .filter { (_, occurrenceDate) -> isIncluded(occurrenceDate) }
            .sortedByDescending { (_, occurrenceDate) -> shift.shiftedOccurrenceDate(occurrenceDate) != occurrenceDate }
            .forEach { (exception, occurrenceDate) ->
                val shiftedDate = shift.shiftedOccurrenceDate(occurrenceDate)
                calendarEventExceptionDao.upsert(
                    exception.copy(
                        blockId = toBlockId,
                        occurrenceDate = shiftedDate.toString(),
                        overrideTimestamp = exception.overrideTimestamp?.let { overriddenTimestamp ->
                            val shownOn = Instant.fromEpochMilliseconds(overriddenTimestamp)
                                .toLocalDateTime(TimeZone.currentSystemDefault()).date
                            retargetTimestampToDate(overriddenTimestamp, shownOn.plus(occurrenceDate.daysUntil(shiftedDate), DateTimeUnit.DAY))
                        },
                        updatedAt = now
                    )
                )
            }
        AutoSyncTrigger.requestSync()
    }

    private suspend fun upsertException(
        blockId: String,
        occurrenceDate: String,
        transform: (CalendarEventExceptionEntity) -> CalendarEventExceptionEntity
    ) {
        val now = System.currentTimeMillis()
        val existing = calendarEventExceptionDao.getException(blockId, occurrenceDate)
        val base = existing ?: CalendarEventExceptionEntity(
            blockId = blockId,
            occurrenceDate = occurrenceDate,
            updatedAt = now
        )
        calendarEventExceptionDao.upsert(transform(base).copy(updatedAt = now))
        AutoSyncTrigger.requestSync()
    }

    private suspend fun deleteEntireSeries(task: CalendarTaskEntity) {
        val blocks = loadOwnerBlocks(task)
        saveOwnerBlocks(task, blocks.map { if (it.id == task.blockId) it.markDeleted() else it })
        calendarEventExceptionDao.deleteExceptionsForBlock(task.blockId)
    }

    private suspend fun editEntireSeries(
        task: CalendarTaskEntity, text: String, timestamp: Long, categoryId: String?,
        durationMinutes: Int, url: String?, description: String?, location: String?,
        locationCoordinates: PlaceCoordinates?, allDay: AllDaySpan?, personNoteIds: List<String>
    ) {
        val blocks = loadOwnerBlocks(task)
        val now = System.currentTimeMillis()
        val anchorDate = task.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val timestampOnAnchorDate = anchorDate?.let { retargetTimestampToDate(timestamp, it) } ?: timestamp
        val updated = blocks.map { block ->
            if (block.id == task.blockId && block is CheckboxBlock) {
                block.copy(
                    text = text, reminderTimestamp = timestampOnAnchorDate, categoryId = categoryId,
                    durationMinutes = durationMinutes, url = url, description = description, location = location,
                    locationCoordinates = locationCoordinates, allDay = allDay, personNoteIds = personNoteIds, updatedAt = now
                )
            } else block
        }
        saveOwnerBlocks(task, updated)
    }

    private suspend fun truncateSeriesUntil(task: CalendarTaskEntity, untilDateString: String?) {
        val blocks = loadOwnerBlocks(task)
        val now = System.currentTimeMillis()
        val updated = blocks.map { block ->
            if (block.id == task.blockId && block is CheckboxBlock && block.recurrenceRule != null) {
                block.copy(recurrenceRule = block.recurrenceRule.copy(untilDateString = untilDateString), updatedAt = now)
            } else block
        }
        saveOwnerBlocks(task, updated)
    }

    private suspend fun moveSeriesAnchor(task: CalendarTaskEntity, newAnchor: LocalDate) {
        val blocks = loadOwnerBlocks(task)
        val now = System.currentTimeMillis()
        val newTimestamp = task.reminderTimestamp?.let { retargetTimestampToDate(it, newAnchor) }
        val updated = blocks.map { block ->
            if (block.id == task.blockId && block is CheckboxBlock) {
                block.copy(
                    reminderTimestamp = newTimestamp ?: block.reminderTimestamp,
                    isChecked = false,
                    completedAt = null,
                    updatedAt = now
                )
            } else block
        }
        if (task.sourceType == TaskSource.NOTE) {
            saveOwnerBlocks(task, updated)
            return
        }
        val movedBlock = updated.firstOrNull { it.id == task.blockId } ?: return
        val newAnchorDateString = newAnchor.toString()
        val newAnchorBlocks = getDailyNote(newAnchorDateString)?.blocks.orEmpty().filter { it.id != task.blockId }
        saveDailyNote(newAnchorDateString, NoteContent(blocks = listOf(movedBlock) + newAnchorBlocks))
        saveDailyNote(task.noteId, NoteContent(blocks = blocks.map { if (it.id == task.blockId) it.markDeleted() else it }))
    }

    // Creates the "split-off" continuation of a series when a future/past-scoped edit needs to
    // keep a differently-configured portion alive alongside the (truncated or anchor-shifted)
    // original - e.g. editing "this and following events" leaves earlier occurrences on the
    // original block and puts the edited occurrence onward on a brand new one.
    private suspend fun createSplitSeries(
        task: CalendarTaskEntity, rule: RecurrenceRule, anchor: LocalDate, until: String?,
        text: String, timestamp: Long, categoryId: String?, durationMinutes: Int, url: String?, description: String?,
        location: String?, locationCoordinates: PlaceCoordinates?, allDay: AllDaySpan?, personNoteIds: List<String>
    ): String {
        val newBlockId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val newBlock = CheckboxBlock(
            id = newBlockId,
            text = text,
            reminderTimestamp = retargetTimestampToDate(timestamp, anchor),
            categoryId = categoryId,
            durationMinutes = durationMinutes,
            url = url,
            description = description,
            location = location,
            locationCoordinates = locationCoordinates,
            recurrenceRule = rule.copy(untilDateString = until),
            allDay = allDay,
            personNoteIds = personNoteIds,
            updatedAt = now
        )

        when (task.sourceType) {
            TaskSource.DAILY -> {
                val anchorDateString = anchor.toString()
                val targetBlocks = getDailyNote(anchorDateString)?.blocks ?: emptyList()
                saveDailyNote(anchorDateString, NoteContent(blocks = listOf(newBlock) + targetBlocks))
            }
            TaskSource.NOTE -> {
                val blocks = loadOwnerBlocks(task)
                saveOwnerBlocks(task, blocks + newBlock)
            }
        }
        return newBlockId
    }

    override fun getIncompleteTasksCount(): Flow<Int> = inActiveSpaceAndAccount { noteDao.getIncompleteTasksCount(it) }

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

    override fun getAllImagesFlow(): Flow<List<ImageBlockEntity>> = inActiveSpaceAndAccount { imageBlockDao.getAllImagesFlow(it) }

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
        inActiveSpaceAndAccount { documentBlockDao.getAllDocumentsFlow(it) }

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
        inActiveSpaceAndAccount { bookmarkBlockDao.getAllBookmarksFlow(it) }

    override fun getImagesCount(): Flow<Int> = inActiveSpaceAndAccount { imageBlockDao.getImagesCount(it) }
    override fun getDocumentsCount(): Flow<Int> = inActiveSpaceAndAccount { documentBlockDao.getDocumentsCount(it) }
    override fun getBookmarksCount(): Flow<Int> = inActiveSpaceAndAccount { bookmarkBlockDao.getBookmarksCount(it) }

    override fun getAllLinkableNotes(): Flow<List<NoteMetadataEntity>> =
        inActiveSpace { noteDao.getAllLinkableNotes(it) }
            .map { notes -> notes.withoutWatchlistPages() }
            .flowOn(Dispatchers.IO)

    private suspend fun List<NoteMetadataEntity>.withoutWatchlistPages(): List<NoteMetadataEntity> {
        if (none { it.isSubNote && it.title.isEmpty() }) return this
        val watchlistPageIds = blockDao.findBlocksContainingIncludingDeleted(WatchlistCleanup.WATCHLIST_NOTE_ID_FIELD)
            .mapNotNullTo(HashSet()) { entity -> (decodeBlockOrNull(entity.blockDataJson) as? WatchlistBlock)?.watchlistNoteId }
        return filterNot { it.noteId in watchlistPageIds }
    }

    override suspend fun getLinkableCanvases(): List<NoteMetadataEntity> =
        withContext(Dispatchers.IO) { noteDao.getLinkableCanvases(activeSpaceAndAccountIds()) }

    override fun observeNoteMetadata(noteId: String): Flow<NoteMetadataEntity?> = noteDao.observeNoteById(noteId)

    override suspend fun copyEmbeddedCanvasesIn(content: NoteContent): NoteContent = copyEmbeddedCanvasesIn(content, spaceId = null)

    private suspend fun copySubNotesIn(content: NoteContent, spaceId: String?): NoteContent =
        copyWatchlistsIn(
            copyDatabasesIn(copyEmbeddedCanvasesIn(content, spaceId), spaceId, copyIdsBySourceDatabaseId = mutableMapOf(), copyRowIdsBySourceDatabaseId = mutableMapOf()),
            spaceId
        )

    override suspend fun copyWatchlistsIn(content: NoteContent): NoteContent = copyWatchlistsIn(content, spaceId = null)

    private suspend fun copyWatchlistsIn(content: NoteContent, spaceId: String?): NoteContent = withContext(Dispatchers.IO) {
        val copyIdsBySourceWatchlistId = mutableMapOf<String, String>()
        val blocks = content.blocks.map { block ->
            if (block !is WatchlistBlock || block.isDeleted) return@map block
            val copiedWatchlistNoteId = copyIdsBySourceWatchlistId.getOrPut(block.watchlistNoteId) {
                copyWatchlistNote(block.watchlistNoteId, spaceId) ?: block.watchlistNoteId
            }
            block.copy(watchlistNoteId = copiedWatchlistNoteId)
        }
        content.copy(blocks = blocks)
    }

    private suspend fun copyWatchlistNote(sourceWatchlistNoteId: String, spaceId: String?): String? {
        val source = noteDao.getNoteById(sourceWatchlistNoteId)?.takeIf { it.isSubNote } ?: return null
        val copiedBlocks = getNoteContent(sourceWatchlistNoteId)?.blocks.orEmpty()
            .filter { it is MovieBlock && !it.isDeleted }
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
        val copiedCanvas = CanvasContent(
            nodes = canvasDao.getAllNodesForNoteIncludingDeleted(sourceCanvasNoteId),
            edges = canvasDao.getAllEdgesForNoteIncludingDeleted(sourceCanvasNoteId),
            strokes = canvasDao.getAllStrokesForNoteIncludingDeleted(sourceCanvasNoteId)
        ).copiedForNote(copyNoteId, now) { UUID.randomUUID().toString() }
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
            canvasDao.upsertNodes(copiedCanvas.nodes)
            canvasDao.upsertEdges(copiedCanvas.edges)
            canvasDao.upsertStrokes(copiedCanvas.strokes)
        }
        return copyNoteId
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