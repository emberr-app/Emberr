// Checks that a device whose Cloud spaces were replaced on the server starts over once and keeps its notes.
package com.emberr.domain.cloud.sync

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.CloudSpaceEntity
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.cloud.api.CloudRemoteSpace
import com.emberr.domain.cloud.api.CloudServerUnreachableException
import com.emberr.domain.cloud.api.CloudSpaceKind
import com.emberr.domain.cloud.crypto.CloudEncryptedBytes
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val OLD_SPACE_REF = 2L
private const val NEW_SPACE_REF = 9L

/** Runs the recovery with the real forgetting of records, around passes that the tests act out. */
class CloudMissingSpacesRecoveryTest {

    private val appDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
    private val cloudSpaceDao = appDatabase.cloudSpaceDao()
    private val noteDao = appDatabase.noteDao()
    private var timesForgotten = 0
    private var passCount = 0

    private val recovery = CloudMissingSpacesRecovery(
        cloudSpaceDao = cloudSpaceDao,
        refreshAndFindRemovedCloudCopy = { null },
        forgetCloudSyncRecords = {
            timesForgotten++
            forgetCloudSyncRecords(cloudSpaceDao, appDatabase.cloudItemDao(), appDatabase.cloudMediaLockDao(), noteDao)
        }
    )

    /** Closes the in-memory database. */
    @AfterTest
    fun closeDatabase() {
        appDatabase.close()
    }

    /** The second pass can save the space under its new spaceRef, and no note is lost. */
    @Test
    fun anOldSpaceRefIsForgottenOnceAndTheSecondPassSyncsWithTheNoteStillHere() = runTest {
        saveNoteAndOldSpace()
        val sameSpaceUnderANewRef = listOf(spaceOnServer(NEW_SPACE_REF))

        val outcome = recovery.runPassAndRecoverOnce { passAgainst(sameSpaceUnderANewRef) }

        assertIs<CloudPassOutcome.Finished>(outcome)
        assertEquals(2, passCount)
        assertEquals(1, timesForgotten)
        assertEquals(listOf(NEW_SPACE_REF), cloudSpaceDao.getAllSpaces().map { it.spaceRef })
        assertEquals("Kept", noteDao.getNoteById("kept")?.title)
        assertEquals(0L, noteDao.getNoteById("kept")?.cloudSyncedAt)
    }

    /** An offline or failed request must never count as a missing space. */
    @Test
    fun aFailedPassForgetsNothing() = runTest {
        saveNoteAndOldSpace()

        recovery.runPassAndRecoverOnce { CloudPassOutcome.Stopped(CloudServerUnreachableException()) }

        assertEquals(0, timesForgotten)
        assertEquals(listOf(OLD_SPACE_REF), cloudSpaceDao.getAllSpaces().map { it.spaceRef })
    }

    /** The recovery gives up after its second pass instead of looping. */
    @Test
    fun aSpaceThatStaysMissingIsTriedOnlyOnceMore() = runTest {
        saveNoteAndOldSpace()

        val outcome = recovery.runPassAndRecoverOnce {
            passCount++
            CloudPassOutcome.Stopped(CloudSpacesMissingException(setOf(OLD_SPACE_REF)))
        }

        assertIs<CloudPassOutcome.Stopped>(outcome)
        assertEquals(2, passCount)
        assertEquals(1, timesForgotten)
    }

    /** Stands in for a real pass: it holds the pass lock, stops on a missing space, or saves the server's spaces. */
    private suspend fun passAgainst(spacesOnServer: List<CloudRemoteSpace>): CloudPassOutcome = CloudSyncPassLock.mutex.withLock {
        passCount++
        val missingSpaceRefs = spaceRefsMissingOnServer(cloudSpaceDao.getAllSpaces(), spacesOnServer)
        if (missingSpaceRefs.isNotEmpty()) {
            CloudPassOutcome.Stopped(CloudSpacesMissingException(missingSpaceRefs))
        } else {
            spacesOnServer.forEach { space -> cloudSpaceDao.upsertSpace(savedSpace(space.spaceRef)) }
            CloudPassOutcome.Finished(CloudSyncResult.Done(receivedCount = 0, sentCount = 1, notSentCount = 0))
        }
    }

    /** A synced note and the record of a space the server no longer has. */
    private suspend fun saveNoteAndOldSpace() {
        noteDao.insertOrUpdateMetadata(
            NoteMetadataEntity(
                noteId = "kept",
                title = "Kept",
                folderId = null,
                isDaily = false,
                dateString = null,
                createdAt = 1L,
                updatedAt = 2L,
                filePath = "",
                cloudSyncedAt = 2L
            )
        )
        cloudSpaceDao.upsertSpace(savedSpace(OLD_SPACE_REF))
    }

    /** The device's record of the default space under this spaceRef. */
    private fun savedSpace(spaceRef: Long) =
        CloudSpaceEntity(appSpaceId = DEFAULT_SPACE_ID, spaceRef = spaceRef, encryptedKey = "a", encryptedKeyNonce = "b")

    /** The default space as the server lists it under this spaceRef. */
    private fun spaceOnServer(spaceRef: Long) = CloudRemoteSpace(
        spaceRef = spaceRef,
        clientSpaceId = DEFAULT_SPACE_ID,
        kind = CloudSpaceKind.SPACE,
        latestRevision = 1L,
        lockedSpaceKey = CloudEncryptedBytes(ByteArray(1), ByteArray(1))
    )
}
