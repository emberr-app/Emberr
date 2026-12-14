package com.emberr.presentation.widget

import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.isTask
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.widgets_untitled_event
import emberr.shared.generated.resources.widgets_untitled_task
import org.jetbrains.compose.resources.getString

class WidgetItemTitles(
    private val untitledEventTitle: String,
    private val untitledTaskTitle: String
) {
    fun shownTitleOf(item: CalendarItem, maximumCharacters: Int): String =
        item.title.trim().take(maximumCharacters).ifBlank { if (item.isTask) untitledTaskTitle else untitledEventTitle }
}

suspend fun readWidgetItemTitles(): WidgetItemTitles =
    WidgetItemTitles(
        untitledEventTitle = getString(Res.string.widgets_untitled_event),
        untitledTaskTitle = getString(Res.string.widgets_untitled_task)
    )
