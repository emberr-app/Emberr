// Keeps where each note's cover image is moved to, on this device only.
package com.emberr.domain.cover

import com.emberr.data.local.prefs.SettingsManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Reads and saves cover positions, and lets every screen showing a cover follow a change at once. */
class DeviceCoverPositionStore(private val settingsManager: SettingsManager) {

    private val positionsByCover = MutableStateFlow<Map<Pair<String, String>, CoverPosition>>(emptyMap())

    /** Returns the cover's position, reading it from settings the first time. */
    fun currentPositionOf(noteId: String, coverImagePath: String): CoverPosition {
        val cover = noteId to coverImagePath
        positionsByCover.value[cover]?.let { return it }
        val savedPosition = CoverPosition(
            horizontal = settingsManager.getCoverImageHorizontalPosition(noteId, coverImagePath) ?: CENTERED_COVER_POSITION,
            vertical = settingsManager.getCoverImagePosition(noteId, coverImagePath) ?: CENTERED_COVER_POSITION
        )
        positionsByCover.update { positions -> if (cover in positions) positions else positions + (cover to savedPosition) }
        return savedPosition
    }

    /** Watches the cover's position. */
    fun positionOf(noteId: String, coverImagePath: String): Flow<CoverPosition> {
        val firstPosition = currentPositionOf(noteId, coverImagePath)
        return positionsByCover.map { it[noteId to coverImagePath] ?: firstPosition }.distinctUntilChanged()
    }

    /** Saves the cover's position and shows it on every screen at once. */
    fun savePosition(noteId: String, coverImagePath: String, position: CoverPosition) {
        positionsByCover.update { positions -> positions + ((noteId to coverImagePath) to position) }
        settingsManager.saveCoverImageHorizontalPosition(noteId, coverImagePath, position.horizontal)
        settingsManager.saveCoverImagePosition(noteId, coverImagePath, position.vertical)
    }
}
