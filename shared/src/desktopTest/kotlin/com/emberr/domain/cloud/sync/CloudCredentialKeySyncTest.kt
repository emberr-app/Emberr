// Checks that credential keys synced through Emberr Cloud are only ever added, on the server and on each device.
package com.emberr.domain.cloud.sync

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.emberr.core.security.AesGcmEncryptionManager
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.domain.cloud.api.ChangesResponse
import com.emberr.domain.cloud.api.CloudApiClient
import com.emberr.domain.cloud.api.CloudRemoteItem
import com.emberr.domain.cloud.api.CommitInlineItemRequest
import com.emberr.domain.cloud.api.ItemJson
import com.emberr.domain.cloud.api.RevisionResponse
import com.emberr.domain.cloud.api.cloudApiJson
import com.emberr.domain.cloud.api.configureForEmberrCloud
import com.emberr.domain.cloud.api.toCloudRemoteItem
import com.emberr.domain.cloud.crypto.CloudCrypto
import com.emberr.domain.cloud.keys.CloudItemKeyManager
import com.emberr.domain.cloud.keys.CloudItemType
import com.emberr.domain.credentials.CredentialKeyIndexEntry
import com.emberr.domain.credentials.CredentialKeyStore
import com.emberr.domain.credentials.CredentialVault
import com.emberr.domain.model.CredentialKey
import com.emberr.domain.selfhost.crypto.Pbkdf2KeyDerivationManager
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val ACCOUNT_SPACE_REF = 1L
private const val ANY_KEY_BYTE: Byte = 7
private val ACCOUNT_KEY = ByteArray(CloudCrypto.KEY_SIZE) { ANY_KEY_BYTE }

/** Syncs test devices against one fake server that holds only the keyring. */
class CloudCredentialKeySyncTest {

    private val server = FakeKeyringServer()
    private val devices = mutableListOf<TestDevice>()

    /** Closes every device's in-memory database. */
    @AfterTest
    fun closeDatabases() {
        devices.forEach { device -> device.appDatabase.close() }
    }

    /** Two devices that each made a key end up with both, whatever the keys' ages. */
    @Test
    fun keysFromTwoDevicesEndUpAsOneListEvenWhenTheOlderKeyArrivesLast() = runTest {
        val laptop = newDevice(credentialKey("laptop", createdAt = 200L))
        val phone = newDevice(credentialKey("phone", createdAt = 100L))

        laptop.sync(pulledItem = null)
        phone.sync(pulledItem = null)
        laptop.sync(pulledItem = server.keyring())

        val bothKeyIds = setOf("laptop", "phone")
        assertEquals(bothKeyIds, laptop.readableKeyIds())
        assertEquals(bothKeyIds, phone.readableKeyIds())
        assertEquals(bothKeyIds, keyIdsOnTheServer())
    }

    /** A locked keychain must not shorten the Cloud's list when a new key is sent. */
    @Test
    fun aDeviceWithUnreadableKeysAddsItsNewKeyWithoutRemovingAnyFromTheCloud() = runTest {
        val laptop = newDevice(credentialKey("first", createdAt = 1L), credentialKey("second", createdAt = 2L))
        laptop.sync(pulledItem = null)
        laptop.keyStore.isLocked = true
        laptop.keyStore.readableWhileLocked = credentialKey("new", createdAt = 3L)
        laptop.restartApp()

        laptop.sync(pulledItem = null)

        assertEquals(setOf("new"), laptop.readableKeyIds())
        assertEquals(setOf("first", "second", "new"), keyIdsOnTheServer())
    }

    /** A failed save is retried, but an answer with another item saves and sends nothing. */
    @Test
    fun keysThatCouldNotBeSavedAreTriedAgainOnlyFromARealKeyringAnswer() = runTest {
        newDevice(credentialKey("laptop", createdAt = 1L)).sync(pulledItem = null)
        val phone = newDevice()
        phone.keyStore.isLocked = true
        phone.sync(pulledItem = server.keyring())
        assertEquals(emptySet(), phone.readableKeyIds())

        phone.keyStore.isLocked = false
        phone.keyStore.addKey(credentialKey("phone", createdAt = 2L))
        server.answersWithAnotherItem = true
        phone.sync(pulledItem = null)
        assertEquals(setOf("phone"), phone.readableKeyIds())
        assertEquals(1, server.commitCount)

        server.answersWithAnotherItem = false
        phone.sync(pulledItem = null)
        assertEquals(setOf("laptop", "phone"), phone.readableKeyIds())
        assertEquals(setOf("laptop", "phone"), keyIdsOnTheServer())
    }

