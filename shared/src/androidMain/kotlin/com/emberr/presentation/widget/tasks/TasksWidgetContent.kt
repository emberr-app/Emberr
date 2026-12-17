// The drawable pieces of the task list - section headings and task rows - that the widget stores and draws.
package com.emberr.presentation.widget.tasks

import com.emberr.domain.model.TaskPriority
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Everything the Tasks widget stores and draws: whether it shows completed to-dos, and its rows. */
@Serializable
data class TasksWidgetContent(
    val isShowingCompleted: Boolean,
    val rows: List<TasksWidgetRow>
)

/** One row of the Tasks widget: a section heading or a to-do. */
@Serializable
sealed interface TasksWidgetRow {
    val key: String

    /** A heading such as a note title, a daily page's date or Repeating. */
    @Serializable
    @SerialName("section")
    data class SectionHeading(
        override val key: String,
        val label: String
    ) : TasksWidgetRow

    /** One to-do with its time, repeat day, priority and whether it shows as in progress. */
    @Serializable
    @SerialName("task")
    data class Task(
        override val key: String,
        val blockId: String,
        val text: String,
        val isChecked: Boolean,
        val timeLabel: String?,
        val occurrenceDate: String? = null,
        val dayLabel: String? = null,
        val priority: TaskPriority = TaskPriority.NONE,
        val isInProgress: Boolean = false
    ) : TasksWidgetRow
}
