// Checks that a cover cropped on its sides can be moved sideways, and only sideways.
package com.emberr.presentation.shared.cover

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.emberr.domain.cover.CoverPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoverRepositionPartsTest {

    private val wideImage = IntSize(width = 2000, height = 1000)
    private val narrowFrame = IntSize(width = 300, height = 300)

    @Test
    fun aWideImageInANarrowFrameIsCroppedOnItsSidesAndCanBeMoved() {
        val hiddenSize = hiddenCoverSize(wideImage, narrowFrame)

        assertEquals(300f, hiddenSize.width)
        assertEquals(0f, hiddenSize.height)
        assertTrue(canRepositionCover(hiddenSize))
    }

    @Test
    fun draggingASideCroppedImageMovesItSidewaysAndLeavesItsHeightAlone() {
        val hiddenSize = hiddenCoverSize(wideImage, narrowFrame)

        val moved = draggedCoverPosition(CoverPosition(), dragAmount = Offset(x = 75f, y = 40f), hiddenSize = hiddenSize)

        assertEquals(CoverPosition(horizontal = 0.25f, vertical = 0.5f), moved)
    }
}
