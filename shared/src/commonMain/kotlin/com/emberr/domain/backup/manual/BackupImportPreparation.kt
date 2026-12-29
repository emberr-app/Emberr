// Prepares a backup for import: works out which notes to bring in and gives them ids that fit this device.
package com.emberr.domain.backup.manual

import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.ACCOUNT_TASKS_INBOX_NOTE_ID
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.CanvasEdgeEntity
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.data.local.room.entity.CanvasStrokeEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.blockposition.byPositionThenBlockId
import com.emberr.domain.database.databaseNoteId
import com.emberr.domain.database.holdsSharedSettings
import com.emberr.domain.importer.ics.IMPORTED_EVENT_ID_PREFIX
import com.emberr.domain.model.CanvasBlock
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.hiddenListNoteIdOrNull
import com.emberr.domain.model.HIDDEN_LIST_NOTE_ID_FIELDS
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.WatchlistBlock
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

const val IMPORTED_SPACE_NAME_SUFFIX = " (Imported)"

private val uuidInText = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

class PreparedBackupImport(
    val spaces: EmberrBackupData,
    val accountData: AccountDataToImport
)

fun prepareBackupForImport(
    backup: EmberrBackupData,
    choice: BackupContentChoice,
    localCategoryIdByBackupId: Map<String, String>,
    localPersonNoteIds: Set<String>,
    liveLocalEventUpdatedAtById: Map<String, Long>,
    now: Long,
    newId: () -> String
): PreparedBackupImport {
    val spaces = backup.spaces.filter { it.spaceId in choice.spaceIds && !it.isDeleted }
    val spaceIds = spaces.mapTo(HashSet()) { it.spaceId }
    val accountNotes = accountNotesIn(backup, localPersonNoteIds)
    val notes = backup.notes.filter { it.spaceId in spaceIds && it.trashedAt == null && it.noteId !in accountNotes.noteIds }
    val noteIds = notes.mapTo(HashSet()) { it.noteId }
    val blocks = backup.blocks
        .filter { it.noteId in noteIds && !it.isDeleted }
        .mapNotNull { block -> blockJsonOrNull(block.blockDataJson)?.let { blockJson -> block to blockJson } }
    val folders = backup.folders.filter { it.spaceId in spaceIds && !it.isDeleted }
    val folderIds = folders.mapTo(HashSet()) { it.folderId }
    val propertyTags = backup.propertyTags.filter { it.spaceId in spaceIds && !it.isDeleted }
    val customProperties = backup.customProperties.filter { it.spaceId in spaceIds && !it.isDeleted }

    val accountBlocksByNoteId = backup.blocks
        .filter { !it.isDeleted && it.noteId in accountNotes.noteIds }
        .mapNotNull { block -> blockJsonOrNull(block.blockDataJson)?.let { blockJson -> block to blockJson } }
        .sortedWith(compareBy(byPositionThenBlockId) { (block, _) -> block })
        .groupBy { (block, _) -> block.noteId }
    fun accountBlocksOf(noteId: String, keepsBlock: (isCheckbox: Boolean) -> Boolean) =
        accountBlocksByNoteId[noteId].orEmpty().filter { (_, blockJson) -> keepsBlock(blockJson.isCheckbox()) }

    val notesToMerge = mutableListOf<NoteMetadataEntity>()
    val blocksToMerge = mutableListOf<Pair<NoteBlockEntity, JsonObject>>()
    fun addNoteToMerge(note: NoteMetadataEntity, noteBlocks: List<Pair<NoteBlockEntity, JsonObject>>) {
        if (noteBlocks.isEmpty()) return
        notesToMerge += note
        blocksToMerge += noteBlocks
    }
    for (dailyNote in accountNotes.dailyNotes) {
        val noteBlocks = if (dailyNote.dateString == PINNED_BLOCKS_DATE_STRING) {
            if (choice.includesDailyNotes) accountBlocksOf(dailyNote.noteId) { true } else emptyList()
        } else {
            accountBlocksOf(dailyNote.noteId) { isCheckbox -> if (isCheckbox) choice.includesCalendar else choice.includesDailyNotes }
        }
        addNoteToMerge(dailyNote, noteBlocks)
    }
    val tasksInbox = accountNotes.tasksInbox
    if (choice.includesCalendar && tasksInbox != null) addNoteToMerge(tasksInbox, accountBlocksOf(tasksInbox.noteId) { true })
    val subNotes = (if (choice.includesDailyNotes) accountNotes.subNotes else emptyList()) +
            (if (choice.includesCalendar) accountNotes.peopleToImport else emptyList())
    val subNoteIds = subNotes.mapTo(HashSet()) { it.noteId }
    val subNoteBlocks = subNotes.flatMap { subNote -> accountBlocksOf(subNote.noteId) { true } }

    val databaseIds = (blocks + blocksToMerge + subNoteBlocks).mapNotNull { (_, blockJson) -> ownDatabaseIdOf(blockJson) } +
            (notes + subNotes).mapNotNull { it.databaseId }
    val rewriter = IdRewriter(
        oldIds = spaceIds + noteIds + folderIds + propertyTags.map { it.tagId } + customProperties.map { it.propertyId } +
                databaseIds + subNoteIds + notesToMerge.map { it.noteId }.filter { it != ACCOUNT_TASKS_INBOX_NOTE_ID },
        newId = newId
    )

    val personNoteIdsAfterImport = localPersonNoteIds +
            subNotes.filter { it.kind == NoteKind.PERSON }.map { rewriter.rewrite(it.noteId) }
    fun importedPersonLinks(personNoteIdsText: String): String =
        personNoteIdsText.split(",")
            .filter { it.isNotBlank() }
            .map(rewriter::rewrite)
            .filter { it in personNoteIdsAfterImport }
            .joinToString(",")

    val newBlockIdsByOldBlockId = HashMap<String, String>()
    fun importedBlock(block: NoteBlockEntity, blockJson: JsonObject): NoteBlockEntity {
        val isImportedCalendarBlock = block.blockId.startsWith(IMPORTED_EVENT_ID_PREFIX)
        val newBlockId = if (isImportedCalendarBlock) {
            IMPORTED_EVENT_ID_PREFIX + newId()
        } else {
            rewriter.rewrite(block.blockId).takeIf { it != block.blockId } ?: newId()
        }
        newBlockIdsByOldBlockId[block.blockId] = newBlockId
        val blockUpdatedAt = if (isImportedCalendarBlock) now else block.updatedAt
        val blockJsonWithNewTimes = if (isImportedCalendarBlock) blockJson + (BLOCK_UPDATED_AT_FIELD to JsonPrimitive(now)) else blockJson
        val blockJsonWithNewId = JsonObject(blockJsonWithNewTimes + ("id" to JsonPrimitive(newBlockId)) - CATEGORY_ID_FIELD)
        val rewrittenBlockJson = Json.parseToJsonElement(rewriter.rewrite(blockJsonWithNewId.toString())).jsonObject
        return NoteBlockEntity(
            blockId = newBlockId,
            noteId = rewriter.rewrite(block.noteId),
            position = block.position,
            movedAt = block.movedAt,
            blockDataJson = rewrittenBlockJson
                .withCategoryIdPointedAtLocal(blockJson.categoryIdOrNull(), localCategoryIdByBackupId)
                .withPersonLinksKeptOnlyFor(personNoteIdsAfterImport)
                .toString(),
            updatedAt = blockUpdatedAt,
            isDeleted = false
        )
    }
    val importedSpaceBlocks = blocks.map { (block, blockJson) -> importedBlock(block, blockJson) }
    val importedBlocksToMerge = blocksToMerge.map { (block, blockJson) -> importedBlock(block, blockJson) }
    val importedSubNoteBlocks = subNoteBlocks.map { (block, blockJson) -> importedBlock(block, blockJson) }

    fun occurrenceChangesFollowing(importedBlocks: List<NoteBlockEntity>): List<TaskOccurrenceChangeEntity> {
        val importedBlockIds = importedBlocks.mapTo(HashSet()) { it.blockId }
        return backup.taskOccurrenceChanges.mapNotNull { occurrenceChange ->
            val newBlockId = newBlockIdsByOldBlockId[occurrenceChange.blockId]?.takeIf { it in importedBlockIds } ?: return@mapNotNull null
            occurrenceChange.copy(
                blockId = newBlockId,
                overrideCategoryId = occurrenceChange.overrideCategoryId?.let { localCategoryIdByBackupId[it] },
                overridePersonNoteIds = occurrenceChange.overridePersonNoteIds?.let(::importedPersonLinks),
                updatedAt = now
            )
        }
    }

    val importedSpaces = EmberrBackupData(
        version = backup.version,
        exportTimestamp = backup.exportTimestamp,
        spaces = spaces.map { space ->
            space.copy(
                spaceId = rewriter.rewrite(space.spaceId),
                displayName = space.displayName + IMPORTED_SPACE_NAME_SUFFIX,
                updatedAt = now
            )
        },
        notes = notes.map { note ->
            note.copy(
                noteId = rewriter.rewrite(note.noteId),
                folderId = note.folderId?.takeIf { it in folderIds }?.let(rewriter::rewrite),
                spaceId = rewriter.rewrite(note.spaceId),
                databaseId = note.databaseId?.let(rewriter::rewrite),
                updatedAt = now,
                selfHostSyncedAt = 0L,
                cloudSyncedAt = 0L
            )
        },
        folders = folders.map { folder ->
            folder.copy(
                folderId = rewriter.rewrite(folder.folderId),
                parentFolderId = folder.parentFolderId?.takeIf { it in folderIds }?.let(rewriter::rewrite),
                spaceId = rewriter.rewrite(folder.spaceId),
                updatedAt = now
            )
        },
        propertyTags = propertyTags.map { tag ->
            tag.copy(
                tagId = rewriter.rewrite(tag.tagId),
                propertyKey = rewriter.rewrite(tag.propertyKey),
                spaceId = rewriter.rewrite(tag.spaceId),
                updatedAt = now
            )
        },
        customProperties = customProperties.map { property ->
            property.copy(
                propertyId = rewriter.rewrite(property.propertyId),
                spaceId = rewriter.rewrite(property.spaceId),
                updatedAt = now
            )
        },
        blocks = importedSpaceBlocks,
        taskOccurrenceChanges = occurrenceChangesFollowing(importedSpaceBlocks),
        canvasNodes = backup.canvasNodes
            .filter { it.noteId in noteIds && !it.isDeleted }
            .map { node -> node.copy(noteId = rewriter.rewrite(node.noteId)) },
        canvasEdges = backup.canvasEdges
            .filter { it.noteId in noteIds && !it.isDeleted }
            .map { edge -> edge.copy(noteId = rewriter.rewrite(edge.noteId)) },
        canvasStrokes = backup.canvasStrokes
            .filter { it.noteId in noteIds && !it.isDeleted }
            .map { stroke -> stroke.copy(noteId = rewriter.rewrite(stroke.noteId)) }
    )

    fun keepsItsId(event: CalendarEventEntity) = event.eventId.startsWith(IMPORTED_EVENT_ID_PREFIX)
    fun liveLocalCalendarFileCopyStays(event: CalendarEventEntity): Boolean {
        val localUpdatedAt = liveLocalEventUpdatedAtById[event.eventId] ?: return false
        return keepsItsId(event) && localUpdatedAt >= event.updatedAt
    }
    val eventsToImport = if (choice.includesCalendar) {
        backup.calendarEvents.filter { event -> !event.isDeleted && !liveLocalCalendarFileCopyStays(event) }
    } else {
        emptyList()
    }
    val newEventIdsByOldEventId = eventsToImport.associate { event -> event.eventId to if (keepsItsId(event)) event.eventId else newId() }
    val importedEvents = eventsToImport.map { event ->
        event.copy(
            eventId = newEventIdsByOldEventId.getValue(event.eventId),
            categoryId = event.categoryId?.let { categoryId -> localCategoryIdByBackupId[categoryId] ?: categoryId },
            personNoteIds = event.personNoteIds?.let(::importedPersonLinks),
            updatedAt = now
        )
    }
    val importedEventChanges = backup.calendarEventChanges.mapNotNull { change ->
        val newEventId = newEventIdsByOldEventId[change.eventId]
        if (newEventId == null || change.isDeleted) return@mapNotNull null
        change.copy(
            eventId = newEventId,
            overrideCategoryId = change.overrideCategoryId?.let { localCategoryIdByBackupId[it] },
            overridePersonNoteIds = change.overridePersonNoteIds?.let(::importedPersonLinks),
            updatedAt = now
        )
    }

    val importedAccountData = AccountDataToImport(
        notesToMerge = notesToMerge.map { note ->
            note.copy(
                noteId = rewriter.rewrite(note.noteId),
                spaceId = ACCOUNT_SPACE_ID,
                folderId = null,
                updatedAt = now,
                selfHostSyncedAt = 0L,
                cloudSyncedAt = 0L,
                filePath = ""
            )
        },
        blocksToMerge = importedBlocksToMerge,
        subNotes = subNotes.map { subNote ->
            subNote.copy(
                noteId = rewriter.rewrite(subNote.noteId),
                spaceId = ACCOUNT_SPACE_ID,
                folderId = null,
                databaseId = subNote.databaseId?.let(rewriter::rewrite),
                updatedAt = now,
                selfHostSyncedAt = 0L,
                cloudSyncedAt = 0L
            )
        },
        subNoteBlocks = importedSubNoteBlocks,
        canvasNodes = backup.canvasNodes
            .filter { it.noteId in subNoteIds && !it.isDeleted }
            .map { node -> node.copy(noteId = rewriter.rewrite(node.noteId)) },
        canvasEdges = backup.canvasEdges
            .filter { it.noteId in subNoteIds && !it.isDeleted }
            .map { edge -> edge.copy(noteId = rewriter.rewrite(edge.noteId)) },
        canvasStrokes = backup.canvasStrokes
            .filter { it.noteId in subNoteIds && !it.isDeleted }
            .map { stroke -> stroke.copy(noteId = rewriter.rewrite(stroke.noteId)) },
        taskOccurrenceChanges = occurrenceChangesFollowing(importedBlocksToMerge + importedSubNoteBlocks),
        calendarEvents = importedEvents,
        calendarEventChanges = importedEventChanges
    )

    return PreparedBackupImport(importedSpaces, importedAccountData)
}

