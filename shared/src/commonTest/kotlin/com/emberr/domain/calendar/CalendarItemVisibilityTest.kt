package com.emberr.domain.calendar

import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.TaskSource
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CalendarItemVisibilityTest {

    private fun eventIn(categoryId: String?) = CalendarItem(
        kind = CalendarItemKind.Event,
        id = "event-$categoryId",
        title = "Event",
        dateString = "2026-10-21",
        occurrenceDateString = "2026-10-21",
        startTimestamp = 0L,
        durationMinutes = 30,
        allDay = null,
        recurrenceRule = null,
        categoryId = categoryId
    )

    private fun taskIn(spaceId: String, source: TaskSource, categoryId: String?) = CalendarItem(
        kind = CalendarItemKind.Task,
        id = "$spaceId-$categoryId",
        title = "To-do",
        dateString = "2026-10-21",
        occurrenceDateString = "2026-10-21",
        startTimestamp = 0L,
        durationMinutes = 30,
        allDay = null,
        recurrenceRule = null,
        categoryId = categoryId,
        taskNoteId = "note",
        taskSource = source,
        taskSpaceId = spaceId
    )

    @Test
    fun itemsWhoseCategoryWasDeletedFollowTheNoCategoryToggle() {
        val visibility = CalendarItemVisibility(
            hiddenVisibilityKeys = setOf(NO_CATEGORY_VISIBILITY_KEY),
            existingCategoryIds = setOf("work")
        )

        assertTrue(visibility.isShown(taskIn("space-a", TaskSource.NOTE, "work")))
        assertFalse(visibility.isShown(taskIn("space-a", TaskSource.NOTE, null)))
        assertFalse(visibility.isShown(eventIn("deleted-category")))
    }

    @Test
    fun hidingTasksHidesEveryTaskButNoEvent() {
        val visibility = CalendarItemVisibility(
            hiddenVisibilityKeys = setOf(TASKS_VISIBILITY_KEY),
            existingCategoryIds = setOf("work")
        )

        assertFalse(visibility.isShown(taskIn("space-a", TaskSource.NOTE, "work")))
        assertFalse(visibility.isShown(taskIn(ACCOUNT_SPACE_ID, TaskSource.DAILY, null)))
        assertTrue(visibility.isShown(eventIn("work")))
        assertTrue(visibility.isShown(eventIn(null)))
    }

    @Test
    fun hidingASpaceHidesOnlyThatSpacesNoteTasks() {
        val visibility = CalendarItemVisibility(
            hiddenVisibilityKeys = setOf(spaceVisibilityKeyFor("space-w")),
            existingCategoryIds = setOf("work")
        )

        assertFalse(visibility.isShown(taskIn("space-w", TaskSource.NOTE, "work")))
        assertTrue(visibility.isShown(taskIn("space-p", TaskSource.NOTE, "work")))
        assertTrue(visibility.isShown(taskIn(ACCOUNT_SPACE_ID, TaskSource.DAILY, "work")))
        assertTrue(visibility.isShown(eventIn("work")))
    }
}
