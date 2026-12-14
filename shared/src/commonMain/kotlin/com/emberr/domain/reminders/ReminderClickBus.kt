package com.emberr.domain.reminders

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

object ReminderClickBus {

    private val _pendingReminderId = MutableStateFlow<String?>(null)
    val pendingReminderId: StateFlow<String?> = _pendingReminderId.asStateFlow()

    fun requestOpen(reminderId: String) {
        _pendingReminderId.value = reminderId
    }

    fun consumePendingReminderId(): String? = _pendingReminderId.getAndUpdate { null }
}
