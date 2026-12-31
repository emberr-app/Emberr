// The exact JSON shapes of Emberr Cloud requests and answers, and their conversion to app models.
package com.emberr.domain.cloud.api

import com.emberr.domain.cloud.crypto.CloudEncryptedBytes
import com.emberr.domain.cloud.keys.CloudAccountKeys
import com.emberr.domain.cloud.keys.CloudItemType
import com.emberr.domain.cloud.keys.CloudPasswordKeys
import com.emberr.domain.cloud.keys.CloudRecoveryKeys
import kotlinx.serialization.Serializable
import kotlin.io.encoding.Base64

@Serializable
internal class EmailCodeRequest(val email: String, val purpose: String)

@Serializable
internal class PasswordParamsResponse(val salt: String, val memLimit: Long, val opsLimit: Int)

@Serializable
internal class AccountKeysJson(
    val salt: String,
    val memLimit: Long,
    val opsLimit: Int,
    val encryptedMasterKey: String,
    val encryptedMasterKeyNonce: String,
    val masterKeyEncryptedWithRecoveryKey: String,
    val masterKeyEncryptedWithRecoveryKeyNonce: String,
    val recoveryKeyEncryptedWithMasterKey: String,
    val recoveryKeyEncryptedWithMasterKeyNonce: String,
    val publicKey: String,
    val encryptedPrivateKey: String,
    val encryptedPrivateKeyNonce: String
)

@Serializable
internal class RecoveryKeysJson(
    val masterKeyEncryptedWithRecoveryKey: String,
    val masterKeyEncryptedWithRecoveryKeyNonce: String,
    val publicKey: String,
    val encryptedPrivateKey: String,
    val encryptedPrivateKeyNonce: String
)

@Serializable
internal class PasswordKeysJson(
    val salt: String,
    val memLimit: Long,
    val opsLimit: Int,
    val encryptedMasterKey: String,
    val encryptedMasterKeyNonce: String
)

@Serializable
internal class SignupRequest(
    val email: String,
    val code: String,
    val deviceName: String,
    val loginKey: String,
    val keys: AccountKeysJson
)

@Serializable
internal class SignupResponse(val token: String)

@Serializable
internal class LoginRequest(val email: String, val loginKey: String, val deviceName: String)

@Serializable
internal class LoginResponse(val token: String, val keys: AccountKeysJson)

@Serializable
internal class RecoverRequest(val email: String, val code: String, val deviceName: String)

@Serializable
internal class RecoverResponse(val encryptedToken: String, val keys: RecoveryKeysJson)

@Serializable
internal class SessionJson(
    val id: String,
    val deviceName: String,
    val createdAt: Long,
    val lastUsedAt: Long,
    val isCurrent: Boolean
)

@Serializable
internal class SessionsResponse(val sessions: List<SessionJson>)

@Serializable
internal class AccountDetailsResponse(
    val email: String,
    val storageUsedBytes: Long,
    val keys: AccountKeysJson,
    val subscription: SubscriptionJson
)

@Serializable
internal class SubscriptionJson(
    val plan: String,
    val storageLimitBytes: Long,
    val expiresAt: Long,
    val cloudCopyRemovedAt: Long? = null
)

@Serializable
internal class DeleteAccountRequest(val loginKey: String, val code: String)

@Serializable
internal class EraseAccountDataRequest(val loginKey: String)

@Serializable
internal class AccountEmailCodeRequest(val purpose: String, val email: String? = null)

@Serializable
internal class ChangeEmailRequest(val email: String, val code: String)

@Serializable
internal class ChangePasswordRequest(
    val loginKey: String,
    val keys: PasswordKeysJson,
    val logOutOtherDevices: Boolean,
    val code: String? = null
)

@Serializable
internal class RegisterSpaceRequest(
    val clientSpaceId: String,
    val kind: String,
    val encryptedKey: String,
    val encryptedKeyNonce: String
)

@Serializable
internal class RegisterSpaceResponse(
    val spaceRef: Long,
    val encryptedKey: String,
    val encryptedKeyNonce: String
)

@Serializable
internal class SpaceJson(
    val spaceRef: Long,
    val clientSpaceId: String,
    val kind: String,
    val latestRevision: Long,
    val encryptedKey: String,
    val encryptedKeyNonce: String
)

