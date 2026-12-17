// Reads open or completed to-dos from the database and turns them into the headings and rows the Tasks widget draws.
package com.emberr.presentation.widget.tasks

import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.dao.SpaceDao
import com.emberr.data.local.room.entity.ACCOUNT_TASKS_INBOX_NOTE_ID
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.domain.plugins.PluginSettingsRepository
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.presentation.shared.components.text.loadNoteTitleNames
import com.emberr.presentation.shared.components.text.loadShownSpaceName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import com.emberr.presentation.widget.WidgetClockFormat
import com.emberr.presentation.widget.WidgetLog
import com.emberr.presentation.widget.plugins.inProgressTodosAreOnForWidget
import com.emberr.presentation.home.overview.tasks.taskHeadingsByNoteId
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.widgets_repeating
import emberr.shared.generated.resources.widgets_note
import emberr.shared.generated.resources.widgets_untitled_task
import emberr.shared.generated.resources.widgets_today
import emberr.shared.generated.resources.widgets_tomorrow
import emberr.shared.generated.resources.widgets_yesterday
import org.jetbrains.compose.resources.getString
import com.emberr.domain.util.time.RelativeDayLabels
import com.emberr.domain.util.time.relativeDayLabel

private const val maximumTasksShown = 40
private const val maximumCharactersPerTask = 160
private const val inboxNoteTitle = "Inbox"

