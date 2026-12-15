package com.emberr.presentation.shared.editor.blockViews.database

import com.emberr.presentation.shared.components.drag.ViewPillDragState
import com.emberr.presentation.shared.components.drag.ViewPillSpan
import com.emberr.presentation.shared.components.drag.viewToDropBefore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DatabaseViewDragTest {

    private val viewIds = listOf("table", "board", "gallery")
    private val pillSpans = mapOf(
        "table" to ViewPillSpan(left = 0f, right = 80f),
        "board" to ViewPillSpan(left = 82f, right = 162f),
        "gallery" to ViewPillSpan(left = 164f, right = 264f)
    )

    @Test
    fun theDropGoesBeforeTheFirstPillWhoseMiddleIsRightOfThePointer() {
        assertEquals("table", viewToDropBefore(viewIds, pillSpans, pointerX = 10f))
        assertEquals("board", viewToDropBefore(viewIds, pillSpans, pointerX = 60f))
        assertEquals("gallery", viewToDropBefore(viewIds, pillSpans, pointerX = 200f))
        assertNull(viewToDropBefore(viewIds, pillSpans, pointerX = 230f))
    }

    @Test
    fun scrollingTheRowWhileDraggingMovesThePointerAndThePillWithIt() {
        val dragState = ViewPillDragState()
        dragState.pillSpans.putAll(pillSpans)
        dragState.start("board", grabXInPill = 20f)

        dragState.shiftPointerBy(30f)

        assertTrue(dragState.isDragging)
        assertEquals(132f, dragState.pointerX)
        assertEquals(30f, dragState.offsetOf("board"))
    }
}