@Serializable
internal class SyncStateResponse(val spaces: List<SpaceJson>)

@Serializable
internal class ItemJson(
    val itemId: String,
    val itemType: String,
    val payloadVersion: Int,
    val parentId: String?,
    val encryptedKey: String?,
    val encryptedKeyNonce: String?,
    val inlinePayload: String?,
    val inlinePayloadNonce: String?,
    val blobNonce: String?,
    val downloadUrl: String?,
    val revision: Long,
    val sizeBytes: Long,
    val deleted: Boolean,
    val updatedAt: Long
)

@Serializable
internal class MediaLockJson(
    val mediaId: String,
    val noteId: String,
    val encryptedKey: String?,
    val encryptedKeyNonce: String?,
    val revision: Long,
    val deleted: Boolean,
    val updatedAt: Long
)

@Serializable
internal class ChangesResponse(
    val resyncRequired: Boolean = false,
    val items: List<ItemJson> = emptyList(),
    val mediaLocks: List<MediaLockJson> = emptyList(),
    val latest: Long,
    val hasMore: Boolean = false
)

@Serializable
internal class UploadUrlRequest(val sizeBytes: Long)

@Serializable
internal class UploadUrlResponse(val objectKey: String, val uploadUrl: String, val expiresAt: Long)

@Serializable
internal class CommitInlineItemRequest(
    val baseRevision: Long,
    val itemType: String,
    val payloadVersion: Int,
    val parentId: String? = null,
    val encryptedKey: String? = null,
    val encryptedKeyNonce: String? = null,
    val inlinePayload: String,
    val inlinePayloadNonce: String
)

@Serializable
internal class CommitBlobItemRequest(
    val baseRevision: Long,
    val itemType: String,
    val payloadVersion: Int,
    val parentId: String? = null,
    val encryptedKey: String,
    val encryptedKeyNonce: String,
    val objectKey: String,
    val blobNonce: String,
    val sizeBytes: Long
)

/** The body that asks for the upload links of a batch. */
@Serializable
internal class BatchUploadUrlsRequest(val items: List<BatchUploadUrlJson>)

/** One item of a batch that needs an upload link. */
@Serializable
internal class BatchUploadUrlJson(val itemId: String, val sizeBytes: Long)

/** The answer with one link or refusal per item. */
@Serializable
internal class BatchUploadUrlsResponse(val results: List<BatchUploadUrlResultJson>)

/** An upload link, or the code that says why this item got none. */
@Serializable
internal class BatchUploadUrlResultJson(
    val itemId: String,
    val objectKey: String? = null,
    val uploadUrl: String? = null,
    val expiresAt: Long? = null,
    val code: String? = null
)

/** The body that saves a batch of items. */
@Serializable
internal class CommitItemsRequest(val items: List<BatchCommitItemJson>)

/** One item of a batch, with either the inline payload fields or the blob fields filled in. */
@Serializable
internal data class BatchCommitItemJson(
    val itemId: String,
    val baseRevision: Long,
    val itemType: String,
    val payloadVersion: Int,
    val parentId: String? = null,
    val encryptedKey: String? = null,
    val encryptedKeyNonce: String? = null,
    val inlinePayload: String? = null,
    val inlinePayloadNonce: String? = null,
    val objectKey: String? = null,
    val blobNonce: String? = null,
    val sizeBytes: Long? = null
)

/** The answer with one saved revision or refusal per item. */
@Serializable
internal class CommitItemsResponse(val results: List<BatchCommitResultJson>)

/** An item's new revision, or the code that says why it was refused, with the current item for a conflict. */
@Serializable
internal class BatchCommitResultJson(
    val itemId: String,
    val revision: Long? = null,
    val code: String? = null,
    val item: ItemJson? = null
)

@Serializable
internal class DeleteItemRequest(val baseRevision: Long)

@Serializable
internal class RevisionResponse(val revision: Long)

@Serializable
internal class MediaUploadUrlsRequest(val pieceSizes: List<Long>)

@Serializable
internal class MediaPieceUploadUrlJson(val index: Int, val uploadUrl: String)

@Serializable
internal class MediaUploadUrlsResponse(
    val committed: Boolean,
    val pieces: List<MediaPieceUploadUrlJson>,
    val expiresAt: Long? = null
)

