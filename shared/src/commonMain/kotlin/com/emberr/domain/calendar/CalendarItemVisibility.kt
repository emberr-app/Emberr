package com.emberr.domain.calendar

import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID

const val NO_CATEGORY_VISIBILITY_KEY = "no_category_$ACCOUNT_SPACE_ID"
const val TASKS_VISIBILITY_KEY = "tasks"

fun spaceVisibilityKeyFor(spaceId: String): String = "space_$spaceId"

data class CalendarItemVisibility(
    val hiddenVisibilityKeys: Set<String>,
    val existingCategoryIds: Set<String>
) {
    val areTasksShown: Boolean
        get() = TASKS_VISIBILITY_KEY !in hiddenVisibilityKeys

    val areBirthdaysShown: Boolean
        get() = BIRTHDAYS_CATEGORY_ID !in hiddenVisibilityKeys

    fun isShown(item: CalendarItem): Boolean = when (item.kind) {
        CalendarItemKind.Event -> isCategoryShown(item.categoryId)
        CalendarItemKind.Task -> areTasksShown && isCategoryShown(item.categoryId) && !isHiddenBySpace(item)
        CalendarItemKind.Birthday -> areBirthdaysShown
    }

    private fun isHiddenBySpace(task: CalendarItem): Boolean {
        val spaceId = task.taskSpaceId ?: return false
        return task.taskSource == TaskSource.NOTE && spaceVisibilityKeyFor(spaceId) in hiddenVisibilityKeys
    }

    private fun isCategoryShown(categoryId: String?): Boolean = categoryVisibilityKeyFor(categoryId) !in hiddenVisibilityKeys

    private fun categoryVisibilityKeyFor(categoryId: String?): String =
        if (categoryId != null && categoryId in existingCategoryIds) categoryId else NO_CATEGORY_VISIBILITY_KEY
}
