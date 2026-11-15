package com.emberr.presentation.shared.canvas

import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.domain.canvas.CanvasContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CanvasHistoryTest {

    private fun node(nodeId: String, x: Float = 0f, text: String = "", updatedAt: Long = 1L) = CanvasNodeEntity(
        nodeId = nodeId,
        noteId = "canvas-1",
        x = x,
        y = 0f,
        width = 200f,
        height = 100f,
        text = text,
        createdAt = 1L,
        updatedAt = updatedAt
    )

    @Test
    fun undoingAMoveOnlyTouchesTheMovedBoxAndLeavesAnotherDevicesEditAlone() {
        val history = CanvasHistory()
        val start = CanvasContent(nodes = listOf(node("a", x = 0f), node("b", text = "before")))
        history.beginStep(start)
        history.recordTouchedNode("a")
        val afterMoveAndRemoteEdit = CanvasContent(nodes = listOf(node("a", x = 300f), node("b", text = "edited on another device")))

        val step = assertNotNull(history.takeStepToUndo(afterMoveAndRemoteEdit))

        assertEquals(setOf("a"), step.nodesBefore.keys)
        assertEquals(0f, step.nodesBefore.getValue("a")?.x)
        assertEquals(300f, step.nodesAfter.getValue("a")?.x)
    }

    @Test
    fun aStepThatTouchedNothingOrEndedWhereItStartedIsNotRemembered() {
        val history = CanvasHistory()
        val content = CanvasContent(nodes = listOf(node("a", updatedAt = 1L)))

        history.beginStep(content)
        history.beginStep(content)
        history.recordTouchedNode("a")
        val sameButRestamped = CanvasContent(nodes = listOf(node("a", updatedAt = 99L)))

        assertNull(history.takeStepToUndo(sameButRestamped))
    }

    @Test
    fun aNewChangeAfterUndoClearsTheRedoStack() {
        val history = CanvasHistory()
        history.beginStep(CanvasContent())
        history.recordTouchedNode("a")
        history.takeStepToUndo(CanvasContent(nodes = listOf(node("a"))))

        history.beginStep(CanvasContent())
        history.recordTouchedNode("b")
        history.beginStep(CanvasContent(nodes = listOf(node("b"))))

        assertNull(history.takeStepToRedo(CanvasContent(nodes = listOf(node("b")))))
    }
}
