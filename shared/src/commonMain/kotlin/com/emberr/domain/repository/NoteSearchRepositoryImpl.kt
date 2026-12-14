package com.emberr.domain.repository

import com.emberr.data.local.room.dao.BlockDao
import com.emberr.data.local.room.dao.CanvasDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.database.DatabaseRowCleanup
import com.emberr.domain.database.holdsSharedSettings
import com.emberr.domain.model.BookmarkBlock
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.CodeBlock
import com.emberr.domain.model.CredentialsBlock
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DocumentBlock
import com.emberr.domain.model.HeadingBlock
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteSearchResult
import com.emberr.domain.model.NumberedListBlock
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.WatchlistBlock
import com.emberr.domain.model.searchableText
import com.emberr.domain.model.valueAsText
import com.emberr.domain.movie.WatchlistCleanup
import com.emberr.domain.search.LINKED_NOTE_BLOCK_JSON_MARKER
import com.emberr.domain.search.latestParentByChildId
import com.emberr.domain.search.subNoteParentTitles
import com.emberr.domain.search.withSubNoteParents
import com.emberr.domain.space.ActiveSpaceStore
import com.emberr.domain.util.search.containsForSearch
import com.emberr.domain.util.search.searchGlobPattern
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class NoteSearchRepositoryImpl(
    private val activeSpaceStore: ActiveSpaceStore,
    private val noteDao: NoteDao,
    private val blockDao: BlockDao,
    private val canvasDao: CanvasDao
) : NoteSearchRepository {

    override fun searchDailyNotes(query: String): Flow<List<NoteMetadataEntity>> =
        noteDao.searchDailyNotes(ACCOUNT_SPACE_ID, query)

    override suspend fun searchNoteTitlesAndSnippets(query: String): List<NoteSearchResult> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            val results = noteDao.searchNotesByTitleOrSnippet(activeSpaceStore.activeSpaceAndAccountIds(), searchGlobPattern(query)).map { metadata ->
                NoteSearchResult(
                    note = metadata,
                    matchedText = metadata.snippet.ifBlank { metadata.title }
                )
            }
            resolveSubNoteParents(results)
        }

    override suspend fun searchNotes(query: String): List<NoteSearchResult> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()

            val spaceIds = activeSpaceStore.activeSpaceAndAccountIds()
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

    private suspend fun parentsOf(
        blockJsonMarker: String,
        loadParents: suspend (List<String>) -> List<NoteMetadataEntity>,
        childIdOf: (NoteBlock) -> String?
    ): Map<String, NoteMetadataEntity> {
        val parentNoteIdByChildId = blockDao.findBlocksContainingIncludingDeleted(blockJsonMarker)
            .filter { !it.isDeleted }
            .mapNotNull { entity ->
                val childId = decodeStoredBlockOrNull(entity.blockDataJson)?.let(childIdOf) ?: return@mapNotNull null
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
            val resultNoteIds = if (canvasMetadata.isSubNote) blockDao.noteIdsContainingCanvas(canvasNoteId) else listOf(canvasNoteId)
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
                .firstNotNullOfOrNull { entity -> (decodeStoredBlockOrNull(entity.blockDataJson) as? DatabaseBlock)?.takeIf { it.holdsSharedSettings } }
                ?: continue
            if (!settings.title.containsForSearch(query)) continue
            noteDao.getSearchableNotesByIds(blockDao.noteIdsShowingDatabase(settings.databaseId))
                .filter { it.spaceId in spaceIds }
                .forEach { note -> resultsByNoteId.putIfAbsent(note.noteId, NoteSearchResult(note = note, matchedText = settings.title)) }
        }
        return resultsByNoteId.values.toList()
    }

    private suspend fun findMatchingBlockText(noteId: String, query: String): String? {
        val entities = blockDao.findMatchingBlocksForNote(noteId, searchGlobPattern(query))
        for (entity in entities) {
            val block = decodeStoredBlockOrNull(entity.blockDataJson) ?: continue
            if (block.isDeleted) continue
            val text = flattenBlockText(block) ?: continue
            if (text.containsForSearch(query)) return text
        }
        return null
    }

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
}
