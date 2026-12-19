// The spaces view model: the list of spaces, the active space, and creating, opening, renaming, reordering and deleting spaces.
package com.emberr.presentation.space

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.space.ActiveSpaceStore
import com.emberr.domain.space.SpaceRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SpaceViewModel(
    private val spaceRepository: SpaceRepository,
    private val activeSpaceStore: ActiveSpaceStore
) : ViewModel() {

    val spaces: StateFlow<List<SpaceEntity>> = spaceRepository.observeSpaces()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeSpaceId: StateFlow<String> = activeSpaceStore.activeSpaceId
        .stateIn(viewModelScope, SharingStarted.Eagerly, activeSpaceStore.currentActiveSpaceId())

    private val newSpaceSaveLock = Mutex()

    fun createSpaceAndOpenIt(displayName: String) {
        val cleanedName = displayName.trim()
        if (cleanedName.isEmpty()) return

        viewModelScope.launch {
            val newSpaceId = spaceRepository.createSpace(cleanedName)
            activeSpaceStore.setActiveSpace(newSpaceId)
        }
    }

    /** Saves the name typed for a new space: the first save creates the space and opens it, later saves rename it. */
    fun saveNewSpaceName(spaceId: String, displayName: String) {
        val cleanedName = displayName.trim()
        if (cleanedName.isEmpty()) return

        // Creates or renames the space in the background, one save at a time.
        viewModelScope.launch { createOrRenameNewSpace(spaceId, cleanedName) }
    }

    /** Creates and opens the new space on its first save and renames it after, one save at a time so a quick close can't create it twice. */
    private suspend fun createOrRenameNewSpace(spaceId: String, cleanedName: String) {
        newSpaceSaveLock.withLock {
            val existingSpace = spaceRepository.getSpace(spaceId)
            if (existingSpace == null) {
                spaceRepository.createSpace(cleanedName, spaceId)
                activeSpaceStore.setActiveSpace(spaceId)
            } else if (existingSpace.displayName != cleanedName) {
                spaceRepository.renameSpace(spaceId, cleanedName)
            }
        }
    }

    fun openSpace(spaceId: String) {
        if (activeSpaceStore.isActiveSpace(spaceId)) return
        activeSpaceStore.setActiveSpace(spaceId)
    }

    fun renameSpace(spaceId: String, displayName: String) {
        val cleanedName = displayName.trim()
        if (cleanedName.isEmpty()) return

        viewModelScope.launch { spaceRepository.renameSpace(spaceId, cleanedName) }
    }

    fun reorderSpaces(orderedSpaceIds: List<String>) {
        viewModelScope.launch { spaceRepository.reorderSpaces(orderedSpaceIds) }
    }

    fun deleteSpace(spaceId: String) {
        if (spaces.value.size <= 1) return

        viewModelScope.launch { spaceRepository.deleteSpace(spaceId) }
    }
}