private class IdRewriter(oldIds: Collection<String>, newId: () -> String) {

    private val newIdsByOldId = mutableMapOf<String, String>()
    private val oldIdPattern: Regex

    init {
        oldIds.flatMap { oldId -> uuidInText.findAll(oldId).map { it.value } }
            .forEach { uuid -> newIdsByOldId.getOrPut(uuid, newId) }

        val idsWithoutUuid = oldIds.filterNot { uuidInText.containsMatchIn(it) }.toSet()
        val baseIdsWithoutUuid = idsWithoutUuid.filter { id ->
            idsWithoutUuid.none { other -> other != id && wholeIdPattern(Regex.escape(other)).containsMatchIn(id) }
        }
        baseIdsWithoutUuid.forEach { baseId -> newIdsByOldId.getOrPut(baseId, newId) }

        val baseIdAlternatives = baseIdsWithoutUuid.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
        oldIdPattern = if (baseIdAlternatives.isEmpty()) {
            uuidInText
        } else {
            Regex("${wholeIdPattern(baseIdAlternatives).pattern}|${uuidInText.pattern}")
        }
    }

    private fun wholeIdPattern(alternatives: String): Regex =
        Regex("(?<![^\"\\-_:])(?:$alternatives)(?![^\"\\-_:])")

    fun rewrite(text: String): String =
        oldIdPattern.replace(text) { match -> newIdsByOldId[match.value] ?: match.value }
}

