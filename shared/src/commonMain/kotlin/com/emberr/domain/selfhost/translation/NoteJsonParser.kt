package com.emberr.domain.selfhost.translation

import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.blockposition.positionsForBlocksInOrder
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.people.kindRecognizingPersonNote
import com.emberr.domain.selfhost.sync.PreparedSyncOperations
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

private const val FIRST_NOTE_FORMAT_WITH_BLOCK_POSITIONS = 3

@Serializable
private data class NotePayloadFormat(val schemaVersion: Int = 1)

object NoteJsonParser {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val byDisplayOrderThenBlockId =
        compareBy<NoteBlockPayloadBeforePositions> { it.displayOrder }.thenBy { it.blockId }

    fun parseJsonToDatabaseOperations(jsonString: String): PreparedSyncOperations {
        val payload = try {
            decodePayload(jsonString)
        } catch (cause: Exception) {
            throw NotePayloadSyncException("Failed to decode note payload JSON", cause)
        }

        val dedupedTombstones = payload.tombstones
            .groupBy { it.blockId }
            .map { (_, tombstones) -> tombstones.maxBy { it.deletedAt } }
        val tombstoneIds = dedupedTombstones.map { it.blockId }.toSet()
        val liveBlockIds = payload.blocks.map { it.blockId }.toSet()
        val conflicting = tombstoneIds.intersect(liveBlockIds)
        if (conflicting.isNotEmpty()) {
            throw NotePayloadSyncException("Note ${payload.noteId} has blocks marked both live and deleted: $conflicting")
        }

        val metadataUpsert = NoteMetadataEntity(
            noteId = payload.noteId,
            title = payload.title,
            icon = payload.icon,
            folderId = payload.folderId,
            isDaily = payload.isDaily,
            dateString = payload.dateString,
            createdAt = payload.createdAt,
            updatedAt = payload.updatedAt,
            filePath = "",
            snippet = payload.snippet,
            isFavorite = payload.isFavorite,
            coverImagePath = payload.coverImagePath,
            trashedAt = payload.trashedAt,
            isSubNote = payload.isSubNote,
            showWordCount = payload.showWordCount,
            sortOrder = payload.sortOrder,
            isTemplate = payload.isTemplate,
            spaceId = payload.spaceId,
            kind = kindRecognizingPersonNote(payload.kind, payload.spaceId, payload.blocks.map { it.content }),
            databaseId = payload.databaseId,
            isDatabaseTemplate = payload.isDatabaseTemplate,
            titleUpdatedAt = payload.titleUpdatedAt,
            folderUpdatedAt = payload.folderUpdatedAt,
            iconUpdatedAt = payload.iconUpdatedAt,
            favoriteUpdatedAt = payload.favoriteUpdatedAt,
            coverImageUpdatedAt = payload.coverImageUpdatedAt,
            wordCountUpdatedAt = payload.wordCountUpdatedAt
        )

        val blockUpserts = payload.blocks.map { block ->
            NoteBlockEntity(
                blockId = block.blockId,
                noteId = payload.noteId,
                position = block.position,
                movedAt = block.movedAt,
                blockDataJson = block.content.toDataJson(),
                updatedAt = block.updatedAt,
                isDeleted = false
            )
        }

        return PreparedSyncOperations(
            metadataUpsert = metadataUpsert,
            blockUpserts = blockUpserts,
            blockDeletions = dedupedTombstones,
            embeddedBlocks = payload.embeddedBlocks,
            canvas = CanvasContent(
                nodes = payload.canvasNodes,
                edges = payload.canvasEdges,
                strokes = payload.canvasStrokes
            ).withNoteId(payload.noteId)
        )
    }

    private fun decodePayload(jsonString: String): NotePayload {
        val payloadJson = json.parseToJsonElement(jsonString).jsonObject
        val schemaVersion = json.decodeFromJsonElement(NotePayloadFormat.serializer(), payloadJson).schemaVersion
        if (schemaVersion >= FIRST_NOTE_FORMAT_WITH_BLOCK_POSITIONS) {
            return json.decodeFromJsonElement(NotePayload.serializer(), payloadJson)
        }
        val blocksJson = payloadJson["blocks"] ?: JsonArray(emptyList())
        val blocksBeforePositions = json.decodeFromJsonElement(ListSerializer(NoteBlockPayloadBeforePositions.serializer()), blocksJson)
        val payloadWithoutBlocks = JsonObject(payloadJson - "blocks")
        return json.decodeFromJsonElement(NotePayload.serializer(), payloadWithoutBlocks)
            .copy(blocks = blocksWithPositions(blocksBeforePositions))
    }

    private fun blocksWithPositions(blocksBeforePositions: List<NoteBlockPayloadBeforePositions>): List<NoteBlockPayload> {
        val blocksInOrder = blocksBeforePositions.sortedWith(byDisplayOrderThenBlockId)
        val positionsByBlockId = positionsForBlocksInOrder(blocksInOrder.map { it.blockId })
        return blocksInOrder.map { block ->
            NoteBlockPayload(
                blockId = block.blockId,
                position = positionsByBlockId.getValue(block.blockId),
                movedAt = 0,
                updatedAt = block.updatedAt,
                content = block.content
            )
        }
    }

    private fun JsonElement.toDataJson(): String =
        json.encodeToString(JsonElement.serializer(), this)
}