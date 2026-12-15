package com.emberr.presentation.shared.components.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource

private const val SHRINK_TOGGLE_SCROLL_DISTANCE_PX = 60f

class ShrinkOnScrollState {
    var isShrunk by mutableStateOf(false)
        private set

    private var scrolledDistanceInOneDirection = 0f

    fun expand() {
        isShrunk = false
        scrolledDistanceInOneDirection = 0f
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val delta = available.y
            if (delta == 0f) return Offset.Zero

            val changedDirection = (delta < 0f && scrolledDistanceInOneDirection > 0f) ||
                (delta > 0f && scrolledDistanceInOneDirection < 0f)
            if (changedDirection) scrolledDistanceInOneDirection = 0f
            scrolledDistanceInOneDirection += delta

            if (scrolledDistanceInOneDirection <= -SHRINK_TOGGLE_SCROLL_DISTANCE_PX && !isShrunk) {
                isShrunk = true
                scrolledDistanceInOneDirection = 0f
            } else if (scrolledDistanceInOneDirection >= SHRINK_TOGGLE_SCROLL_DISTANCE_PX && isShrunk) {
                isShrunk = false
                scrolledDistanceInOneDirection = 0f
            }

            return Offset.Zero
        }
    }
}

@Composable
fun rememberShrinkOnScrollState(): ShrinkOnScrollState = remember { ShrinkOnScrollState() }
