package com.emberr.presentation.calendar

import androidx.compose.ui.graphics.Color

// Uses the "#RRGGBB" colorHex convention (no alpha) so the same
// storage format can be reused if/when this moves into Room alongside events.
data class CalendarCategory(
    val id: String,
    val name: String,
    val colorHex: String
)

fun String.toCategoryColor(): Color = try {
    Color(this.removePrefix("#").toLong(16) or 0xFF000000)
} catch (_: Exception) {
    Color.Gray
}