/** Builds the Tasks widget's rows, grouped under note, daily page and repeating headings like the Tasks screen. */
class TasksWidgetContentReader(
    private val calendarTaskRepository: CalendarTaskRepository,
    private val pluginSettingsRepository: PluginSettingsRepository,
    private val noteDao: NoteDao,
    private val spaceDao: SpaceDao,
    private val clockFormat: WidgetClockFormat
) {
    /** Emits the to-do list again whenever a to-do changes. */
    fun observeTasks(): Flow<List<CalendarTaskEntity>> =
        calendarTaskRepository.getTasksWithCurrentRepeatDays(Clock.System.todayIn(TimeZone.currentSystemDefault()))
            .flowOn(Dispatchers.IO)
            .catch { cause -> WidgetLog.e("Stopped observing the task list", cause) }

    /** Reads the to-do list once, or returns null when the database can't be read. */
    suspend fun readContentOnce(isShowingCompleted: Boolean): TasksWidgetContent? =
        withContext(Dispatchers.IO) {
            val tasks = try {
                calendarTaskRepository.getTasksWithCurrentRepeatDays(Clock.System.todayIn(TimeZone.currentSystemDefault())).first()
            } catch (cause: Exception) {
                WidgetLog.e("Could not read the task list", cause)
                return@withContext null
            }
            buildContent(tasks, isShowingCompleted)
        }

    /** Keeps only open or only completed to-dos and turns them into the widget's content. */
    suspend fun buildContent(
        tasks: List<CalendarTaskEntity>,
        isShowingCompleted: Boolean
    ): TasksWidgetContent = withContext(Dispatchers.Default) {
        val matchingTasks = tasks.filter { task -> task.isChecked == isShowingCompleted }
        TasksWidgetContent(
            isShowingCompleted = isShowingCompleted,
            rows = buildRows(matchingTasks)
        )
    }

    /** Orders the to-dos by group and adds a heading row wherever the group changes. */
    private suspend fun buildRows(tasks: List<CalendarTaskEntity>): List<TasksWidgetRow> {
        if (tasks.isEmpty()) return emptyList()

        val notesHoldingTasks = resolveNotesHoldingTasks(tasks)
        val noteTitlesById = notesHoldingTasks.associate { note -> note.noteId to note.title.trim() }
        val labels = TaskRowLabels(
            repeating = getString(Res.string.widgets_repeating),
            untitledNote = getString(Res.string.widgets_note),
            untitledTask = getString(Res.string.widgets_untitled_task),
            relativeDays = RelativeDayLabels(
                today = getString(Res.string.widgets_today),
                tomorrow = getString(Res.string.widgets_tomorrow),
                yesterday = getString(Res.string.widgets_yesterday)
            )
        )
        val noteHeadingsById = taskHeadingsByNoteId(notesHoldingTasks, resolveSpaceNames(), labels.untitledNote, loadNoteTitleNames())
        val inboxNoteIds = findInboxNoteIds(noteTitlesById)
        val showsInProgress = pluginSettingsRepository.inProgressTodosAreOnForWidget()

        val (unlabelled, labelled) = tasks.partition { task ->
            headingFor(task, noteHeadingsById, inboxNoteIds, labels) == null
        }

        val (repeatingTasks, nonRepeatingTasks) = labelled.partition { task -> task.recurrenceFrequency != null }
        val sortedRepeatingTasks = repeatingTasks.sortedWith(
            compareBy(
                { task -> task.targetDate },
                { task -> task.reminderTimestamp ?: Long.MAX_VALUE }
            )
        )
        val dailyTasks = nonRepeatingTasks
            .filter { task -> task.sourceType == TaskSource.DAILY }
            .sortedBy { task -> task.targetDate }
        val noteTasks = nonRepeatingTasks
            .filter { task -> task.sourceType != TaskSource.DAILY }
            .sortedWith(compareBy({ task -> noteHeadingsById[task.noteId].orEmpty() }, { task -> task.noteId }))

        val orderedTasks = (sortedWithinGroup(unlabelled) + sortedRepeatingTasks + dailyTasks + noteTasks)
            .take(maximumTasksShown)

        val rows = mutableListOf<TasksWidgetRow>()
        var lastHeading: String? = null

        orderedTasks.forEach { task ->
            val heading = headingFor(task, noteHeadingsById, inboxNoteIds, labels)
            if (heading != null && heading != lastHeading) {
                rows += TasksWidgetRow.SectionHeading(key = "heading:${task.blockId}", label = heading)
            }
            lastHeading = heading

            rows += TasksWidgetRow.Task(
                key = "task:${task.blockId}",
                blockId = task.blockId,
                text = task.text.trim().take(maximumCharactersPerTask).ifBlank { labels.untitledTask },
                isChecked = task.isChecked,
                timeLabel = task.reminderTimestamp?.let { timestamp -> clockFormat.clockTimeOf(timestamp) },
                occurrenceDate = task.targetDate,
                dayLabel = repeatDayLabel(task, labels),
                priority = task.priority,
                isInProgress = showsInProgress && task.isInProgress
            )
        }

        return rows
    }

    /** Sorts to-dos by reminder time, then by title, with undated ones last. */
    private fun sortedWithinGroup(tasks: List<CalendarTaskEntity>): List<CalendarTaskEntity> =
        tasks.sortedWith(
            compareBy(
                { task -> task.reminderTimestamp ?: Long.MAX_VALUE },
                { task -> task.text.lowercase() }
            )
        )

    /** Loads the notes the to-dos come from, skipping daily pages. */
    private suspend fun resolveNotesHoldingTasks(tasks: List<CalendarTaskEntity>): List<NoteMetadataEntity> {
        val noteIds = tasks
            .filter { task -> task.sourceType != TaskSource.DAILY }
            .map { task -> task.noteId }
            .distinct()
        if (noteIds.isEmpty()) return emptyList()

        return try {
            noteDao.getNotesByIds(noteIds)
        } catch (cause: Exception) {
            WidgetLog.e("Could not resolve note titles for the task list", cause)
            emptyList()
        }
    }

    /** Maps each space's id to the name it shows. */
    private suspend fun resolveSpaceNames(): Map<String, String> =
        try {
            spaceDao.getAllSpacesOnce().associate { space -> space.spaceId to loadShownSpaceName(space.displayName) }
        } catch (cause: Exception) {
            WidgetLog.e("Could not resolve space names for the task list", cause)
            emptyMap()
        }

    /** The ids of every note titled Inbox, plus the account's to-do inbox, whose to-dos show without a heading. */
    private fun findInboxNoteIds(noteTitlesById: Map<String, String>): Set<String> =
        noteTitlesById.filterValues { title -> title.equals(inboxNoteTitle, ignoreCase = true) }.keys + ACCOUNT_TASKS_INBOX_NOTE_ID

    /** The heading a to-do sits under: Repeating, its daily page's date, its note's title, or none for the inbox. */
    private fun headingFor(
        task: CalendarTaskEntity,
        noteHeadingsById: Map<String, String>,
        inboxNoteIds: Set<String>,
        labels: TaskRowLabels
    ): String? = when {
        task.recurrenceFrequency != null -> labels.repeating
        task.sourceType == TaskSource.DAILY -> relativeDayLabel(task.targetDate.orEmpty(), labels.relativeDays)
        task.noteId in inboxNoteIds -> null
        else -> noteHeadingsById[task.noteId] ?: labels.untitledNote
    }
}

/** The translated words the rows need, read once per build. */
private class TaskRowLabels(
    val repeating: String,
    val untitledNote: String,
    val untitledTask: String,
    val relativeDays: RelativeDayLabels
)

/** The day a repeating to-do's shown repeat falls on, such as Today; null for a to-do that doesn't repeat. */
private fun repeatDayLabel(task: CalendarTaskEntity, labels: TaskRowLabels): String? {
    val repeatDay = task.targetDate
    if (task.recurrenceFrequency == null || repeatDay == null) return null
    return relativeDayLabel(repeatDay, labels.relativeDays)
}
