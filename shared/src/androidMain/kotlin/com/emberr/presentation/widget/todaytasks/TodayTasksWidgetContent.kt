// The date heading and task rows that the widget stores and draws.
package com.emberr.presentation.widget.todaytasks

import com.emberr.domain.model.TaskPriority
import kotlinx.serialization.Serializable

/** Everything the Today's tasks widget stores and draws: the date, the done count and the rows. */
@Serializable
data class TodayTasksWidgetContent(
    val dateLabel: String,
    val rows: List<TodayTaskRow>,
    val weekdayLabel: String = "",
    val doneCount: Int = 0,
    val totalCount: Int = 0
)

/** One of today's to-dos with its time or overdue label, its priority and whether it shows as in progress. */
@Serializable
data class TodayTaskRow(
    val blockId: String,
    val title: String,
    val isChecked: Boolean,
    val scheduleLabel: String?,
    val isOverdue: Boolean,
    val occurrenceDate: String? = null,
    val priority: TaskPriority = TaskPriority.NONE,
    val isInProgress: Boolean = false
)
