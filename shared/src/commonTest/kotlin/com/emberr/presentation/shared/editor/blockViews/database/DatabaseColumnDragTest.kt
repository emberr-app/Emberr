// Tests for dragging database table columns: where a dropped column lands, and how fast the view scrolls near an edge.
package com.emberr.presentation.shared.editor.blockViews.database

import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.PropertyType
import com.emberr.presentation.shared.editor.blockViews.database.table.HeaderSpan
import com.emberr.presentation.shared.editor.blockViews.database.table.columnToDropBefore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DatabaseColumnDragTest {

    private val notesColumn = DatabaseColumnTarget.NotesTitle
    private val statusColumn = DatabaseColumnTarget.Property(PropertyType.STATUS)
    private val dateColumn = DatabaseColumnTarget.Property(PropertyType.DATE)
    private val tagsColumn = DatabaseColumnTarget.Property(PropertyType.TAGS)
    private val columns = listOf(notesColumn, statusColumn, dateColumn, tagsColumn)
    private val headerSpans = mapOf(
        notesColumn to HeaderSpan(left = 0f, right = 240f),
        statusColumn to HeaderSpan(left = 240f, right = 420f),
        dateColumn to HeaderSpan(left = 420f, right = 600f),
        tagsColumn to HeaderSpan(left = 600f, right = 780f)
    )

    @Test
    fun theDropGoesBeforeTheFirstColumnWhoseMiddleIsRightOfThePointer() {
        assertEquals(notesColumn, columnToDropBefore(columns, headerSpans, pointerX = 20f))
        assertEquals(statusColumn, columnToDropBefore(columns, headerSpans, pointerX = 250f))
        assertEquals(dateColumn, columnToDropBefore(columns, headerSpans, pointerX = 400f))
        assertEquals(tagsColumn, columnToDropBefore(columns, headerSpans, pointerX = 689f))
    }

    @Test
    fun droppingPastTheMiddleOfTheLastColumnGoesToTheEnd() {
        assertNull(columnToDropBefore(columns, headerSpans, pointerX = 700f))
        assertNull(columnToDropBefore(columns, headerSpans, pointerX = 5000f))
    }

    @Test
    fun autoScrollOnlyHappensNearAnEdgeAndSpeedsUpTowardsIt() {
        assertEquals(0f, edgeAutoScrollStep(pointerInViewport = 500f, viewportWidth = 1000f, edgeWidth = 50f, maxStep = 10f))
        assertEquals(-5f, edgeAutoScrollStep(pointerInViewport = 25f, viewportWidth = 1000f, edgeWidth = 50f, maxStep = 10f))
        assertEquals(5f, edgeAutoScrollStep(pointerInViewport = 975f, viewportWidth = 1000f, edgeWidth = 50f, maxStep = 10f))
    }
}
