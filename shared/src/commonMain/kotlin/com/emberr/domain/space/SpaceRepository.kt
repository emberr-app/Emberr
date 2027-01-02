// Reads and changes spaces: creating, renaming, reordering and deleting them, and keeping the active space valid.
package com.emberr.domain.space

import com.emberr.data.local.room.dao.SpaceDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.DEFAULT_SPACE_NAME
import com.emberr.data.local.room.entity.PLACEHOLDER_SPACE_UPDATED_AT
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.ai.chat.ChatSessionRepository
import com.emberr.domain.dataside.DataSide
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.sync.AutoSyncTrigger
import kotlinx.coroutines.flow.Flow
import java.util.UUID

private const val SHORT_SPACE_ID_LENGTH = 8

/** Keeps the list of spaces and which one is active. */
class SpaceRepository(
    private val spaceDao: SpaceDao,
    private val activeSpaceStore: ActiveSpaceStore,
    private val noteRepository: NoteRepository,
    private val chatSessionRepository: ChatSessionRepository,
    private val dataSide: DataSide
) {

    fun observeSpaces(): Flow<List<SpaceEntity>> = spaceDao.getAllSpaces()

    suspend fun getSpace(spaceId: String): SpaceEntity? = spaceDao.getSpaceById(spaceId)

    /** Makes sure there is a space and that the active one exists; the account's first space is a placeholder any real one replaces. */
    suspend fun prepareSpacesForLaunch() {
        val existingSpaces = spaceDao.getAllSpacesOnce()
        if (existingSpaces.isEmpty()) {
            val now = System.currentTimeMillis()
            val isPlaceholder = dataSide == DataSide.CLOUD_ACCOUNT
            spaceDao.insertOrUpdateSpace(
                SpaceEntity(
                    spaceId = DEFAULT_SPACE_ID,
                    displayName = DEFAULT_SPACE_NAME,
                    createdAt = now,
                    updatedAt = if (isPlaceholder) PLACEHOLDER_SPACE_UPDATED_AT else now
                )
            )
            activeSpaceStore.setActiveSpace(DEFAULT_SPACE_ID)
            return
        }

        val activeSpaceStillExists = existingSpaces.any { it.spaceId == activeSpaceStore.currentActiveSpaceId() }
        if (!activeSpaceStillExists) {
            activeSpaceStore.setActiveSpace(existingSpaces.first().spaceId)
        }
    }

    /** Creates a space with the given name, last in the space order, and returns its id. */
    suspend fun createSpace(displayName: String, newSpaceId: String = UUID.randomUUID().toString()): String {
        val cleanedName = displayName.trim()
        require(cleanedName.isNotEmpty()) { "A space needs a name." }

        val now = System.currentTimeMillis()
        spaceDao.insertOrUpdateSpace(
            SpaceEntity(
                spaceId = newSpaceId,
                displayName = cleanedName,
                createdAt = now,
                sortOrder = spaceDao.countSpaces(),
                updatedAt = now
            )
        )
        AutoSyncTrigger.requestSync()
        return newSpaceId
    }

    suspend fun applyRemoteSpace(space: SpaceEntity) {
        val local = spaceDao.getSpaceById(space.spaceId)
        if (local == null || space.updatedAt > local.updatedAt) {
            spaceDao.insertOrUpdateSpace(space)
            moveActiveSpaceIfItNoLongerExists()
        }
    }

    suspend fun moveActiveSpaceIfItNoLongerExists() {
        val liveSpaces = spaceDao.getAllSpacesOnce()
        if (liveSpaces.any { it.spaceId == activeSpaceStore.currentActiveSpaceId() }) return

        prepareSpacesForLaunch()
    }

    suspend fun ensureSpaceExists(spaceId: String, displayName: String? = null) {
        if (spaceId.isBlank() || spaceId == ACCOUNT_SPACE_ID) return
        if (spaceDao.getSpaceById(spaceId) != null) return

        spaceDao.insertOrUpdateSpace(
            SpaceEntity(
                spaceId = spaceId,
                displayName = displayName?.trim()?.ifEmpty { null }
                    ?: "Space ${spaceId.take(SHORT_SPACE_ID_LENGTH)}",
                createdAt = System.currentTimeMillis(),
                sortOrder = spaceDao.countSpaces(),
                updatedAt = PLACEHOLDER_SPACE_UPDATED_AT
            )
        )
    }

    suspend fun renameSpace(spaceId: String, displayName: String) {
        val cleanedName = displayName.trim()
        require(cleanedName.isNotEmpty()) { "A space needs a name." }
        checkNotNull(spaceDao.getSpaceById(spaceId)) { "Cannot rename a space that does not exist: $spaceId" }

        spaceDao.renameSpace(
            spaceId = spaceId,
            displayName = cleanedName,
            updatedAt = System.currentTimeMillis()
        )
        AutoSyncTrigger.requestSync()
    }

    suspend fun reorderSpaces(orderedSpaceIds: List<String>) {
        if (orderedSpaceIds.isEmpty()) return

        val now = System.currentTimeMillis()
        orderedSpaceIds.forEachIndexed { position, spaceId ->
            spaceDao.updateSpaceSortOrder(spaceId = spaceId, sortOrder = position, updatedAt = now)
        }
        AutoSyncTrigger.requestSync()
    }

    suspend fun deleteSpace(spaceId: String) {
        val remainingSpaces = spaceDao.getAllSpacesOnce().filter { it.spaceId != spaceId }
        check(remainingSpaces.isNotEmpty()) { "The last remaining space cannot be deleted." }

        if (activeSpaceStore.currentActiveSpaceId() == spaceId) {
            activeSpaceStore.setActiveSpace(remainingSpaces.first().spaceId)
        }

        noteRepository.deleteAllContentInSpace(spaceId)
        chatSessionRepository.deleteSessionsInSpace(spaceId)
        spaceDao.markSpaceDeleted(spaceId, System.currentTimeMillis())

        DeletedSpaceTrigger.spaceWasDeleted(spaceId)
        AutoSyncTrigger.requestSync()
    }
}