@Serializable
internal class CommitMediaResponse(val sizeBytes: Long)

@Serializable
internal class MediaPieceDownloadUrlJson(val index: Int, val downloadUrl: String, val sizeBytes: Long)

@Serializable
internal class MediaDownloadUrlsResponse(val pieces: List<MediaPieceDownloadUrlJson>, val expiresAt: Long)

@Serializable
internal class AddMediaLockRequest(val encryptedKey: String, val encryptedKeyNonce: String)

@Serializable
internal class ConflictResponse(val item: ItemJson? = null)

@Serializable
internal class ErrorResponse(val code: String)

internal fun ByteArray.toBase64(): String = Base64.Default.encode(this)

internal fun String.fromBase64(): ByteArray = Base64.Default.decode(this)

internal fun CloudAccountKeys.toJson() = AccountKeysJson(
    salt = salt.toBase64(),
    memLimit = memLimit,
    opsLimit = opsLimit,
    encryptedMasterKey = encryptedMasterKey.toBase64(),
    encryptedMasterKeyNonce = encryptedMasterKeyNonce.toBase64(),
    masterKeyEncryptedWithRecoveryKey = masterKeyEncryptedWithRecoveryKey.toBase64(),
    masterKeyEncryptedWithRecoveryKeyNonce = masterKeyEncryptedWithRecoveryKeyNonce.toBase64(),
    recoveryKeyEncryptedWithMasterKey = recoveryKeyEncryptedWithMasterKey.toBase64(),
    recoveryKeyEncryptedWithMasterKeyNonce = recoveryKeyEncryptedWithMasterKeyNonce.toBase64(),
    publicKey = publicKey.toBase64(),
    encryptedPrivateKey = encryptedPrivateKey.toBase64(),
    encryptedPrivateKeyNonce = encryptedPrivateKeyNonce.toBase64()
)

internal fun AccountKeysJson.toCloudAccountKeys() = CloudAccountKeys(
    salt = salt.fromBase64(),
    memLimit = memLimit,
    opsLimit = opsLimit,
    encryptedMasterKey = encryptedMasterKey.fromBase64(),
    encryptedMasterKeyNonce = encryptedMasterKeyNonce.fromBase64(),
    masterKeyEncryptedWithRecoveryKey = masterKeyEncryptedWithRecoveryKey.fromBase64(),
    masterKeyEncryptedWithRecoveryKeyNonce = masterKeyEncryptedWithRecoveryKeyNonce.fromBase64(),
    recoveryKeyEncryptedWithMasterKey = recoveryKeyEncryptedWithMasterKey.fromBase64(),
    recoveryKeyEncryptedWithMasterKeyNonce = recoveryKeyEncryptedWithMasterKeyNonce.fromBase64(),
    publicKey = publicKey.fromBase64(),
    encryptedPrivateKey = encryptedPrivateKey.fromBase64(),
    encryptedPrivateKeyNonce = encryptedPrivateKeyNonce.fromBase64()
)

internal fun RecoveryKeysJson.toCloudRecoveryKeys() = CloudRecoveryKeys(
    masterKeyEncryptedWithRecoveryKey = masterKeyEncryptedWithRecoveryKey.fromBase64(),
    masterKeyEncryptedWithRecoveryKeyNonce = masterKeyEncryptedWithRecoveryKeyNonce.fromBase64(),
    publicKey = publicKey.fromBase64(),
    encryptedPrivateKey = encryptedPrivateKey.fromBase64(),
    encryptedPrivateKeyNonce = encryptedPrivateKeyNonce.fromBase64()
)

internal fun CloudPasswordKeys.toJson() = PasswordKeysJson(
    salt = salt.toBase64(),
    memLimit = memLimit,
    opsLimit = opsLimit,
    encryptedMasterKey = encryptedMasterKey.toBase64(),
    encryptedMasterKeyNonce = encryptedMasterKeyNonce.toBase64()
)

internal fun SessionJson.toCloudSession() = CloudSession(
    id = id,
    deviceName = deviceName,
    createdAtMicroseconds = createdAt,
    lastUsedAtMicroseconds = lastUsedAt,
    isCurrent = isCurrent
)

