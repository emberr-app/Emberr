// Frees a device whose saved Cloud spaces no longer exist on the server, by syncing once from the start.
package com.emberr.domain.cloud.sync

import com.emberr.data.local.room.dao.CloudSpaceDao
import com.emberr.data.local.room.entity.CloudSpaceEntity
import com.emberr.domain.cloud.api.CloudRemoteSpace
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Stops a pass when the server's list of spaces lacks some this device has saved. */
internal class CloudSpacesMissingException(val missingSpaceRefs: Set<Long>) :
    Exception("Emberr Cloud no longer has some of the spaces this device synced with")

/** Compares spaceRefs, because another device can register the same app space again under a new spaceRef. */
internal fun spaceRefsMissingOnServer(savedSpaces: List<CloudSpaceEntity>, spacesOnServer: List<CloudRemoteSpace>): Set<Long> {
    val savedSpaceRefs = savedSpaces.map { space -> space.spaceRef }.toSet()
    val spaceRefsOnServer = spacesOnServer.map { space -> space.spaceRef }.toSet()
    return savedSpaceRefs - spaceRefsOnServer
}

/** Forgets the Cloud sync records when saved spaces are gone from the server, and runs the pass one more time. */
internal class CloudMissingSpacesRecovery(
    private val cloudSpaceDao: CloudSpaceDao,
    private val refreshAndFindRemovedCloudCopy: suspend () -> CloudSyncResult.CloudCopyRemoved?,
    private val forgetCloudSyncRecords: suspend () -> Unit
) {

    private val forgetLock = Mutex()

    /** Runs the pass, and a second time at most; runPass must have released the pass lock when it returns. */
    suspend fun runPassAndRecoverOnce(runPass: suspend () -> CloudPassOutcome): CloudPassOutcome {
        val firstOutcome = runPass()
        if (firstOutcome !is CloudPassOutcome.Stopped) return firstOutcome
        val error = firstOutcome.error
        if (error !is CloudSpacesMissingException) return firstOutcome

        val removedCloudCopy = refreshAndFindRemovedCloudCopy()
        if (removedCloudCopy != null) return CloudPassOutcome.Finished(removedCloudCopy)
        forgetRecordsUnlessAlreadyForgotten(error.missingSpaceRefs)
        return runPass()
    }

    /** The check inside the lock keeps two syncs that saw the same missing space from both forgetting. */
    private suspend fun forgetRecordsUnlessAlreadyForgotten(missingSpaceRefs: Set<Long>) {
        forgetLock.withLock {
            val recordsAreStillSaved = cloudSpaceDao.getAllSpaces().any { space -> space.spaceRef in missingSpaceRefs }
            if (recordsAreStillSaved) forgetCloudSyncRecords()
        }
    }
}