    /** An account erase deletes the keyring on the server, never a key on a device that is still signed in. */
    @Test
    fun aDeletedKeyringKeepsTheKeysOnTheDeviceAndTheyAreSentAgain() = runTest {
        val laptop = newDevice(credentialKey("laptop", createdAt = 1L))
        laptop.sync(pulledItem = null)
        server.eraseKeyring()

        laptop.sync(pulledItem = server.keyring())

        assertEquals(setOf("laptop"), laptop.readableKeyIds())
        assertEquals(setOf("laptop"), keyIdsOnTheServer())
    }

    /** A device whose keychain holds these keys; its database is closed after the test. */
    private fun newDevice(vararg keys: CredentialKey): TestDevice {
        val device = TestDevice(server)
        keys.forEach(device.keyStore::addKey)
        devices += device
        return device
    }

    /** Reads the server's keyring the way an empty new device would. */
    private suspend fun keyIdsOnTheServer(): Set<String> {
        val emptyDevice = newDevice()
        emptyDevice.sync(pulledItem = server.keyring())
        return emptyDevice.readableKeyIds()
    }

    /** A key whose value can be told from its id. */
    private fun credentialKey(id: String, createdAt: Long) = CredentialKey(id = id, key = "secret-of-$id", createdAt = createdAt)
}

/** One signed-in device with its own database, keychain and settings. */
private class TestDevice(server: FakeKeyringServer) {

    val appDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
    val keyStore = LockableKeyStore()

    private val settingsManager = settingsThatKeepOnlyTheKeyIdsRecord()
    private val apiClient = CloudApiClient(
        httpClient = HttpClient(server.engine) { configureForEmberrCloud() },
        serverAddress = { "http://localhost:8080" },
        appVersion = "1.3.5"
    )
    private var credentialVault = newVault()

    /** Empties the vault's memory of readable keys, as closing and opening the app does. */
    fun restartApp() {
        credentialVault = newVault()
    }

    /** The ids of the keys this device can use. */
    suspend fun readableKeyIds(): Set<String> = credentialVault.allReadableKeys().map { key -> key.id }.toSet()

    /** Runs the key sync once, with the keyring this pass pulled, if any. */
    suspend fun sync(pulledItem: CloudRemoteItem?) {
        val itemKeyManager = CloudItemKeyManager(CloudCrypto())
        val accountStream = CloudStream(
            appSpaceId = ACCOUNT_SPACE_ID,
            spaceRef = ACCOUNT_SPACE_REF,
            lastRevisionSeen = 0L,
            rowsByItemId = appDatabase.cloudItemDao().getItemsInSpace(ACCOUNT_SPACE_REF).associateBy { it.itemId }.toMutableMap(),
            openKeys = mutableMapOf(ACCOUNT_SPACE_ID to ACCOUNT_KEY)
        )
        val credentialKeySync = CloudCredentialKeySync(
            apiClient = apiClient,
            itemKeyManager = itemKeyManager,
            cloudItemDao = appDatabase.cloudItemDao(),
            credentialVault = credentialVault,
            keyRecords = CloudCredentialKeyRecords(settingsManager, credentialVault)
        )
        credentialKeySync.syncKeys("session-token", listOf(accountStream to listOfNotNull(pulledItem)), SyncPassCounts())
    }

    /** A vault over this device's keychain that has read nothing yet. */
    private fun newVault() = CredentialVault(keyStore, AesGcmEncryptionManager(), Pbkdf2KeyDerivationManager())

    /** Settings that remember only the record of key ids and fail on any other call. */
    private fun settingsThatKeepOnlyTheKeyIdsRecord(): SettingsManager {
        var savedRecord: String? = null
        return Proxy.newProxyInstance(
            SettingsManager::class.java.classLoader,
            arrayOf(SettingsManager::class.java)
        ) { _, method, arguments ->
            when (method.name) {
                "getCloudCredentialKeyIdsRecord" -> savedRecord
                "saveCloudCredentialKeyIdsRecord" -> {
                    savedRecord = arguments[0] as String
                    Unit
                }
                else -> error("This test does not expect SettingsManager.${method.name} to be called")
            }
        } as SettingsManager
    }
}

/** A keychain that can be locked: its keys stay listed but cannot be read, and no key can be added. */
private class LockableKeyStore : CredentialKeyStore {

    var isLocked = false
    var readableWhileLocked: CredentialKey? = null
    private val keys = mutableListOf<CredentialKey>()

