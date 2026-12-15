// The ways the Tasks screen can group its unfinished to-dos.
package com.emberr.presentation.home.overview.tasks

/** Groups the Tasks screen's to-dos by their note, their priority or their due date. */
enum class TasksGrouping {
    NOTE, PRIORITY, DUE_DATE;

    companion object {
        /** The grouping saved under this name, or NOTE when nothing was saved yet. */
        fun named(name: String?): TasksGrouping = entries.firstOrNull { it.name == name } ?: NOTE
    }
}
