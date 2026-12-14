package com.emberr.domain.repository

import com.emberr.data.local.room.dao.BlockDao
import com.emberr.domain.database.holdsSharedSettings
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteBlockSerializer
import kotlinx.serialization.json.Json

internal val storedBlockJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

internal fun decodeStoredBlockOrNull(blockDataJson: String): NoteBlock? =
    try {
        storedBlockJson.decodeFromString(NoteBlockSerializer, blockDataJson)
    } catch (_: Exception) {
        null
    }

internal fun NoteBlock.shownDatabaseIdOrNull(): String? = (this as? DatabaseBlock)?.takeUnless { it.holdsSharedSettings }?.databaseId

internal suspend fun BlockDao.noteIdsShowingDatabase(databaseId: String): List<String> =
    findBlocksContainingIncludingDeleted("\"databaseId\":\"$databaseId\"")
        .filter { entity ->
            if (entity.isDeleted) return@filter false
            val view = decodeStoredBlockOrNull(entity.blockDataJson) as? DatabaseBlock ?: return@filter false
            view.databaseId == databaseId && !view.holdsSharedSettings && !view.isDeleted
        }
        .map { it.noteId }
        .distinct()

internal suspend fun BlockDao.noteIdsContainingCanvas(canvasNoteId: String): List<String> =
    findBlocksContainingIncludingDeleted(canvasNoteId)
        .filter { !it.isDeleted && it.noteId != canvasNoteId }
        .map { it.noteId }
        .distinct()
