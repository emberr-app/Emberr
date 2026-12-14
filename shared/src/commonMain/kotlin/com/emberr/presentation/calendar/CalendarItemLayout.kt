package com.emberr.presentation.calendar

import androidx.compose.foundation.layout.size
import com.emberr.domain.calendar.CalendarItem

data class PositionedItem(
    val item: CalendarItem,
    val columnIndex: Int,
    val columnCount: Int
)

/** Returns when the event or task ends, as milliseconds since 1970. */
private fun CalendarItem.endTimestamp(): Long = startTimestamp + durationMinutes * 60_000L

/** Places events and tasks side by side when their times overlap, giving each one a column and the number of columns in its group. */
fun layoutItemsForColumn(items: List<CalendarItem>): List<PositionedItem> {
    if (items.isEmpty()) return emptyList()
    val sorted = items.sortedBy { it.startTimestamp }

    val result = mutableListOf<PositionedItem>()
    var clusterColumns = mutableListOf<MutableList<CalendarItem>>()
    var clusterEnd = Long.MIN_VALUE

    /** Saves the items of the current overlapping group with their columns, then starts a new empty group. */
    fun flushCluster() {
        val columnCount = clusterColumns.size
        if (columnCount == 0) return
        clusterColumns.forEachIndexed { columnIndex, column ->
            column.forEach { item -> result.add(PositionedItem(item, columnIndex, columnCount)) }
        }
        clusterColumns = mutableListOf()
        clusterEnd = Long.MIN_VALUE
    }

    for (item in sorted) {
        if (clusterColumns.isNotEmpty() && item.startTimestamp >= clusterEnd) {
            flushCluster()
        }
        val targetColumn = clusterColumns.firstOrNull { column -> column.last().endTimestamp() <= item.startTimestamp }
        if (targetColumn != null) {
            targetColumn.add(item)
        } else {
            clusterColumns.add(mutableListOf(item))
        }
        clusterEnd = maxOf(clusterEnd, item.endTimestamp())
    }
    flushCluster()

    return result
}
