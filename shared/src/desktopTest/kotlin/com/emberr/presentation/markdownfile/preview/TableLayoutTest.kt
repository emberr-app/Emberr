// Checks how a table shares its width between the columns.
package com.emberr.presentation.markdownfile.preview

import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests the column widths of tables whose text does and doesn't fit. */
class TableLayoutTest {

    /** Columns are equal until one needs more, which it takes from those with room to spare. */
    @Test
    fun aColumnGrowsBeforeItWraps() {
        assertEquals(listOf(100, 100, 100), columnWidthsFor(listOf(20, 50, 100), tableWidth = 300))
        assertEquals(listOf(50, 50, 200), columnWidthsFor(listOf(20, 50, 200), tableWidth = 300))
        assertEquals(listOf(20, 80, 200), columnWidthsFor(listOf(10, 80, 200), tableWidth = 300))
    }

    /** When the text doesn't fit, short columns keep their width and the long ones share the rest. */
    @Test
    fun onlyLongColumnsWrap() {
        assertEquals(listOf(40, 130, 130), columnWidthsFor(listOf(40, 500, 900), tableWidth = 300))
        assertEquals(listOf(34, 33, 33), columnWidthsFor(listOf(60, 60, 60), tableWidth = 100))
    }
}