    /** Lists every key, readable or not. */
    override fun listKeyIndex(): List<CredentialKeyIndexEntry> =
        (keys + listOfNotNull(readableWhileLocked)).map { key -> CredentialKeyIndexEntry(key.id, key.createdAt) }

    /** Reads a key unless the keychain is locked. */
    override fun readKey(keyId: String): String? {
        if (readableWhileLocked?.id == keyId) return readableWhileLocked?.key
        if (isLocked) return null
        return keys.firstOrNull { key -> key.id == keyId }?.key
    }

    /** Saves a key, or fails while the keychain is locked. */
    override fun addKey(key: CredentialKey) {
        check(!isLocked) { "The keychain is locked" }
        if (keys.none { savedKey -> savedKey.id == key.id }) keys += key
    }
}

/** Stores one keyring item and refuses a write that is not based on its current revision, as the real server does. */
private class FakeKeyringServer {

    var answersWithAnotherItem = false
    var commitCount = 0
        private set
    private var storedKeyring: ItemJson? = null
    private var lastCommit: CommitInlineItemRequest? = null
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    val engine = MockEngine { request ->
        val path = request.url.encodedPath
        when {
            request.method == HttpMethod.Put && path.endsWith("/items/$CREDENTIAL_KEYS_ITEM_ID") -> {
                val commit = cloudApiJson.decodeFromString<CommitInlineItemRequest>(request.body.toByteArray().decodeToString())
                if (commit.baseRevision == (storedKeyring?.revision ?: 0L)) {
                    respond(save(commit), HttpStatusCode.OK, jsonHeaders)
                } else {
                    respond(conflictAnswer(), HttpStatusCode.Conflict, jsonHeaders)
                }
            }
            request.method == HttpMethod.Get && path.endsWith("/changes") -> {
                assertEquals("1", request.url.parameters["limit"])
                assertEquals((storedKeyring!!.revision - 1).toString(), request.url.parameters["since"])
                respond(changesAnswer(), HttpStatusCode.OK, jsonHeaders)
            }
            else -> error("The key sync should not call ${request.method.value} $path")
        }
    }

    /** The keyring as a device would pull it. */
    fun keyring(): CloudRemoteItem = storedKeyring!!.toCloudRemoteItem()

    /** Turns the keyring into a tombstone, as erasing the account's data does. */
    fun eraseKeyring() {
        val tombstoneRevision = storedKeyring!!.revision + 1
        storedKeyring = itemJson(CREDENTIAL_KEYS_ITEM_ID, CloudItemType.CREDENTIAL_KEYS, content = null, revision = tombstoneRevision)
    }

    /** Stores a commit as the next revision and returns the server's answer. */
    private fun save(commit: CommitInlineItemRequest): String {
        commitCount++
        val newRevision = (storedKeyring?.revision ?: 0L) + 1
        lastCommit = commit
        storedKeyring = itemJson(CREDENTIAL_KEYS_ITEM_ID, CloudItemType.CREDENTIAL_KEYS, commit, newRevision)
        return cloudApiJson.encodeToString(RevisionResponse(newRevision))
    }

    /** The refusal for an outdated write, carrying the current keyring. */
    private fun conflictAnswer(): String = buildJsonObject {
        put("code", "CONFLICT")
        put("item", cloudApiJson.encodeToJsonElement(ItemJson.serializer(), storedKeyring!!))
    }.toString()

    /** One page with the keyring, or with an event when the test asks for another item. */
    private fun changesAnswer(): String {
        val keyring = storedKeyring!!
        val answeredItem = if (answersWithAnotherItem) {
            itemJson("some_event", CloudItemType.EVENT, lastCommit, keyring.revision + 1)
        } else {
            keyring
        }
        return cloudApiJson.encodeToString(ChangesResponse(items = listOf(answeredItem), latest = answeredItem.revision))
    }

    /** An item as the server sends it; without content it is a tombstone. */
    private fun itemJson(itemId: String, itemType: CloudItemType, content: CommitInlineItemRequest?, revision: Long) = ItemJson(
        itemId = itemId,
        itemType = itemType.name,
        payloadVersion = CREDENTIAL_KEYS_PAYLOAD_VERSION,
        parentId = content?.parentId,
        encryptedKey = content?.encryptedKey,
        encryptedKeyNonce = content?.encryptedKeyNonce,
        inlinePayload = content?.inlinePayload,
        inlinePayloadNonce = content?.inlinePayloadNonce,
        blobNonce = null,
        downloadUrl = null,
        revision = revision,
        sizeBytes = 1L,
        deleted = content == null,
        updatedAt = 1L
    )
}
