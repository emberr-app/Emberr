package com.emberr.domain.util.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

object DailyDaysOpenInEditor {

    private val openDayByEditor = MutableStateFlow<Map<Any, String>>(emptyMap())

    fun showDay(editor: Any, dateString: String) {
        openDayByEditor.update { it + (editor to dateString) }
    }

    fun closeEditor(editor: Any) {
        openDayByEditor.update { it - editor }
    }

    fun openDays(): Set<String> = openDayByEditor.value.values.toSet()
}
