package com.emberr.presentation.widget.calendaragenda

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CalendarAgendaWidgetContent(
    val shownMonth: String,
    val monthLabel: String,
    val weekdayLabels: List<String>,
    val weeks: List<List<AgendaDayCell>>,
    @SerialName("events") val items: List<AgendaItem>
)

@Serializable
data class AgendaDayCell(
    val dayNumber: Int?,
    val isToday: Boolean,
    @SerialName("hasEvents") val hasItems: Boolean
)

@Serializable
data class AgendaItem(
    @SerialName("blockId") val itemId: String,
    val title: String,
    val whenLabel: String,
    val isDone: Boolean,
    val accentColorHex: String?,
    val birthdayPersonNoteId: String? = null,
    val occurrenceDate: String? = null,
    val isRepeating: Boolean = false,
    val dayLabel: String? = null,
    val shownDate: String? = null
)
