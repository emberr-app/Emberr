// A signed-in test device with its own in-memory database that syncs notes and events with a fake Emberr Cloud server.
package com.emberr.domain.cloud.sync

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.ai.chat.ChatSessionRepository
import com.emberr.domain.canvas.CanvasRepository
import com.emberr.domain.cloud.api.CloudApiClient
import com.emberr.domain.cloud.api.CloudBlobTransfer
import com.emberr.domain.cloud.api.CloudRemoteItem
import com.emberr.domain.cloud.api.configureForCloudBlobTransfer
import com.emberr.domain.cloud.api.configureForEmberrCloud
import com.emberr.domain.cloud.crypto.CloudCrypto
import com.emberr.domain.cloud.keys.CloudDailyNoteIds
import com.emberr.domain.cloud.keys.CloudItemKeyManager
import com.emberr.domain.dataside.DataSide
import com.emberr.domain.model.NoteBlockSerializer
import com.emberr.domain.model.TextBlock
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.calendarEventRepositoryWithoutReminders
import com.emberr.domain.space.ActiveSpaceStore
import com.emberr.domain.space.SpaceRepository
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.Json
import java.lang.reflect.Proxy

internal const val TEST_ACCOUNT_SPACE_REF = 1L
internal const val TEST_SPACE_REF = 2L
internal const val SECOND_TEST_SPACE_ID = "second-space"
internal const val SECOND_TEST_SPACE_REF = 3L

private const val TEST_SESSION_TOKEN = "session-token"
private const val TEST_SPACE_KEY_BYTE: Byte = 7
private val SPACE_KEY_OF_EVERY_TEST_DEVICE = ByteArray(CloudCrypto.KEY_SIZE) { TEST_SPACE_KEY_BYTE }
private val NOTE_REPOSITORY_CALLS_TO_IGNORE = setOf(
    "applyRemoteSpaceChangeWhileSyncLockHeld",
    "indexNote",
    "refreshNoteContentCache",
    "refreshProjectionsForNote"
)

/** One device; every sync reads its records from the database, as after an app restart. */
internal class CloudSyncTestDevice(server: FakeCloudServer) {

    val appDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()

    private val cloudCrypto = CloudCrypto()
    private val itemKeyManager = CloudItemKeyManager(cloudCrypto)
    private val apiClient = CloudApiClient(
        httpClient = HttpClient(server.engine) { configureForEmberrCloud() },
        serverAddress = { "http://localhost:8080" },
        appVersion = "1.3.5"
    )

    /** Accepts only the calls that update caches, the search index and projections, which these tests don't look at. */
    private val noteRepository: NoteRepository = stubOf { methodName ->
        if (methodName in NOTE_REPOSITORY_CALLS_TO_IGNORE) Unit else error("Unexpected NoteRepository.$methodName")
    }

    private val noteSync = CloudNoteSync(
        apiClient = apiClient,
        blobTransfer = CloudBlobTransfer(HttpClient(server.engine) { configureForCloudBlobTransfer() }),
        itemKeyManager = itemKeyManager,
        dailyNoteIds = CloudDailyNoteIds(cloudCrypto),
        cloudItemDao = appDatabase.cloudItemDao(),
        noteDao = appDatabase.noteDao(),
        blockDao = appDatabase.blockDao(),
        blockMergeBaseDao = appDatabase.blockMergeBaseDao(),
        folderDao = appDatabase.folderDao(),
        selfHostDeletedNoteDao = appDatabase.selfHostDeletedNoteDao(),
        noteRepository = noteRepository,
        spaceRepository = SpaceRepository(
            spaceDao = appDatabase.spaceDao(),
            activeSpaceStore = ActiveSpaceStore(stubOf<SettingsManager> { methodName ->
                if (methodName == "getActiveSpaceIdFlow") flowOf(DEFAULT_SPACE_ID) else error("Unexpected $methodName")
            }),
            noteRepository = noteRepository,
            chatSessionRepository = stubOf<ChatSessionRepository> { methodName -> error("Unexpected $methodName") },
            dataSide = DataSide.ON_THIS_DEVICE
        ),
        canvasRepository = CanvasRepository(appDatabase.canvasDao(), appDatabase.noteDao())
    )

    private val eventSync = CloudCalendarEventSync(
        apiClient = apiClient,
        itemKeyManager = itemKeyManager,
        cloudItemDao = appDatabase.cloudItemDao(),
        calendarEventRepository = calendarEventRepositoryWithoutReminders(appDatabase)
    )

