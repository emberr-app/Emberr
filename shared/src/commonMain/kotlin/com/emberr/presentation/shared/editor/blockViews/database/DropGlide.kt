// The glide of a dropped row's lifted copy into its new place, shared by the Calendar and Board views.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val LANDING_WAIT_MILLIS = 500L

/** Glides the lifted copy of a dropped row from where it was let go toward its new spot, following the spot if it moves while the glide runs. */
@Stable
internal class DropGlide {
    var rowNoteId by mutableStateOf<String?>(null)
        private set

    /** Where the dropped row's new spot is on screen, reported by that spot once it is laid out. */
    var landingBoundsInRoot by mutableStateOf<Rect?>(null)
    private var startBounds by mutableStateOf(Rect.Zero)
    private val progress = Animatable(0f)
    private val alphaAnimation = Animatable(1f)

    /** Where the lifted copy is at this moment, between where it was let go and its new spot. */
    val boundsInRoot: Rect get() = lerp(startBounds, landingBoundsInRoot ?: startBounds, progress.value)

    /** How visible the lifted copy still is. */
    val alpha: Float get() = alphaAnimation.value

    /** Glides the copy of [rowNoteId] from [fromBounds] onto its spot, fading it out when [fadesOut]; with no spot shown it fades into [fallbackBounds]. */
    suspend fun glide(rowNoteId: String, fromBounds: Rect, knownLandingBounds: Rect?, fadesOut: Boolean, fallbackBounds: Rect? = null) {
        this.rowNoteId = rowNoteId
        startBounds = fromBounds
        landingBoundsInRoot = knownLandingBounds
        progress.snapTo(0f)
        alphaAnimation.snapTo(1f)
        val reportedBounds = awaitLandingBounds()
        val fadesIntoFallback = reportedBounds == null && fallbackBounds != null
        if (fadesIntoFallback) landingBoundsInRoot = fallbackBounds
        if (reportedBounds != null || fadesIntoFallback) {
            coroutineScope {
                // Moves the copy onto its spot.
                launch { progress.animateTo(1f, tween(DropSettleMillis)) }
                if (fadesOut || fadesIntoFallback) {
                    // Fades the copy out while it moves.
                    launch { alphaAnimation.animateTo(0f, tween(DropSettleMillis)) }
                }
            }
        }
        this.rowNoteId = null
    }

    /** Waits for the new spot to be laid out and returns it, or null when it doesn't show up soon. */
    private suspend fun awaitLandingBounds(): Rect? = withTimeoutOrNull(LANDING_WAIT_MILLIS) {
        snapshotFlow { landingBoundsInRoot }.filterNotNull().first()
    }
}
