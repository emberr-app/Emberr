package com.emberr.presentation.shared.editor.columns

import kotlin.test.Test
import kotlin.test.assertEquals

class ColumnWidthsTest {

    @Test
    fun aResizeKeepsThePairsCombinedShareAndStopsAtTheSmallestWidth() {
        val shares = listOf(0.5f, 0.3f, 0.2f)

        val resized = widthSharesAfterResize(shares, leftColumnIndex = 0, leftWeightWanted = 0.2f)
        assertEquals(0.2f, resized.leftShare, absoluteTolerance = 0.0001f)
        assertEquals(0.6f, resized.rightShare, absoluteTolerance = 0.0001f)

        val pushedPastTheLeftEdge = widthSharesAfterResize(shares, leftColumnIndex = 0, leftWeightWanted = 0.02f)
        assertEquals(0.1f, pushedPastTheLeftEdge.leftShare, absoluteTolerance = 0.0001f)
        assertEquals(0.7f, pushedPastTheLeftEdge.rightShare, absoluteTolerance = 0.0001f)

        val pushedPastTheRightEdge = widthSharesAfterResize(shares, leftColumnIndex = 1, leftWeightWanted = 0.49f)
        assertEquals(0.4f, pushedPastTheRightEdge.leftShare, absoluteTolerance = 0.0001f)
        assertEquals(0.1f, pushedPastTheRightEdge.rightShare, absoluteTolerance = 0.0001f)
    }

    @Test
    fun aResizeOfColumnsWithBrokenSavedSharesStartsFromEqualWidths() {
        val brokenShares = listOf(0f, -1f)

        val resized = widthSharesAfterResize(brokenShares, leftColumnIndex = 0, leftWeightWanted = 0.3f)

        assertEquals(0.3f, resized.leftShare, absoluteTolerance = 0.0001f)
        assertEquals(0.7f, resized.rightShare, absoluteTolerance = 0.0001f)
    }
}
