// Saves property tags and custom properties per space, and rewrites the property blocks that use them.
package com.emberr.domain.repository

import com.emberr.data.local.room.dao.BlockDao
import com.emberr.data.local.room.dao.CustomPropertyDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.dao.PropertyTagDao
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.PropertyTagEntity
import com.emberr.domain.database.TagPoolCopy
import com.emberr.domain.database.databaseNoteId
import com.emberr.domain.database.holdsSharedSettings
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.tagPoolKey
import com.emberr.domain.model.withCustomPropertyRemoved
import com.emberr.domain.model.withCustomPropertyRenamed
import com.emberr.domain.model.withPropertyTagReplaced
import com.emberr.domain.space.ActiveSpaceStore
import com.emberr.domain.sync.AutoSyncTrigger
import com.emberr.domain.util.sync.SyncCoordinator
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PropertyRepositoryImpl(
    private val noteRepository: NoteRepository,
    private val activeSpaceStore: ActiveSpaceStore,
    private val noteDao: NoteDao,
    private val blockDao: BlockDao,
    private val propertyTagDao: PropertyTagDao,
    private val customPropertyDao: CustomPropertyDao
) : PropertyRepository {

    override fun getPropertyTags(propertyKey: String): Flow<List<PropertyTagEntity>> =
        activeSpaceStore.inActiveSpace { propertyTagDao.getAllTags(it) }
            .map { tags -> tags.filter { it.propertyKey == propertyKey } }

    override fun getAllPropertyTags(): Flow<List<PropertyTagEntity>> = activeSpaceStore.inActiveSpace { propertyTagDao.getAllTags(it) }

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
            val savedTags = propertyTagDao.getAllTagsOnce(activeSpaceStore.currentActiveSpaceId()).filter { it.propertyKey == propertyKey }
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
        val lastSortOrder = propertyTagDao.getAllTagsOnce(activeSpaceStore.currentActiveSpaceId())
            .filter { it.propertyKey == propertyKey }
            .maxOfOrNull { it.sortOrder }
        return PropertyTagEntity(
            tagId = UUID.randomUUID().toString(),
            propertyKey = propertyKey,
            name = name,
            createdAt = now,
            updatedAt = now,
            spaceId = activeSpaceStore.currentActiveSpaceId(),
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
        propertyTagDao.getAllTagsOnce(activeSpaceStore.currentActiveSpaceId())
            .filter { it.propertyKey == propertyKey && it.name.equals(name, ignoreCase = true) }

    private suspend fun rewritePropertyBlocksInNotes(
        rewrite: (NoteBlock, Long) -> NoteBlock
    ): List<Pair<NoteMetadataEntity, NoteContent>> {
        val rewrittenNotes = mutableListOf<Pair<NoteMetadataEntity, NoteContent>>()
        val noteIds = (
            blockDao.findNoteIdsMatchingContent(activeSpaceStore.activeSpaceAndAccountIds(), "\"type\":\"property\"") +
                blockDao.findNoteIdsMatchingContent(activeSpaceStore.activeSpaceAndAccountIds(), "\"type\":\"database\"")
            ).distinct()
        for (noteId in noteIds) {
            val metadata = noteDao.getNoteById(noteId) ?: continue
            val dailyDateString = metadata.dateString?.takeIf { metadata.isDaily }
            val blocks = (if (dailyDateString != null) noteRepository.getDailyNote(dailyDateString) else noteRepository.getNoteContent(noteId))
                ?.blocks ?: continue
            val now = System.currentTimeMillis()
            val updatedBlocks = blocks.map { rewrite(it, now) }
            if (updatedBlocks == blocks) continue
            val updatedContent = NoteContent(blocks = updatedBlocks)
            if (dailyDateString != null) {
                noteRepository.saveDailyNote(dailyDateString, updatedContent)
            } else {
                noteRepository.saveNote(metadata, updatedContent)
            }
            rewrittenNotes.add(metadata to updatedContent)
        }
        return rewrittenNotes
    }

    private suspend fun reindexNotes(notes: List<Pair<NoteMetadataEntity, NoteContent>>) {
        notes.forEach { (metadata, content) -> noteRepository.indexNote(metadata, content) }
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
        activeSpaceStore.inActiveSpace { customPropertyDao.getAllProperties(it) }

    override suspend fun createCustomProperty(name: String, valueType: PropertyValueType): CustomPropertyEntity =
        createCustomPropertyInSpace(activeSpaceStore.currentActiveSpaceId(), name, valueType)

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
                propertyTagDao.getAllTagsOnce(activeSpaceStore.currentActiveSpaceId())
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

    override suspend fun deleteSavedTagsOf(propertyKey: String) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            propertyTagDao.getAllTagsOnce(activeSpaceStore.currentActiveSpaceId())
                .filter { it.propertyKey == propertyKey }
                .forEach { propertyTagDao.insertOrUpdateTag(it.copy(isDeleted = true, updatedAt = now)) }
            AutoSyncTrigger.requestSync()
        }

    override suspend fun copyMissingTagsToSpace(noteId: String, toSpaceId: String) =
        withContext(Dispatchers.IO) {
            val note = noteDao.getNoteById(noteId) ?: return@withContext
            if (note.spaceId == toSpaceId) return@withContext
            val propertyKeys = tagPoolKeysUsedIn(noteId)
            val tagsToCopy = propertyTagDao.getAllTagsOnce(note.spaceId).filter { it.propertyKey in propertyKeys }
            val tagsInTargetSpace = propertyTagDao.getAllTagsOnce(toSpaceId)
            var copiedCount = 0
            for ((propertyKey, tagsOfProperty) in tagsToCopy.groupBy { it.propertyKey }) {
                val targetTagsOfProperty = tagsInTargetSpace.filter { it.propertyKey == propertyKey }
                copiedCount += insertTagsMissingFrom(targetTagsOfProperty, tagsOfProperty, toSpaceId, propertyKey)
            }
            if (copiedCount > 0) AutoSyncTrigger.requestSync()
        }

    override suspend fun copyTagsToPools(spaceId: String, tagPoolCopies: List<TagPoolCopy>) =
        withContext(Dispatchers.IO) {
            var copiedCount = 0
            for (tagPoolCopy in tagPoolCopies) {
                val tagsInSpace = propertyTagDao.getAllTagsOnce(spaceId)
                val tagsToCopy = tagsInSpace.filter { tag ->
                    tag.propertyKey == tagPoolCopy.fromPoolKey && tagPoolCopy.tagNames.any { name -> name.equals(tag.name, ignoreCase = true) }
                }
                val targetTags = tagsInSpace.filter { it.propertyKey == tagPoolCopy.toPoolKey }
                copiedCount += insertTagsMissingFrom(targetTags, tagsToCopy, spaceId, tagPoolCopy.toPoolKey)
            }
            if (copiedCount > 0) AutoSyncTrigger.requestSync()
        }

    /** Saves copies of the tags whose names targetTags lacks into the pool propertyKey of spaceId, after its last tag, and returns how many it saved. */
    private suspend fun insertTagsMissingFrom(
        targetTags: List<PropertyTagEntity>,
        tagsToCopy: List<PropertyTagEntity>,
        spaceId: String,
        propertyKey: String
    ): Int {
        val now = System.currentTimeMillis()
        var nextSortOrder = (targetTags.maxOfOrNull { it.sortOrder } ?: -1) + 1
        var copiedCount = 0
        for (tag in tagsToCopy.sortedBy { it.sortOrder }) {
            if (targetTags.any { it.name.equals(tag.name, ignoreCase = true) }) continue
            val copiedTag = tag.copy(
                tagId = UUID.randomUUID().toString(),
                createdAt = now,
                updatedAt = now,
                spaceId = spaceId,
                propertyKey = propertyKey,
                sortOrder = nextSortOrder
            )
            propertyTagDao.insertOrUpdateTag(copiedTag)
            nextSortOrder++
            copiedCount++
        }
        return copiedCount
    }

    /** Collects the tag pool keys of the note's properties and of the tables it shows. */
    private suspend fun tagPoolKeysUsedIn(noteId: String): Set<String> {
        val propertyKeys = HashSet<String>()
        for (block in liveBlocksOf(noteId)) {
            if (block is PropertyBlock) propertyKeys += block.tagPoolKey
            if (block is DatabaseBlock && !block.holdsSharedSettings) propertyKeys += tagPoolKeysOfTable(block)
        }
        propertyKeys.remove("")
        return propertyKeys
    }

    /** Collects the tag pool keys of a table's columns, from the view and the table's own settings note, and of the property cells in its rows. */
    private suspend fun tagPoolKeysOfTable(view: DatabaseBlock): Set<String> {
        val propertyKeys = HashSet<String>()
        val tableSettings = liveBlocksOf(databaseNoteId(view.databaseId)).filterIsInstance<DatabaseBlock>()
        for (table in tableSettings + view) {
            table.columns.mapNotNullTo(propertyKeys) { column -> column.tagPoolKey }
        }
        for (row in noteDao.getAllRowNotesIncludingTrashed(view.databaseId)) {
            liveBlocksOf(row.noteId).filterIsInstance<PropertyBlock>().mapTo(propertyKeys) { cell -> cell.tagPoolKey }
        }
        return propertyKeys
    }

    /** Reads a note's live blocks from the database, skipping any block that no longer reads. */
    private suspend fun liveBlocksOf(noteId: String): List<NoteBlock> =
        blockDao.getBlocksForNote(noteId).mapNotNull { entity -> decodeStoredBlockOrNull(entity.blockDataJson) }
}
