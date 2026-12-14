package com.emberr.presentation.widget.upcomingevents

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UpcomingEventsWidgetContent(
    @SerialName("events") val items: List<UpcomingItem>
)

@Serializable
data class UpcomingItem(
    @SerialName("blockId") val itemId: String,
    val title: String,
    val dateGroupKey: String,
    val dateLabel: String,
    val timeLabel: String?,
    val isOverdue: Boolean,
    val accentColorHex: String?,
    val birthdayPersonNoteId: String? = null,
    val dayLabel: String? = null,
    val weekdayShortLabel: String = "",
    val dayOfMonthLabel: String = "",
    val shownDate: String? = null
) {
    val isRepeating: Boolean get() = dayLabel != null
}