private fun blockJsonOrNull(blockDataJson: String): JsonObject? =
    try {
        Json.parseToJsonElement(blockDataJson).jsonObject
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

private fun ownDatabaseIdOf(blockJson: JsonObject): String? {
    val blockType = (blockJson["type"] as? JsonPrimitive)?.contentOrNull
    val isLinkedDatabase = (blockJson["isLinkedDatabase"] as? JsonPrimitive)?.booleanOrNull == true
    if (blockType != "database" || isLinkedDatabase) return null
    return (blockJson["databaseId"] as? JsonPrimitive)?.contentOrNull
}

private const val CATEGORY_ID_FIELD = "categoryId"
private const val BLOCK_UPDATED_AT_FIELD = "updatedAt"
private const val CHECKBOX_BLOCK_TYPE = "checkbox"
private const val PERSON_NOTE_IDS_FIELD = "personNoteIds"

private fun JsonObject.isCheckbox(): Boolean = (this["type"] as? JsonPrimitive)?.contentOrNull == CHECKBOX_BLOCK_TYPE

private fun JsonObject.categoryIdOrNull(): String? = (this[CATEGORY_ID_FIELD] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.withPersonLinksKeptOnlyFor(personNoteIds: Set<String>): JsonObject {
    val personLinks = this[PERSON_NOTE_IDS_FIELD] as? JsonArray ?: return this
    val keptLinks = personLinks.filter { link -> (link as? JsonPrimitive)?.contentOrNull in personNoteIds }
    return JsonObject(this + (PERSON_NOTE_IDS_FIELD to JsonArray(keptLinks)))
}

private fun JsonObject.withCategoryIdPointedAtLocal(backupCategoryId: String?, localCategoryIdByBackupId: Map<String, String>): JsonObject {
    if (backupCategoryId == null) return this
    val localCategoryId = localCategoryIdByBackupId[backupCategoryId] ?: backupCategoryId
    return JsonObject(this + (CATEGORY_ID_FIELD to JsonPrimitive(localCategoryId)))
}

class CategoriesToImport(
    val localCategoryIdByBackupId: Map<String, String>,
    val newCategories: List<CategoryEntity>
)

fun resolveCategoriesForImport(
    backupCategories: List<CategoryEntity>,
    localCategoriesIncludingDeleted: List<CategoryEntity>,
    now: Long,
    newId: () -> String
): CategoriesToImport {
    val oldestFirst = compareBy<CategoryEntity> { it.createdAt }.thenBy { it.categoryId }
    val localCategoryById = localCategoriesIncludingDeleted.associateBy { it.categoryId }
    val liveCategoryIdByName = localCategoriesIncludingDeleted
        .filter { !it.isDeleted && it.categoryId != BIRTHDAYS_CATEGORY_ID }
        .groupBy { categoryNameKey(it.name) }
        .mapValuesTo(HashMap()) { (_, sameNamed) -> sameNamed.minWith(oldestFirst).categoryId }

    val localCategoryIdByBackupId = HashMap<String, String>()
    val newCategories = mutableListOf<CategoryEntity>()
    for (backupCategory in backupCategories.filter { !it.isDeleted }.sortedWith(oldestFirst)) {
        if (backupCategory.categoryId == BIRTHDAYS_CATEGORY_ID) {
            if (localCategoryById[BIRTHDAYS_CATEGORY_ID] == null) {
                newCategories += backupCategory.copy(spaceId = ACCOUNT_SPACE_ID, updatedAt = now)
            }
            localCategoryIdByBackupId[BIRTHDAYS_CATEGORY_ID] = BIRTHDAYS_CATEGORY_ID
            continue
        }
        val localCategory = localCategoryById[backupCategory.categoryId]
        val nameKey = categoryNameKey(backupCategory.name)
        localCategoryIdByBackupId[backupCategory.categoryId] = when {
            localCategory != null && !localCategory.isDeleted -> localCategory.categoryId
            else -> liveCategoryIdByName[nameKey] ?: run {
                val categoryId = if (localCategory == null) backupCategory.categoryId else newId()
                newCategories += backupCategory.copy(categoryId = categoryId, spaceId = ACCOUNT_SPACE_ID, updatedAt = now)
                liveCategoryIdByName[nameKey] = categoryId
                categoryId
            }
        }
    }
    return CategoriesToImport(localCategoryIdByBackupId, newCategories)
}

private fun categoryNameKey(name: String): String = name.trim().lowercase()

class AccountDataToImport(
    val notesToMerge: List<NoteMetadataEntity>,
    val blocksToMerge: List<NoteBlockEntity>,
    val subNotes: List<NoteMetadataEntity>,
    val subNoteBlocks: List<NoteBlockEntity>,
    val canvasNodes: List<CanvasNodeEntity>,
    val canvasEdges: List<CanvasEdgeEntity>,
    val canvasStrokes: List<CanvasStrokeEntity>,
    val taskOccurrenceChanges: List<TaskOccurrenceChangeEntity>,
    val calendarEvents: List<CalendarEventEntity>,
    val calendarEventChanges: List<CalendarEventChangeEntity>
)

class AccountContentInBackup(val hasDailyNotes: Boolean, val hasCalendar: Boolean)

fun accountContentIn(backup: EmberrBackupData): AccountContentInBackup {
    val accountNotes = accountNotesIn(backup)
    val pinnedBlocksNoteIds = accountNotes.dailyNotes.filter { it.dateString == PINNED_BLOCKS_DATE_STRING }.mapTo(HashSet()) { it.noteId }
    val datedDailyNoteIds = accountNotes.dailyNotes.mapTo(HashSet()) { it.noteId } - pinnedBlocksNoteIds
    var hasDailyNotes = accountNotes.subNotes.isNotEmpty()
    var hasCalendar = accountNotes.people.isNotEmpty() || backup.calendarEvents.any { !it.isDeleted }
    for (block in backup.blocks) {
        if (hasDailyNotes && hasCalendar) break
        if (block.isDeleted) continue
        val isInTasksInbox = block.noteId == accountNotes.tasksInbox?.noteId
        if (block.noteId !in pinnedBlocksNoteIds && block.noteId !in datedDailyNoteIds && !isInTasksInbox) continue
        val blockJson = blockJsonOrNull(block.blockDataJson) ?: continue
        when {
            isInTasksInbox -> hasCalendar = true
            block.noteId in pinnedBlocksNoteIds -> hasDailyNotes = true
            blockJson.isCheckbox() -> hasCalendar = true
            else -> hasDailyNotes = true
        }
    }
    return AccountContentInBackup(hasDailyNotes, hasCalendar)
}

private class AccountNotesInBackup(
    val dailyNotes: List<NoteMetadataEntity>,
    val tasksInbox: NoteMetadataEntity?,
    val subNotes: List<NoteMetadataEntity>,
    val people: List<NoteMetadataEntity>,
    val peopleToImport: List<NoteMetadataEntity>
) {
    val noteIds: Set<String> = (dailyNotes + listOfNotNull(tasksInbox) + subNotes + people).mapTo(HashSet()) { it.noteId }
}

private sealed interface SubNoteGroup {
    data class SingleNote(val noteId: String) : SubNoteGroup
    data class Database(val databaseId: String) : SubNoteGroup
}

/** Finds the notes in a backup that belong to no single space, such as daily pages, people and their sub notes. */
private fun accountNotesIn(backup: EmberrBackupData, localPersonNoteIds: Set<String> = emptySet()): AccountNotesInBackup {
    val liveNotes = backup.notes.filter { it.trashedAt == null }
    val liveNoteById = liveNotes.associateBy { it.noteId }
    val dailyNotes = liveNotes
        .filter { it.isDaily && it.dateString != null }
        .sortedWith(compareBy<NoteMetadataEntity> { it.createdAt }.thenBy { it.noteId })
    val tasksInbox = liveNoteById[ACCOUNT_TASKS_INBOX_NOTE_ID]
    val accountNoteIds = (dailyNotes + listOfNotNull(tasksInbox) + liveNotes.filter { it.spaceId == ACCOUNT_SPACE_ID })
        .mapTo(HashSet()) { it.noteId }

    fun groupHolding(noteId: String): SubNoteGroup? {
        val note = liveNoteById[noteId] ?: return null
        return when {
            !note.isSubNote || note.kind == NoteKind.DATABASE -> null
            note.databaseId != null -> SubNoteGroup.Database(note.databaseId)
            else -> SubNoteGroup.SingleNote(noteId)
        }
    }

    val hostNoteIdsByGroup = backup.blocks
        .filter { !it.isDeleted && it.noteId in liveNoteById && SUB_NOTE_POINTER_FIELDS.any { field -> field in it.blockDataJson } }
        .mapNotNull { entity ->
            val group = when (val block = decodeBlockOrNull(entity.blockDataJson)?.takeUnless { it.isDeleted }) {
                is CanvasBlock -> groupHolding(block.canvasNoteId)
                is LinkedNoteBlock -> groupHolding(block.linkedNoteId)
                is WatchlistBlock, is ReadingListBlock -> block.hiddenListNoteIdOrNull()?.let(::groupHolding)
                is DatabaseBlock -> if (block.holdsSharedSettings) null else SubNoteGroup.Database(block.databaseId)
                else -> null
            }
            group?.let { it to entity.noteId }
        }
        .groupBy({ it.first }, { it.second })

    fun membersOf(group: SubNoteGroup): List<NoteMetadataEntity> = when (group) {
        is SubNoteGroup.SingleNote -> listOfNotNull(liveNoteById[group.noteId])
        is SubNoteGroup.Database -> liveNotes.filter { it.noteId == databaseNoteId(group.databaseId) || it.databaseId == group.databaseId }
    }

    do {
        var foundAnotherGroup = false
        for ((group, hostNoteIds) in hostNoteIdsByGroup) {
            val members = membersOf(group)
            if (members.isEmpty() || members.any { !it.isSubNote }) continue
            val memberIds = members.mapTo(HashSet()) { it.noteId }
            if (memberIds.all { it in accountNoteIds }) continue
            if (hostNoteIds.none { it in accountNoteIds }) continue
            if (hostNoteIds.any { it !in memberIds && it !in accountNoteIds }) continue
            accountNoteIds += memberIds
            foundAnotherGroup = true
        }
    } while (foundAnotherGroup)

    fun accountNoteIdsReachedFrom(startNoteIds: Set<String>): Set<String> {
        val reachedNoteIds = HashSet(startNoteIds)
        do {
            var reachedAnotherGroup = false
            for ((group, hostNoteIds) in hostNoteIdsByGroup) {
                if (hostNoteIds.none { it in reachedNoteIds }) continue
                val memberIds = membersOf(group).mapTo(HashSet()) { it.noteId }
                if (memberIds.any { it !in accountNoteIds } || reachedNoteIds.containsAll(memberIds)) continue
                reachedNoteIds += memberIds
                reachedAnotherGroup = true
            }
        } while (reachedAnotherGroup)
        return reachedNoteIds
    }

    val personNoteIds = liveNotes
        .filter { it.kind == NoteKind.PERSON && it.spaceId == ACCOUNT_SPACE_ID }
        .mapTo(HashSet()) { it.noteId }
    val peopleNoteIds = accountNoteIdsReachedFrom(personNoteIds)
    val peopleToImportNoteIds = accountNoteIdsReachedFrom(personNoteIds - localPersonNoteIds)
    val accountSubNotes = liveNotes.filter { it.noteId in accountNoteIds && !it.isDaily && it.noteId != ACCOUNT_TASKS_INBOX_NOTE_ID }

    return AccountNotesInBackup(
        dailyNotes = dailyNotes,
        tasksInbox = tasksInbox,
        subNotes = accountSubNotes.filter { it.noteId !in peopleNoteIds },
        people = accountSubNotes.filter { it.noteId in peopleNoteIds },
        peopleToImport = accountSubNotes.filter { it.noteId in peopleToImportNoteIds }
    )
}

internal fun noteIdsOfPeopleAndTheirSubNotes(backup: EmberrBackupData): Set<String> =
    accountNotesIn(backup).people.mapTo(HashSet()) { it.noteId }

private val SUB_NOTE_POINTER_FIELDS = listOf("canvasNoteId", "linkedNoteId", "databaseId") + HIDDEN_LIST_NOTE_ID_FIELDS
