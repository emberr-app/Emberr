package com.emberr.presentation.shared.editor.move

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val AutoScrollEdgeZone = 64.dp
private val AutoScrollFastestSpeedPerSecond = 600.dp
private const val NanosecondsPerSecond = 1_000_000_000f

internal fun Density.autoScrollSpeedAt(pointerY: Float, listHeight: Float, topInsetPx: Float): Float {
    val edgeZone = AutoScrollEdgeZone.toPx()
    val fastestSpeed = AutoScrollFastestSpeedPerSecond.toPx()
    val topZoneEnd = topInsetPx + edgeZone
    val bottomZoneStart = listHeight - edgeZone
    return when {
        pointerY < topZoneEnd -> -fastestSpeed * ((topZoneEnd - pointerY) / edgeZone).coerceAtMost(1f)
        pointerY > bottomZoneStart -> fastestSpeed * ((pointerY - bottomZoneStart) / edgeZone).coerceAtMost(1f)
        else -> 0f
    }
}

internal class DragAutoScroll(
    private val scope: CoroutineScope,
    private val scrollableState: ScrollableState,
    private val afterEachScroll: () -> Unit
) {
    private var speedPerSecond = 0f
    private var scrollJob: Job? = null

    fun scrollAt(newSpeedPerSecond: Float) {
        speedPerSecond = newSpeedPerSecond
        if (newSpeedPerSecond == 0f || scrollJob?.isActive == true) return
        scrollJob = scope.launch {
            var previousFrameNanos = withFrameNanos { it }
            while (speedPerSecond != 0f) {
                val frameNanos = withFrameNanos { it }
                val secondsSincePreviousFrame = (frameNanos - previousFrameNanos) / NanosecondsPerSecond
                previousFrameNanos = frameNanos
                val scrolledBy = scrollableState.scrollBy(speedPerSecond * secondsSincePreviousFrame)
                if (scrolledBy != 0f) afterEachScroll()
            }
        }
    }

    fun stop() {
        speedPerSecond = 0f
    }
}