internal fun SpaceJson.toCloudRemoteSpace() = CloudRemoteSpace(
    spaceRef = spaceRef,
    clientSpaceId = clientSpaceId,
    kind = CloudSpaceKind.entries.firstOrNull { it.wireValue == kind },
    latestRevision = latestRevision,
    lockedSpaceKey = CloudEncryptedBytes(encryptedKey.fromBase64(), encryptedKeyNonce.fromBase64())
)

internal fun ItemJson.toCloudRemoteItem() = CloudRemoteItem(
    itemId = itemId,
    itemType = CloudItemType.entries.firstOrNull { it.name == itemType },
    payloadVersion = payloadVersion,
    parentId = parentId,
    lockedKey = encryptedBytesOrNull(encryptedKey, encryptedKeyNonce),
    inlinePayload = encryptedBytesOrNull(inlinePayload, inlinePayloadNonce),
    blobNonce = blobNonce?.fromBase64(),
    downloadUrl = downloadUrl,
    revision = revision,
    sizeBytes = sizeBytes,
    deleted = deleted,
    updatedAtMicroseconds = updatedAt
)

/** Fills in the inline or the blob fields, whichever the item's content needs. */
internal fun CloudItemToCommit.toJson(): BatchCommitItemJson {
    val itemWithoutContent = BatchCommitItemJson(
        itemId = itemId,
        baseRevision = baseRevision,
        itemType = itemType.name,
        payloadVersion = payloadVersion,
        parentId = parentId,
        encryptedKey = lockedKey?.cipherText?.toBase64(),
        encryptedKeyNonce = lockedKey?.nonce?.toBase64()
    )
    return when (content) {
        is CloudCommitContent.Inline -> itemWithoutContent.copy(
            inlinePayload = content.encryptedPayload.cipherText.toBase64(),
            inlinePayloadNonce = content.encryptedPayload.nonce.toBase64()
        )
        is CloudCommitContent.Blob -> itemWithoutContent.copy(
            objectKey = content.objectKey,
            blobNonce = content.nonce.toBase64(),
            sizeBytes = content.sizeBytes
        )
    }
}

/** Reads one link of a batch; an item the server left out or half answered counts as refused. */
internal fun BatchUploadUrlResultJson?.toUploadUrlResult(httpStatus: Int): CloudBatchUploadUrlResult {
    if (this == null || objectKey == null || uploadUrl == null || expiresAt == null) {
        return CloudBatchUploadUrlResult.Refused(CloudApiException(cloudApiErrorCodeOf(this?.code), httpStatus))
    }
    return CloudBatchUploadUrlResult.HandedOut(CloudUploadUrl(objectKey, uploadUrl, expiresAt))
}

/** Reads one commit of a batch; an item the server left out counts as refused. */
internal fun BatchCommitResultJson?.toCommitResult(httpStatus: Int): CloudBatchCommitResult {
    val savedRevision = this?.revision
    val errorCode = cloudApiErrorCodeOf(this?.code)
    return when {
        savedRevision != null -> CloudBatchCommitResult.Saved(savedRevision)
        errorCode == CloudApiErrorCode.CONFLICT -> CloudBatchCommitResult.Conflict(this?.item?.toCloudRemoteItem())
        else -> CloudBatchCommitResult.Refused(CloudApiException(errorCode, httpStatus))
    }
}

/** The app's error code for a server code; one this app doesn't know is UNKNOWN. */
internal fun cloudApiErrorCodeOf(serverCode: String?): CloudApiErrorCode =
    CloudApiErrorCode.entries.firstOrNull { it.name == serverCode } ?: CloudApiErrorCode.UNKNOWN

internal fun MediaLockJson.toCloudRemoteMediaLock() = CloudRemoteMediaLock(
    mediaId = mediaId,
    noteId = noteId,
    lockedKey = encryptedBytesOrNull(encryptedKey, encryptedKeyNonce),
    revision = revision,
    deleted = deleted,
    updatedAtMicroseconds = updatedAt
)

private fun encryptedBytesOrNull(cipherText: String?, nonce: String?): CloudEncryptedBytes? =
    if (cipherText == null || nonce == null) null else CloudEncryptedBytes(cipherText.fromBase64(), nonce.fromBase64())
