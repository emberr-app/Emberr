// A fake Emberr Cloud server for tests: it keeps items and uploaded files in memory and answers the batch endpoints.
package com.emberr.domain.cloud.sync

import com.emberr.domain.cloud.api.BatchCommitItemJson
import com.emberr.domain.cloud.api.BatchCommitResultJson
import com.emberr.domain.cloud.api.BatchUploadUrlResultJson
import com.emberr.domain.cloud.api.BatchUploadUrlsRequest
import com.emberr.domain.cloud.api.BatchUploadUrlsResponse
import com.emberr.domain.cloud.api.CloudRemoteItem
import com.emberr.domain.cloud.api.CommitItemsRequest
import com.emberr.domain.cloud.api.CommitItemsResponse
import com.emberr.domain.cloud.api.ItemJson
import com.emberr.domain.cloud.api.RevisionResponse
import com.emberr.domain.cloud.api.cloudApiJson
import com.emberr.domain.cloud.api.toCloudRemoteItem
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

private const val STORAGE_HOST = "storage.test"
private const val STORAGE_FULL_CODE = "STORAGE_LIMIT_EXCEEDED"

/** Where an item is saved; the same item id can be in several spaces. */
private data class SavedItemPlace(val spaceRef: Long, val itemId: String)

/** Saves every item sent at the right revision, except the ones a test marks as refused or failing. */
internal class FakeCloudServer {

    val requestsSent: MutableList<String> = Collections.synchronizedList(mutableListOf())
    val committedBatches = mutableListOf<List<BatchCommitItemJson>>()
    val itemIdsRefusedAnUploadUrl = mutableSetOf<String>()
    val itemIdsRefusedAtCommit = mutableSetOf<String>()
    val itemIdsWhoseUploadFails = mutableSetOf<String>()
    var beforeFileIsStored: suspend () -> Unit = {}

    private val itemsByPlace = mutableMapOf<SavedItemPlace, ItemJson>()
    private val filesByObjectKey = ConcurrentHashMap<String, ByteArray>()
    private var latestRevision = 0L
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    /** Answers both the API's and the file storage's addresses. */
    val engine = MockEngine { request ->
        requestsSent += "${request.method.value} ${request.url.host}${request.url.encodedPath}"
        if (request.url.host == STORAGE_HOST) answerStorage(request) else answerApi(request)
    }

    /** Stores an uploaded file, fails the upload if a test asked for that, or hands a stored file back. */
    private suspend fun MockRequestHandleScope.answerStorage(request: HttpRequestData): HttpResponseData {
        val path = request.url.encodedPath
        val objectKey = path.removePrefix("/")
        if (request.method != HttpMethod.Put) return respond(filesByObjectKey.getValue(objectKey), HttpStatusCode.OK)
        if (itemIdOfFile(path) in itemIdsWhoseUploadFails) return respond("", HttpStatusCode.InternalServerError)
        beforeFileIsStored()
        filesByObjectKey[objectKey] = request.body.toByteArray()
        return respond("", HttpStatusCode.OK)
    }

    /** Answers a request for upload links, a batch commit or a deletion. */
    private suspend fun MockRequestHandleScope.answerApi(request: HttpRequestData): HttpResponseData {
        val path = request.url.encodedPath
        return when {
            path.endsWith("/upload-urls") -> {
                val body = cloudApiJson.decodeFromString<BatchUploadUrlsRequest>(request.body.toByteArray().decodeToString())
                val answer = BatchUploadUrlsResponse(body.items.map { item -> uploadUrlFor(item.itemId) })
                respondJson(cloudApiJson.encodeToString(BatchUploadUrlsResponse.serializer(), answer))
            }
            path.endsWith("/items") -> {
                val body = cloudApiJson.decodeFromString<CommitItemsRequest>(request.body.toByteArray().decodeToString())
                committedBatches += body.items
                val answer = CommitItemsResponse(body.items.map { item -> commit(spaceRefOf(path), item) })
                respondJson(cloudApiJson.encodeToString(CommitItemsResponse.serializer(), answer))
            }
            request.method == HttpMethod.Delete -> {
                val answer = RevisionResponse(delete(SavedItemPlace(spaceRefOf(path), path.substringAfterLast("/"))))
                respondJson(cloudApiJson.encodeToString(RevisionResponse.serializer(), answer))
            }
            else -> error("The fake server does not know ${request.method.value} $path")
        }
    }

