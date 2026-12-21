// Tracks where each notes tree row is on screen, so its guide lines can cross the gap to the row they hang from while rows slide.
package com.emberr.presentation.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/** Where one tree row sits on screen this frame, in root pixels. */
private data class TreeRowSpan(val top: Float, val bottom: Float)

/** Remembers where each shown tree row is drawn this frame, by row key. */
@Stable
class TreeRowPositions {
    private val spansByKey = mutableStateMapOf<String, TreeRowSpan>()

    /** Saves the row's current on-screen top and bottom. */
    fun record(rowKey: String, coordinates: LayoutCoordinates) {
        val top = coordinates.positionInRoot().y
        val span = TreeRowSpan(top = top, bottom = top + coordinates.size.height)
        if (spansByKey[rowKey] != span) spansByKey[rowKey] = span
    }

    /** Drops a row that has left the list. */
    fun forget(rowKey: String) {
        spansByKey.remove(rowKey)
    }

    /** Gives the empty space between the row's top and the bottom of the row it hangs from, or 0 when either is not shown. */
    fun gapAbove(rowKey: String, hangsFromKey: String?): Float {
        if (hangsFromKey == null) return 0f
        val row = spansByKey[rowKey] ?: return 0f
        val hangsFrom = spansByKey[hangsFromKey] ?: return 0f
        return maxOf(0f, row.top - hangsFrom.bottom)
    }
}

/** Saves this row's on-screen position every time it moves; rows shown outside the tree pass null and save nothing. */
fun Modifier.recordTreeRowPosition(positions: TreeRowPositions?, rowKey: String): Modifier {
    if (positions == null) return this
    return onGloballyPositioned { coordinates -> positions.record(rowKey, coordinates) }
}

/** Gives the live gap between the row's top and the row it hangs from; always 0 for rows shown outside the tree. */
@Composable
fun rememberTreeRowGapAbove(positions: TreeRowPositions?, rowKey: String, hangsFromKey: String?): State<Float> {
    // Drops the row's saved position when it leaves the list, so no row reaches up to an old spot.
    DisposableEffect(positions, rowKey) {
        onDispose {
            if (positions != null) positions.forget(rowKey)
        }
    }
    return remember(positions, rowKey, hangsFromKey) {
        derivedStateOf {
            if (positions == null) 0f else positions.gapAbove(rowKey, hangsFromKey)
        }
    }
}
