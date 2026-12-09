package com.emberr.domain.blockposition

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BlockPositionsTest {

    @Test
    fun positionMadeBetweenTwoOthersSortsBetweenThemEvenAfterManyDropsIntoTheSameGap() {
        assertEquals("bV", positionBetween("b", "c"))
        assertEquals("bF", positionBetween("b", "bV"))
        assertEquals("bVV", positionBetween("bV", "bW"))

        var lower = "b"
        var upper = "c"
        repeat(300) { drop ->
            val position = positionBetween(lower, upper)
            assertSortsBetween(lower, position, upper)
            if (drop % 2 == 0) upper = position else lower = position
        }

        var first = "V"
        var last = "V"
        repeat(300) {
            val newFirst = positionBetween(null, first)
            val newLast = positionBetween(last, null)
            assertSortsBetween(null, newFirst, first)
            assertSortsBetween(last, newLast, null)
            first = newFirst
            last = newLast
        }
        assertTrue(last.length <= 12, "$last grew too long after 300 appends")
    }

    @Test
    fun evenlySpreadPositionsAreSortedAndAllDifferent() {
        for (count in listOf(1, 3, 61, 62, 5000)) {
            val positions = evenlySpreadPositions(count)
            assertEquals(count, positions.size)
            positions.zipWithNext { earlier, later -> assertTrue(earlier < later, "$earlier should sort before $later") }
            positions.forEach { assertTrue(!it.endsWith('0'), "$it ends in 0") }
        }
    }

    private fun assertSortsBetween(lower: String?, position: String, upper: String?) {
        val aboveLower = lower == null || lower < position
        val belowUpper = upper == null || position < upper
        assertTrue(aboveLower && belowUpper, "$position should sort between $lower and $upper")
        assertTrue(!position.endsWith('0'), "$position ends in 0")
    }
}
