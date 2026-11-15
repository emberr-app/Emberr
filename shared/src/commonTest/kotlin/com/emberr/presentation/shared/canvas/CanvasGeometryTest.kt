package com.emberr.presentation.shared.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CanvasGeometryTest {

    private val density = 2f

    private fun assertClose(expected: Offset, actual: Offset) {
        assertTrue((expected - actual).getDistance() < 0.001f, "expected $expected but was $actual")
    }

    @Test
    fun screenToWorldUndoesWorldToScreen() {
        val viewport = CanvasViewport(panOffset = Offset(37f, -12f), zoom = 1.7f)
        val world = Offset(120f, 45f)

        assertClose(world, viewport.screenToWorld(viewport.worldToScreen(world, density), density))
    }

    @Test
    fun zoomingKeepsThePointUnderTheCursorInPlace() {
        val viewport = CanvasViewport(panOffset = Offset(50f, 80f), zoom = 1f)
        val cursor = Offset(300f, 200f)
        val worldUnderCursor = viewport.screenToWorld(cursor, density)

        val zoomed = viewport.zoomedAround(cursor, zoomFactor = 1.5f, density = density)

        assertEquals(1.5f, zoomed.zoom)
        assertClose(cursor, zoomed.worldToScreen(worldUnderCursor, density))
    }

    @Test
    fun draggingAnEdgeMovesOnlyThatEdgeAndStopsAtTheMinimumSize() {
        val box = Rect(left = 100f, top = 100f, right = 300f, bottom = 200f)
        val leftEdge = CanvasResizeEdges(left = true, top = false, right = false, bottom = false)
        val bottomRightCorner = CanvasResizeEdges(left = false, top = false, right = true, bottom = true)

        assertEquals(Rect(60f, 100f, 300f, 200f), box.resizedBy(leftEdge, Offset(-40f, 25f), 80f, 40f))
        assertEquals(Rect(220f, 100f, 300f, 200f), box.resizedBy(leftEdge, Offset(500f, 0f), 80f, 40f))
        assertEquals(Rect(100f, 100f, 350f, 260f), box.resizedBy(bottomRightCorner, Offset(50f, 60f), 80f, 40f))
        assertEquals(Rect(100f, 100f, 180f, 140f), box.resizedBy(bottomRightCorner, Offset(-900f, -900f), 80f, 40f))
    }

    @Test
    fun fittingTheBoardShowsAWholeLongMindMapButLeavesOutAFarAwayBox() {
        val mindMapBoxes = (0 until 10).map { step -> rectCenteredOn(Offset(step * 500f, 0f), 250f, 80f) }
        val farAwayBox = rectCenteredOn(Offset(0f, 20_000f), 250f, 80f)
        val boardSize = Size(1200f, 800f)
        val boardArea = Rect(Offset.Zero, boardSize)

        val viewport = canvasViewportFittingLargestChain(mindMapBoxes + farAwayBox, boardSize, density)!!

        mindMapBoxes.forEach { box ->
            val boxOnScreen = viewport.worldRectToScreen(box, density)
            assertTrue(boardArea.contains(boxOnScreen.topLeft) && boardArea.contains(boxOnScreen.bottomRight), "$boxOnScreen is cut off")
        }
        assertTrue(!viewport.worldRectToScreen(farAwayBox, density).overlaps(boardArea))
    }
}