    /** Sends JSON text as a successful answer. */
    private fun MockRequestHandleScope.respondJson(json: String): HttpResponseData =
        respond(json, HttpStatusCode.OK, jsonHeaders)

    /** The saved item as another device would pull it. */
    fun savedItem(itemId: String, spaceRef: Long = TEST_SPACE_REF): CloudRemoteItem =
        itemsByPlace.getValue(SavedItemPlace(spaceRef, itemId)).toCloudRemoteItem()

    /** Reads the space from an API address such as /v1/spaces/2/items. */
    private fun spaceRefOf(path: String): Long = path.substringAfter("/spaces/").substringBefore("/").toLong()

    /** Reads the item id back from a file's address, which ends in a dash and a number. */
    private fun itemIdOfFile(path: String): String = path.removePrefix("/").substringBeforeLast("-")

    /** Hands out a link under a new object key, or refuses it for full storage. */
    private fun uploadUrlFor(itemId: String): BatchUploadUrlResultJson {
        if (itemId in itemIdsRefusedAnUploadUrl) return BatchUploadUrlResultJson(itemId, code = STORAGE_FULL_CODE)
        val objectKey = "$itemId-${requestsSent.size}"
        return BatchUploadUrlResultJson(itemId, objectKey, uploadUrl = "http://$STORAGE_HOST/$objectKey", expiresAt = 1L)
    }

    /** Saves an item only when its base revision is the current one. */
    private fun commit(spaceRef: Long, item: BatchCommitItemJson): BatchCommitResultJson {
        val place = SavedItemPlace(spaceRef, item.itemId)
        val currentItem = itemsByPlace[place]
        if (item.itemId in itemIdsRefusedAtCommit) return BatchCommitResultJson(item.itemId, code = STORAGE_FULL_CODE)
        if (item.baseRevision != (currentItem?.revision ?: 0L)) {
            return BatchCommitResultJson(item.itemId, code = "CONFLICT", item = currentItem)
        }
        latestRevision++
        itemsByPlace[place] = ItemJson(
            itemId = item.itemId,
            itemType = item.itemType,
            payloadVersion = item.payloadVersion,
            parentId = item.parentId,
            encryptedKey = item.encryptedKey,
            encryptedKeyNonce = item.encryptedKeyNonce,
            inlinePayload = item.inlinePayload,
            inlinePayloadNonce = item.inlinePayloadNonce,
            blobNonce = item.blobNonce,
            downloadUrl = item.objectKey?.let { objectKey -> "http://$STORAGE_HOST/$objectKey" },
            revision = latestRevision,
            sizeBytes = item.sizeBytes ?: 0L,
            deleted = false,
            updatedAt = latestRevision
        )
        return BatchCommitResultJson(item.itemId, revision = latestRevision)
    }

    /** Replaces an item with a tombstone, as the real server does, and returns the new revision. */
    private fun delete(place: SavedItemPlace): Long {
        latestRevision++
        val currentItem = itemsByPlace[place]
        if (currentItem != null) {
            itemsByPlace[place] = ItemJson(
                itemId = currentItem.itemId,
                itemType = currentItem.itemType,
                payloadVersion = currentItem.payloadVersion,
                parentId = null,
                encryptedKey = null,
                encryptedKeyNonce = null,
                inlinePayload = null,
                inlinePayloadNonce = null,
                blobNonce = null,
                downloadUrl = null,
                revision = latestRevision,
                sizeBytes = 0L,
                deleted = true,
                updatedAt = latestRevision
            )
        }
        return latestRevision
    }
}
