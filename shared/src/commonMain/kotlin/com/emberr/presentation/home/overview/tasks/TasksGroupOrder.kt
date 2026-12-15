// How the Tasks screen sorts and sections to-dos when they are grouped by priority or by due date.
package com.emberr.presentation.home.overview.tasks

import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.TaskPriority
import com.emberr.domain.tasks.reminderDateTime
import com.emberr.domain.util.time.dayOrNull
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** The due-date sections of the Tasks screen, in the order they are shown. */
internal enum class TaskDueGroup { OVERDUE, TODAY, TOMORROW, UPCOMING, NO_DATE }

/** The block's priority, or none when it isn't a to-do. */
internal fun NoteBlock.taskPriority(): TaskPriority {
    if (this is CheckboxBlock) return priority
    return TaskPriority.NONE
}

/** The block's reminder time, or null when it has none or isn't a to-do. */
private fun NoteBlock.reminderTimestampOrNull(): Long? {
    if (this is CheckboxBlock) return reminderTimestamp
    return null
}

/** The day a to-do is due: its repeat day, else its reminder's day, else its daily page's day. */
internal fun taskDay(block: NoteBlock, location: BlockLocation?, repeatDay: String?): LocalDate? {
    if (repeatDay != null) return dayOrNull(repeatDay)
    if (block is CheckboxBlock) {
        val reminderDate = block.reminderDateTime()?.date
        if (reminderDate != null) return reminderDate
    }
    if (location != null && location.isDaily) return dayOrNull(location.noteId)
    return null
}

/** Which due-date section a day falls in, compared with today. */
internal fun dueGroupOf(day: LocalDate?, today: LocalDate): TaskDueGroup = when {
    day == null -> TaskDueGroup.NO_DATE
    day < today -> TaskDueGroup.OVERDUE
    day == today -> TaskDueGroup.TODAY
    day == today.plus(DatePeriod(days = 1)) -> TaskDueGroup.TOMORROW
    else -> TaskDueGroup.UPCOMING
}

/** Orders to-dos by priority, highest first, then by due day and reminder time, with undated ones last. */
internal fun List<NoteBlock>.sortedByPriority(dayOf: (NoteBlock) -> LocalDate?): List<NoteBlock> =
    sortedWith(
        compareByDescending<NoteBlock> { block -> block.taskPriority() }
            .thenBy(nullsLast()) { block -> dayOf(block) }
            .thenBy(nullsLast()) { block -> block.reminderTimestampOrNull() }
    )

/** Orders to-dos by due-date section, then by priority, due day and reminder time, with undated ones last. */
internal fun List<NoteBlock>.sortedByDueDate(today: LocalDate, dayOf: (NoteBlock) -> LocalDate?): List<NoteBlock> =
    sortedWith(
        compareBy<NoteBlock> { block -> dueGroupOf(dayOf(block), today) }
            .thenByDescending { block -> block.taskPriority() }
            .thenBy(nullsLast()) { block -> dayOf(block) }
            .thenBy(nullsLast()) { block -> block.reminderTimestampOrNull() }
    )
