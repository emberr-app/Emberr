package com.emberr.domain.util.eventbus

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class CalendarItemRequest(
    val itemId: String,
    val shownDateString: String?,
    val birthdayPersonNoteId: String? = null
)

object WidgetCalendarItemBus {
    private val _requestedItems = MutableSharedFlow<CalendarItemRequest>(replay = 1)
    val requestedItems = _requestedItems.asSharedFlow()

    fun requestItem(itemId: String, shownDateString: String? = null, birthdayPersonNoteId: String? = null) {
        _requestedItems.tryEmit(CalendarItemRequest(itemId, shownDateString, birthdayPersonNoteId))
    }

    fun consumeRequestedItem() {
        _requestedItems.resetReplayCache()
    }
}