    /** Sends this device's notes and says how the pass went. */
    suspend fun pushNotes(): SyncPassCounts {
        val counts = SyncPassCounts()
        noteSync.pushNotes(TEST_SESSION_TOKEN, openStreams(), counts)
        return counts
    }

    /** Merges one note pulled from the default space into this device. */
    suspend fun pullNote(item: CloudRemoteItem) = pullNotes(mapOf(DEFAULT_SPACE_ID to item))

    /** Merges one pulled note of each space into this device, all in the same pass. */
    suspend fun pullNotes(itemsBySpaceId: Map<String, CloudRemoteItem>) {
        val streams = openStreams()
        val itemsByStream = streams.map { stream -> stream to listOfNotNull(itemsBySpaceId[stream.appSpaceId]) }
        noteSync.applyPulledNotes(TEST_SESSION_TOKEN, streams, itemsByStream, SyncPassCounts())
    }

    /** Sends this device's events and says how the pass went. */
    suspend fun pushEvents(): SyncPassCounts {
        val counts = SyncPassCounts()
        eventSync.pushEvents(TEST_SESSION_TOKEN, openStreams(), counts)
        return counts
    }

    /** Saves a note, in the default space unless another is given. */
    suspend fun saveNote(noteId: String, updatedAt: Long, databaseId: String? = null, spaceId: String = DEFAULT_SPACE_ID) {
        val syncedAtBefore = appDatabase.noteDao().getNoteById(noteId)?.cloudSyncedAt ?: 0L
        appDatabase.noteDao().insertOrUpdateMetadata(
            NoteMetadataEntity(
                noteId = noteId,
                title = noteId,
                folderId = null,
                isDaily = false,
                dateString = null,
                createdAt = 100L,
                updatedAt = updatedAt,
                filePath = "",
                cloudSyncedAt = syncedAtBefore,
                spaceId = spaceId,
                databaseId = databaseId
            )
        )
    }

    /** Saves a line of text in a note; the position decides its place. */
    suspend fun saveLine(noteId: String, blockId: String, position: String, text: String, updatedAt: Long) {
        val block = TextBlock(id = blockId, text = text, updatedAt = updatedAt)
        appDatabase.blockDao().insertOrUpdateBlock(
            NoteBlockEntity(
                blockId = blockId,
                noteId = noteId,
                position = position,
                movedAt = 0L,
                blockDataJson = Json.encodeToString(NoteBlockSerializer, block),
                updatedAt = updatedAt,
                isDeleted = false
            )
        )
    }

    /** The text of every line in a note, keyed by block id. */
    suspend fun linesOf(noteId: String): Map<String, String> =
        appDatabase.blockDao().getAllBlocksForNoteIncludingDeleted(noteId).associate { savedBlock ->
            val block = Json.decodeFromString(NoteBlockSerializer, savedBlock.blockDataJson) as TextBlock
            savedBlock.blockId to block.text
        }

    /** When the copy of this note that the Cloud holds was edited, or 0 if none was sent. */
    suspend fun cloudSyncedAtOf(noteId: String): Long? = appDatabase.noteDao().getNoteById(noteId)?.cloudSyncedAt

    /** The streams of the account and both test spaces, with the records saved so far. */
    private suspend fun openStreams(): List<CloudStream> = listOf(
        openStream(ACCOUNT_SPACE_ID, TEST_ACCOUNT_SPACE_REF),
        openStream(DEFAULT_SPACE_ID, TEST_SPACE_REF),
        openStream(SECOND_TEST_SPACE_ID, SECOND_TEST_SPACE_REF)
    )

    /** One stream, locked by the key every test device shares. */
    private suspend fun openStream(appSpaceId: String, spaceRef: Long) = CloudStream(
        appSpaceId = appSpaceId,
        spaceRef = spaceRef,
        lastRevisionSeen = 0L,
        rowsByItemId = appDatabase.cloudItemDao().getItemsInSpace(spaceRef).associateBy { it.itemId }.toMutableMap(),
        openKeys = mutableMapOf(appSpaceId to SPACE_KEY_OF_EVERY_TEST_DEVICE)
    )

    /** An interface whose every method gives the answer for its name. */
    private inline fun <reified T : Any> stubOf(crossinline answer: (methodName: String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { stub, method, arguments ->
            when (method.name) {
                "toString" -> "stub of ${T::class.simpleName}"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                else -> answer(method.name)
            }
        } as T
}
