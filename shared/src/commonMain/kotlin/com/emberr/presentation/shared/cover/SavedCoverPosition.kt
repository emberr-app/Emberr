// Reads a cover's saved position and turns it into where the cropped image sits.
package com.emberr.presentation.shared.cover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import com.emberr.domain.cover.CoverPosition
import com.emberr.domain.cover.DeviceCoverPositionStore
import org.koin.compose.koinInject

/** Watches the cover's saved position, so the image moves as soon as any screen saves a new one. */
@Composable
fun rememberSavedCoverPosition(noteId: String, coverImagePath: String): State<CoverPosition> {
    val coverPositionStore = koinInject<DeviceCoverPositionStore>()
    val positionFlow = remember(noteId, coverImagePath) { coverPositionStore.positionOf(noteId, coverImagePath) }
    return positionFlow.collectAsState(initial = coverPositionStore.currentPositionOf(noteId, coverImagePath))
}

/** Returns the alignment that shows the part of a cropped image that [position] points to. */
fun coverAlignmentFor(position: CoverPosition): Alignment =
    BiasAlignment(horizontalBias = position.horizontal * 2f - 1f, verticalBias = position.vertical * 2f - 1f)
