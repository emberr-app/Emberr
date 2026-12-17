// Loads and changes the to-dos shown on the Tasks screen.
package com.emberr.presentation.home.overview.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.ACCOUNT_TASKS_INBOX_NOTE_ID
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.data.local.room.entity.toAllDaySpan
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.domain.tasks.withRepeat
import com.emberr.domain.util.time.dayOrNull
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.TaskPriority
import com.emberr.domain.model.idsTickedWithSubtasks
import com.emberr.domain.model.idsWithEverythingInside
import com.emberr.domain.model.idsWithSubtasksInside
import com.emberr.domain.model.markDeleted
import com.emberr.domain.model.openSubtasksInside
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.space.ActiveSpaceStore
import com.emberr.domain.space.SpaceRepository
import com.emberr.domain.sync.AutoSyncTrigger
import com.emberr.domain.util.sync.SyncCoordinator
import com.emberr.domain.util.sync.SyncEventBus
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.domain.reminders.scheduleTaskReminder
import com.emberr.presentation.shared.components.text.loadNoteTitleNames
import com.emberr.presentation.shared.components.text.loadShownSpaceName
import com.emberr.presentation.shared.editor.FocusRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.overview_tasks_note
import org.jetbrains.compose.resources.getString
import emberr.shared.generated.resources.notifications_task_reminder
import emberr.shared.generated.resources.notifications_daily_note
import emberr.shared.generated.resources.notifications_unfinished_task

data class BlockLocation(val noteId: String, val isDaily: Boolean)

private const val RECENT_LOCAL_EDIT_MILLIS = 3000L
private const val RECENT_TOGGLE_MILLIS = 2000L

class TasksViewModel(
    private val repository: NoteRepository,
    private val calendarTaskRepository: CalendarTaskRepository,
    private val reminderScheduler: ReminderScheduler,
    private val spaceRepository: SpaceRepository,
    private val activeSpaceStore: ActiveSpaceStore,
    private val settingsManager: SettingsManager
) : ViewModel() {

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _activeBlocks = MutableStateFlow<List<NoteBlock>>(emptyList())
    private val _completedBlocks = MutableStateFlow<List<NoteBlock>>(emptyList())

    private val _isShowingCompleted = MutableStateFlow(false)
    val isShowingCompleted: StateFlow<Boolean> = _isShowingCompleted.asStateFlow()

    private val _grouping = MutableStateFlow(
        TasksGrouping.named(settingsManager.getTasksGroupingName())
    )
    val grouping: StateFlow<TasksGrouping> = _grouping.asStateFlow()

    private val _taskNesting = MutableStateFlow(TaskNesting())
    val taskNesting: StateFlow<TaskNesting> = _taskNesting.asStateFlow()

    val visibleBlocks = combine(_activeBlocks, _completedBlocks, _isShowingCompleted, _taskNesting) { active, completed, isShowing, nesting ->
        if (isShowing) {
            tasksShownWithTheirFamilies(shownList = completed, otherList = active, parentIdsBySubtaskId = nesting.parentIdsBySubtaskId)
        } else {
            tasksShownWithTheirFamilies(shownList = active, otherList = completed, parentIdsBySubtaskId = nesting.parentIdsBySubtaskId)
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _selectedBlockIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedBlockIds: StateFlow<Set<String>> = _selectedBlockIds.asStateFlow()

    private val _focusRequest = MutableStateFlow<FocusRequest?>(null)
    val focusRequest: StateFlow<FocusRequest?> = _focusRequest.asStateFlow()

    private val blockSourceMap = mutableMapOf<String, BlockLocation>()
    private val sessionBlockCache = mutableMapOf<String, BlockLocation>()

    private val _blockLocations = MutableStateFlow<Map<String, BlockLocation>>(emptyMap())
    val blockLocations: StateFlow<Map<String, BlockLocation>> = _blockLocations.asStateFlow()

    private val localEditTimestamps = mutableMapOf<String, Long>()
    private val localReminderEditTimestamps = mutableMapOf<String, Long>()
    private val localToggleTimestamps = mutableMapOf<String, Long>()
    private val unfinishedRepeatDaysByBlockId = MutableStateFlow<Map<String, String>>(emptyMap())
    private val finishedRepeatDaysByBlockId = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Repeat days of the shown list's to-dos plus those of subtasks shown from the other list; the shown list's day wins. */
    val visibleRepeatDaysByBlockId: StateFlow<Map<String, String>> =
        combine(unfinishedRepeatDaysByBlockId, finishedRepeatDaysByBlockId, _isShowingCompleted) { unfinished, finished, isShowing ->
            if (isShowing) unfinished + finished else finished + unfinished
        }.stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

    private var typingJob: Job? = null
    private val dirtyBlocks = mutableSetOf<String>()
    private var focusedBlockId: String? = null

    val allLinkableNotes = repository.getAllLinkableNotes()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val notesHoldingTasks: StateFlow<List<NoteMetadataEntity>> = _blockLocations
        .map { locations -> locations.values.filterNot { it.isDaily }.map { it.noteId }.distinct().sorted() }
        .distinctUntilChanged()
        .flatMapLatest { noteIds -> repository.observeNotesByIds(noteIds) }
        .catch { cause -> cause.printStackTrace() }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val noteTitlesById: StateFlow<Map<String, String>> = notesHoldingTasks
        .map { notes -> notes.associate { it.noteId to it.title } }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

    val noteHeadingsById: StateFlow<Map<String, String>> =
        combine(notesHoldingTasks, spaceRepository.observeSpaces()) { notes, spaces ->
            taskHeadingsByNoteId(
                notes = notes,
                spaceNamesById = spaces.associate { it.spaceId to loadShownSpaceName(it.displayName) },
                untitledNoteHeading = getString(Res.string.overview_tasks_note),
                noteTitleNames = loadNoteTitleNames()
            )
        }
            .catch { cause -> cause.printStackTrace() }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

    fun createLinkedNote(title: String): String {
        val newNoteId = UUID.randomUUID().toString()

        val metadata = NoteMetadataEntity(
            noteId = newNoteId,
            title = title,
            icon = null,
            folderId = null,
            isDaily = false,
            dateString = null,
            isSubNote = true,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            filePath = "note_$newNoteId.json",
            snippet = ""
        )

        val focusedTaskLocation = focusedBlockId?.let { blockSourceMap[it] }
        viewModelScope.launch(Dispatchers.IO) {
            val content = NoteContent(blocks = emptyList())
            val parentSpaceId = when {
                focusedTaskLocation == null -> null
                focusedTaskLocation.isDaily -> ACCOUNT_SPACE_ID
                else -> repository.getNoteById(focusedTaskLocation.noteId)?.spaceId
            }
            if (parentSpaceId == null) repository.saveNote(metadata, content) else repository.saveNoteInSpace(parentSpaceId, metadata, content)
            repository.indexNote(metadata, content)
        }

        return newNoteId
    }

    suspend fun getNoteMetadata(noteId: String) = repository.getNoteById(noteId)

    init {
        loadAllTasks()
        viewModelScope.launch {
            activeSpaceStore.activeSpaceId.drop(1).collect { clearSelectionAndFocus() }
        }
    }

    private fun clearSelectionAndFocus() {
        clearSelection()
        clearFocusRequest()
        focusedBlockId = null
    }

    @OptIn(DelicateCoroutinesApi::class)
    override fun onCleared() {
        super.onCleared()
        typingJob?.cancel()
        if (dirtyBlocks.isNotEmpty()) {
            GlobalScope.launch(Dispatchers.IO + NonCancellable) {
                flushDirtyBlocks()
            }
        }
    }

    fun loadAllTasks() {
        viewModelScope.launch {
            _isLoading.value = true

            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            calendarTaskRepository.getTasksWithCurrentRepeatDaysInActiveSpaceAndAccount(today).collectLatest { allTasks ->
                val (completedTasks, activeTasks) = allTasks.partition { it.isChecked }
                val activeTasksById = activeTasks.associateBy { it.blockId }
                val completedTasksById = completedTasks.associateBy { it.blockId }
                unfinishedRepeatDaysByBlockId.value = repeatDaysByBlockId(activeTasks)
                finishedRepeatDaysByBlockId.value = repeatDaysByBlockId(completedTasks)
                _taskNesting.value = TaskNesting.of(allTasks)
                val currentTime = System.currentTimeMillis()
                val dailyNoteIds = allTasks.filter { it.sourceType == TaskSource.DAILY }.map { it.noteId }.distinct()
                val dailyNoteDatesById = repository.observeNotesByIds(dailyNoteIds).first().associate { note -> note.noteId to note.dateString }

                allTasks.forEach { task ->
                    val isDaily = task.sourceType == TaskSource.DAILY
                    val noteKey = if (isDaily) dailyNoteDatesById[task.noteId] ?: task.targetDate.orEmpty() else task.noteId
                    blockSourceMap[task.blockId] = BlockLocation(noteKey, isDaily)
                    sessionBlockCache.remove(task.blockId)
                }

                blockSourceMap.putAll(sessionBlockCache)
                _blockLocations.value = blockSourceMap.toMap()

                _activeBlocks.update { currentList ->
                    val updatedList = currentList.mapNotNull { block ->
                        val lastToggle = localToggleTimestamps[block.id] ?: 0L
                        val isRecentToggle = (currentTime - lastToggle) < RECENT_TOGGLE_MILLIS

                        if (isRecentToggle) {
                            block
                        } else {
                            val dbTask = activeTasksById[block.id]
                            if (dbTask != null) {
                                val lastEdit = localEditTimestamps[block.id] ?: 0L
                                val isRecentEdit = (currentTime - lastEdit) < RECENT_LOCAL_EDIT_MILLIS || dirtyBlocks.contains(block.id)
                                val textToUse = if (isRecentEdit) (block as CheckboxBlock).text else dbTask.text
                                (block as CheckboxBlock).withReminderFrom(dbTask, currentTime)
                                    .copy(text = textToUse, isChecked = false, priorityName = dbTask.priority.name, isInProgress = dbTask.isInProgress)
                            } else if (completedTasksById.containsKey(block.id)) {
                                null
                            } else {
                                if (sessionBlockCache.containsKey(block.id)) block else null
                            }
                        }
                    }.toMutableList()

                    activeTasks.forEach { task ->
                        val lastToggle = localToggleTimestamps[task.blockId] ?: 0L
                        if ((currentTime - lastToggle) >= RECENT_TOGGLE_MILLIS && updatedList.none { it.id == task.blockId }) {
                            updatedList.add(task.toShownCheckbox(isChecked = false))
                        }
                    }
                    updatedList
                }

                _completedBlocks.update { currentList ->
                    val updatedList = currentList.mapNotNull { block ->
                        val lastToggle = localToggleTimestamps[block.id] ?: 0L
                        val isRecentToggle = (currentTime - lastToggle) < RECENT_TOGGLE_MILLIS

                        if (isRecentToggle) {
                            block
                        } else {
                            val dbTask = completedTasksById[block.id]
                            if (dbTask != null) {
                                val lastEdit = localEditTimestamps[block.id] ?: 0L
                                val isRecentEdit = (currentTime - lastEdit) < RECENT_LOCAL_EDIT_MILLIS || dirtyBlocks.contains(block.id)
                                val textToUse = if (isRecentEdit) (block as CheckboxBlock).text else dbTask.text
                                (block as CheckboxBlock).withReminderFrom(dbTask, currentTime)
                                    .copy(text = textToUse, isChecked = true, priorityName = dbTask.priority.name)
                            } else if (activeTasksById.containsKey(block.id)) {
                                null
                            } else {
                                if (sessionBlockCache.containsKey(block.id)) block else null
                            }
                        }
                    }.toMutableList()

                    completedTasks.forEach { task ->
                        val lastToggle = localToggleTimestamps[task.blockId] ?: 0L
                        if ((currentTime - lastToggle) >= RECENT_TOGGLE_MILLIS && updatedList.none { it.id == task.blockId }) {
                            updatedList.add(task.toShownCheckbox(isChecked = true))
                        }
                    }
                    updatedList
                }

                _isLoading.value = false
            }
        }
    }

    /** Takes the reminder and repeat from the database, except for a reminder changed on this screen in the last few seconds. */
    private fun CheckboxBlock.withReminderFrom(dbTask: CalendarTaskEntity, currentTime: Long): CheckboxBlock {
        val lastReminderEdit = localReminderEditTimestamps[id] ?: 0L
        val isRecentReminderEdit = (currentTime - lastReminderEdit) < RECENT_LOCAL_EDIT_MILLIS
        if (dbTask.recurrenceFrequency == null && isRecentReminderEdit) return this
        return copy(reminderTimestamp = dbTask.reminderTimestamp, allDay = dbTask.toAllDaySpan(), recurrenceRule = dbTask.toRecurrenceRule())
    }

    /** The to-do as the Tasks list shows it, built from its calendar row. */
    private fun CalendarTaskEntity.toShownCheckbox(isChecked: Boolean): CheckboxBlock = CheckboxBlock(
        id = blockId,
        text = text,
        isChecked = isChecked,
        reminderTimestamp = reminderTimestamp,
        allDay = toAllDaySpan(),
        recurrenceRule = toRecurrenceRule(),
        priorityName = priority.name,
        isInProgress = isInProgress
    )

    fun toggleCompletedView() {
        _isShowingCompleted.value = !_isShowingCompleted.value
        clearSelection()
    }

    private suspend fun getOrCreateInbox(): Pair<NoteMetadataEntity, NoteContent> {
        val inboxNote = repository.getNoteById(ACCOUNT_TASKS_INBOX_NOTE_ID)
        if (inboxNote != null) {
            val content = repository.getNoteContent(inboxNote.noteId) ?: NoteContent(blocks = emptyList())
            return Pair(inboxNote.copy(trashedAt = null), content)
        }
        val now = System.currentTimeMillis()
        val newInboxNote = NoteMetadataEntity(
            noteId = ACCOUNT_TASKS_INBOX_NOTE_ID, title = "Inbox", icon = "📥", folderId = null,
            isDaily = false, dateString = null, createdAt = now,
            updatedAt = now, filePath = "", snippet = "Saved tasks."
        )
        return Pair(newInboxNote, NoteContent(blocks = emptyList()))
    }

    fun insertNewReminder() {
        _isShowingCompleted.value = false
        viewModelScope.launch(Dispatchers.IO) {
            var newId: String? = null
            try {
                // getOrCreateInbox()'s read and this save must be one atomic unit under the lock, or a
                // concurrent writer of the Inbox note between them gets silently overwritten
                SyncCoordinator.mutex.withLock {
                    val (inboxMeta, content) = getOrCreateInbox()
                    val id = UUID.randomUUID().toString()
                    newId = id
                    val newBlock = CheckboxBlock(id = id, text = "", isChecked = false, indentationLevel = 0, completedAt = null)

                    val location = BlockLocation(noteId = inboxMeta.noteId, isDaily = false)
                    blockSourceMap[id] = location
                    sessionBlockCache[id] = location
                    _blockLocations.value = blockSourceMap.toMap()

                    _activeBlocks.update { currentList ->
                        listOf(newBlock) + currentList
                    }

                    val updatedBlocks = listOf(newBlock) + content.blocks
                    val updatedMeta = inboxMeta.copy(updatedAt = System.currentTimeMillis())
                    val updatedContent = NoteContent(blocks = updatedBlocks)
                    repository.saveNoteInSpace(ACCOUNT_SPACE_ID, updatedMeta, updatedContent)
                    repository.indexNote(updatedMeta, updatedContent)

                    _focusRequest.value = FocusRequest(id = id)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                newId?.let { id ->
                    blockSourceMap.remove(id)
                    sessionBlockCache.remove(id)
                    _activeBlocks.update { currentList -> currentList.filterNot { it.id == id } }
                }
            }
        }
    }

    private fun repeatDaysByBlockId(tasks: List<CalendarTaskEntity>): Map<String, String> =
        tasks
            .filter { task -> task.recurrenceFrequency != null }
            .mapNotNull { task -> task.targetDate?.let { day -> task.blockId to day } }
            .toMap()

    private fun toggleRepeatDay(blockId: String, repeatDay: String, isChecked: Boolean) {
        val fromList = if (isChecked) _activeBlocks else _completedBlocks
        val toList = if (isChecked) _completedBlocks else _activeBlocks
        val original = fromList.value.find { it.id == blockId } as? CheckboxBlock ?: return
        val replacedInToList = toList.value.find { it.id == blockId }

        fromList.update { list -> list.filterNot { it.id == blockId } }
        toList.update { list -> listOf(original.copy(isChecked = isChecked)) + list.filterNot { it.id == blockId } }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                calendarTaskRepository.upsertOccurrenceCompletion(blockId, repeatDay, isChecked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                toList.update { list -> listOfNotNull(replacedInToList) + list.filterNot { it.id == blockId } }
                fromList.update { list -> listOf(original) + list }
            }
        }
    }

    /** Moves a to-do between the open and done lists at once, then saves it in its note and moves it back if saving fails. */
    fun toggleCheckbox(blockId: String, isChecked: Boolean) {
        val location = blockSourceMap[blockId] ?: return
        val repeatDay = if (isChecked) unfinishedRepeatDaysByBlockId.value[blockId] else finishedRepeatDaysByBlockId.value[blockId]
        if (repeatDay != null) {
            toggleRepeatDay(blockId, repeatDay, isChecked)
            return
        }
        setChecked(location, setOf(blockId), isChecked)
    }

    /** How many unchecked, non-repeating subtasks sit inside this to-do. */
    fun countOpenSubtasks(blockId: String): Int =
        allLoadedTasks().openSubtasksInside(blockId, _taskNesting.value.parentIdsBySubtaskId).size

    /** Checks a non-repeating to-do and every open subtask inside it, all in the to-do's note. */
    fun checkTaskWithSubtasks(blockId: String) {
        val location = blockSourceMap[blockId] ?: return
        val idsToCheck = allLoadedTasks().idsTickedWithSubtasks(blockId, _taskNesting.value.parentIdsBySubtaskId)
        setChecked(location, idsToCheck, isChecked = true)
    }

    /** Every to-do in the open and done lists, whichever one the screen shows. */
    private fun allLoadedTasks(): List<NoteBlock> = _activeBlocks.value + _completedBlocks.value

    /** Moves these non-repeating to-dos of one note between the open and done lists at once, then saves them and moves them back if saving fails. */
    private fun setChecked(location: BlockLocation, blockIds: Set<String>, isChecked: Boolean) {
        val now = System.currentTimeMillis()
        val timestamp = if (isChecked) now else null

        blockIds.forEach { blockId -> localToggleTimestamps[blockId] = now }

        if (isChecked) blockIds.forEach { blockId -> reminderScheduler.cancel(blockId) }

        val movedBlocks = if (isChecked) {
            moveTasks(_activeBlocks, _completedBlocks, blockIds) { block -> block.withChecked(true).copy(completedAt = timestamp) }
        } else {
            moveTasks(_completedBlocks, _activeBlocks, blockIds) { block -> block.copy(isChecked = false, completedAt = timestamp) }
        }

        // Saves the check in the to-do's note off the main thread, holding the sync lock so sync can't overwrite it.
        viewModelScope.launch(Dispatchers.IO) {
            var saved = false
            try {
                SyncCoordinator.mutex.withLock {
                    if (location.isDaily) {
                        val content = repository.getDailyNote(location.noteId)
                        if (content != null) {
                            val updatedBlocks = updateBlocksInList(content.blocks, blockIds) {
                                it.withChecked(isChecked).copy(completedAt = timestamp)
                            }
                            val updatedContent = NoteContent(blocks = updatedBlocks)
                            repository.saveDailyNote(location.noteId, updatedContent)
                            saved = true
                            repository.getDailyNoteMetadata(location.noteId)?.let { dailyMeta ->
                                repository.indexDailyNote(location.noteId, updatedContent, dailyMeta)
                            }
                        }
                    } else {
                        val meta = repository.getNoteById(location.noteId)
                        val content = if (meta != null) repository.getNoteContent(location.noteId) else null
                        if (meta != null && content != null) {
                            val updatedBlocks = updateBlocksInList(content.blocks, blockIds) {
                                it.withChecked(isChecked).copy(completedAt = timestamp)
                            }
                            val updatedMeta = meta.copy(updatedAt = System.currentTimeMillis())
                            val updatedContent = NoteContent(blocks = updatedBlocks)
                            repository.saveNote(updatedMeta, updatedContent)
                            saved = true
                            repository.indexNote(updatedMeta, updatedContent)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }

            if (!saved && movedBlocks.isNotEmpty()) {
                if (isChecked) {
                    moveTasks(_completedBlocks, _activeBlocks, blockIds) { block -> block.copy(isChecked = false, completedAt = null) }
                } else {
                    moveTasks(_activeBlocks, _completedBlocks, blockIds) { block -> block.copy(isChecked = true, completedAt = System.currentTimeMillis()) }
                }
            }
        }
        AutoSyncTrigger.requestSync()
    }

    /** Moves these to-dos from one list to the top of the other, changed by change, and returns the moved ones. */
    private fun moveTasks(
        from: MutableStateFlow<List<NoteBlock>>,
        to: MutableStateFlow<List<NoteBlock>>,
        blockIds: Set<String>,
        change: (CheckboxBlock) -> CheckboxBlock
    ): List<CheckboxBlock> {
        var movedBlocks = emptyList<CheckboxBlock>()
        from.update { list ->
            val changedBlocks = mutableListOf<CheckboxBlock>()
            for (block in list) {
                if (block.id in blockIds && block is CheckboxBlock) changedBlocks += change(block)
            }
            movedBlocks = changedBlocks
            list.filterNot { block -> block.id in blockIds }
        }
        if (movedBlocks.isNotEmpty()) to.update { list -> movedBlocks + list }
        return movedBlocks
    }

    fun updateReminder(blockId: String, timestamp: Long?, allDay: AllDaySpan?) {
        val loc = blockSourceMap[blockId] ?: return
        localReminderEditTimestamps[blockId] = System.currentTimeMillis()
        var blockText = ""
        var previousTimestamp: Long? = null
        var recurrenceRule: RecurrenceRule? = null

        _activeBlocks.update { list ->
            list.map {
                if (it.id == blockId && it is CheckboxBlock) {
                    blockText = it.text
                    previousTimestamp = it.reminderTimestamp
                    recurrenceRule = it.recurrenceRule
                    it.copy(reminderTimestamp = timestamp, allDay = allDay)
                } else it
            }
        }
        _completedBlocks.update { list ->
            list.map {
                if (it.id == blockId && it is CheckboxBlock) {
                    blockText = it.text
                    previousTimestamp = it.reminderTimestamp
                    recurrenceRule = it.recurrenceRule
                    it.copy(reminderTimestamp = timestamp, allDay = allDay)
                } else it
            }
        }

        val targetDateString = timestamp?.let {
            Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                var notificationTitle = getString(Res.string.notifications_task_reminder)

                if (loc.isDaily && targetDateString != null && targetDateString != loc.noteId) {
                    val homeContent = repository.getDailyNote(loc.noteId)
                    val homeBlock = homeContent?.blocks?.firstOrNull { it.id == blockId } as? CheckboxBlock
                    val updatedBlock = (homeBlock ?: CheckboxBlock(id = blockId))
                        .copy(reminderTimestamp = timestamp, allDay = allDay, updatedAt = System.currentTimeMillis())

                    SyncCoordinator.mutex.withLock {
                        val targetBlocks = repository.getDailyNote(targetDateString)?.blocks ?: emptyList()
                        val newTargetBlocks = if (targetBlocks.any { it.id == blockId }) {
                            targetBlocks.map { if (it.id == blockId) updatedBlock else it }
                        } else {
                            listOf(updatedBlock) + targetBlocks
                        }
                        val targetContent = NoteContent(blocks = newTargetBlocks)
                        repository.saveDailyNote(targetDateString, targetContent)
                        repository.getDailyNoteMetadata(targetDateString)?.let { targetMeta ->
                            repository.indexDailyNote(targetDateString, targetContent, targetMeta)
                        }

                        if (homeContent != null) {
                            val homeUpdatedContent = NoteContent(blocks = homeContent.blocks.map { if (it.id == blockId) it.markDeleted() else it })
                            repository.saveDailyNote(loc.noteId, homeUpdatedContent)
                            repository.getDailyNoteMetadata(loc.noteId)?.let { homeMeta ->
                                repository.indexDailyNote(loc.noteId, homeUpdatedContent, homeMeta)
                            }
                        }
                    }

                    blockSourceMap[blockId] = loc.copy(noteId = targetDateString)
                    _blockLocations.value = blockSourceMap.toMap()
                    SyncEventBus.emitBlockMoved(blockId, fromDateString = loc.noteId, toDateString = targetDateString)
                    notificationTitle = repository.getDailyNoteMetadata(targetDateString)?.title?.ifBlank { getString(Res.string.notifications_daily_note) } ?: getString(Res.string.notifications_daily_note)
                } else if (loc.isDaily) {
                    var saved = false
                    SyncCoordinator.mutex.withLock {
                        val content = repository.getDailyNote(loc.noteId) ?: return@withLock
                        val updatedBlocks = updateBlockInList(content.blocks, blockId) {
                            it.copy(reminderTimestamp = timestamp, allDay = allDay)
                        }
                        val updatedContent = NoteContent(blocks = updatedBlocks)
                        repository.saveDailyNote(loc.noteId, updatedContent)
                        saved = true
                        repository.getDailyNoteMetadata(loc.noteId)?.let { dailyMeta ->
                            repository.indexDailyNote(loc.noteId, updatedContent, dailyMeta)
                        }
                    }
                    if (!saved) return@launch
                    notificationTitle = repository.getDailyNoteMetadata(loc.noteId)?.title?.ifBlank { getString(Res.string.notifications_daily_note) } ?: getString(Res.string.notifications_daily_note)
                } else {
                    var savedMeta: NoteMetadataEntity? = null
                    SyncCoordinator.mutex.withLock {
                        val meta = repository.getNoteById(loc.noteId) ?: return@withLock
                        val content = repository.getNoteContent(loc.noteId) ?: return@withLock
                        val updatedBlocks = updateBlockInList(content.blocks, blockId) {
                            it.copy(reminderTimestamp = timestamp, allDay = allDay)
                        }
                        val updatedMeta = meta.copy(updatedAt = System.currentTimeMillis())
                        val updatedContent = NoteContent(blocks = updatedBlocks)
                        repository.saveNote(updatedMeta, updatedContent)
                        repository.indexNote(updatedMeta, updatedContent)
                        savedMeta = meta
                    }
                    val meta = savedMeta ?: return@launch
                    notificationTitle = meta.title.ifBlank { getString(Res.string.notifications_task_reminder) }
                }

                if (timestamp != null) {
                    reminderScheduler.scheduleTaskReminder(
                        blockId, notificationTitle, blockText.ifBlank { getString(Res.string.notifications_unfinished_task) }, timestamp, allDay, recurrenceRule
                    )
                } else {
                    reminderScheduler.cancel(blockId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                val revert = previousTimestamp
                _activeBlocks.update { list -> list.map { if (it.id == blockId && it is CheckboxBlock) it.copy(reminderTimestamp = revert) else it } }
                _completedBlocks.update { list -> list.map { if (it.id == blockId && it is CheckboxBlock) it.copy(reminderTimestamp = revert) else it } }
            }
        }
    }

    /** Saves how a to-do repeats in its note, then reuses updateReminder to save the matching reminder and reschedule its notification. */
    fun updateRepeat(blockId: String, rule: RecurrenceRule?) {
        val location = blockSourceMap[blockId] ?: return
        localReminderEditTimestamps[blockId] = System.currentTimeMillis()
        val previousRule = shownCheckbox(blockId)?.recurrenceRule
        updateShownCheckbox(blockId) { it.copy(recurrenceRule = rule) }

        // Saves the repeat into the to-do's note off the main thread, then updates the reminder from the saved to-do.
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val savedBlock = SyncCoordinator.mutex.withLock { saveRepeat(location, blockId, rule) }
                if (savedBlock == null) {
                    updateShownCheckbox(blockId) { it.copy(recurrenceRule = previousRule) }
                    return@launch
                }
                withContext(Dispatchers.Main) {
                    updateShownCheckbox(blockId) { it.copy(recurrenceRule = savedBlock.recurrenceRule) }
                    updateReminder(blockId, savedBlock.reminderTimestamp, savedBlock.allDay)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                updateShownCheckbox(blockId) { it.copy(recurrenceRule = previousRule) }
            }
        }
    }

    /** Saves the repeat on the to-do in its note and returns the saved to-do, or null when the to-do or its note is gone. */
    private suspend fun saveRepeat(location: BlockLocation, blockId: String, rule: RecurrenceRule?): CheckboxBlock? {
        val content = loadContent(location) ?: return null
        val storedBlock = content.blocks.firstOrNull { it.id == blockId } as? CheckboxBlock ?: return null
        val dailyPageDate = if (location.isDaily) dayOrNull(location.noteId) else null
        val repeatingBlock = storedBlock.withRepeat(rule, dailyPageDate) ?: return storedBlock
        val updatedContent = NoteContent(blocks = updateBlockInList(content.blocks, blockId) { repeatingBlock })
        if (!saveContent(location, updatedContent)) return null
        return repeatingBlock
    }

    /** Shows the to-dos grouped this way and remembers the choice on this device. */
    fun chooseGrouping(grouping: TasksGrouping) {
        _grouping.value = grouping
        settingsManager.saveTasksGroupingName(grouping.name)
    }

    /** Shows the new priority at once, saves it in the to-do's note, and puts the old one back if saving fails. */
    fun updatePriority(blockId: String, priority: TaskPriority) {
        val location = blockSourceMap[blockId] ?: return
        val previousPriority = shownCheckbox(blockId)?.priority ?: TaskPriority.NONE
        updateShownCheckbox(blockId) { it.copy(priorityName = priority.name) }

        // Saves the priority into the to-do's note off the main thread.
        viewModelScope.launch(Dispatchers.IO) {
            try {
                SyncCoordinator.mutex.withLock { savePriority(location, blockId, priority) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                updateShownCheckbox(blockId) { it.copy(priorityName = previousPriority.name) }
            }
        }
    }

    /** Shows the to-do in progress or not started at once, saves it in its note, and puts the old state back if saving fails; a done to-do is unchecked first. */
    fun updateInProgress(blockId: String, isInProgress: Boolean) {
        val location = blockSourceMap[blockId] ?: return
        val isDone = shownCheckbox(blockId)?.isChecked == true
        if (isInProgress && isDone) toggleCheckbox(blockId, isChecked = false)
        updateShownCheckbox(blockId) { it.copy(isInProgress = isInProgress) }

        // Saves the in-progress mark into the to-do's note off the main thread.
        viewModelScope.launch(Dispatchers.IO) {
            try {
                SyncCoordinator.mutex.withLock { saveInProgress(location, blockId, isInProgress) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                updateShownCheckbox(blockId) { it.copy(isInProgress = !isInProgress) }
            }
        }
    }

    /** Saves the in-progress mark on the to-do in its note; does nothing when the note is gone. */
    private suspend fun saveInProgress(location: BlockLocation, blockId: String, isInProgress: Boolean) {
        val content = loadContent(location) ?: return
        val updatedContent = NoteContent(
            blocks = updateBlockInList(content.blocks, blockId) { it.withInProgress(isInProgress) }
        )
        saveContent(location, updatedContent)
    }

    /** Saves the priority on the to-do in its note; does nothing when the note is gone. */
    private suspend fun savePriority(location: BlockLocation, blockId: String, priority: TaskPriority) {
        val content = loadContent(location) ?: return
        val updatedContent = NoteContent(
            blocks = updateBlockInList(content.blocks, blockId) { it.copy(priorityName = priority.name) }
        )
        saveContent(location, updatedContent)
    }

    /** Loads the blocks of the note or daily page that holds the to-do. */
    private suspend fun loadContent(location: BlockLocation): NoteContent? {
        if (location.isDaily) return repository.getDailyNote(location.noteId)
        return repository.getNoteContent(location.noteId)
    }

    /** Saves the note or daily page that holds the to-do; returns false when the note is gone. */
    private suspend fun saveContent(location: BlockLocation, content: NoteContent): Boolean {
        if (location.isDaily) {
            repository.saveDailyNote(location.noteId, content)
            return true
        }
        val meta = repository.getNoteById(location.noteId) ?: return false
        repository.saveNote(meta.copy(updatedAt = System.currentTimeMillis()), content)
        return true
    }

    /** The to-do as the screen shows it right now, in either list. */
    private fun shownCheckbox(blockId: String): CheckboxBlock? {
        val shownBlock = allLoadedTasks().firstOrNull { it.id == blockId }
        return shownBlock as? CheckboxBlock
    }

    /** Changes one to-do in the lists the screen shows, without saving. */
    private fun updateShownCheckbox(blockId: String, change: (CheckboxBlock) -> CheckboxBlock) {
        val changeInList = { list: List<NoteBlock> ->
            list.map { block -> if (block.id == blockId && block is CheckboxBlock) change(block) else block }
        }
        _activeBlocks.update(changeInList)
        _completedBlocks.update(changeInList)
    }

    fun updateBlockText(blockId: String, newText: String) {
        val loc = blockSourceMap[blockId]
        if (loc == null) { /* Possibly reload tasks if block is unknown */ }

        localEditTimestamps[blockId] = System.currentTimeMillis()
        dirtyBlocks.add(blockId)

        _activeBlocks.update { list -> list.map { if (it.id == blockId && it is CheckboxBlock) it.copy(text = newText) else it } }
        _completedBlocks.update { list -> list.map { if (it.id == blockId && it is CheckboxBlock) it.copy(text = newText) else it } }

        typingJob?.cancel()
        typingJob = viewModelScope.launch(Dispatchers.IO) {
            delay(800.milliseconds)
            flushDirtyBlocks()
        }
    }

    /** Saves the typed text of every edited to-do into its note, keeping the ones that couldn't be saved for the next try. */
    private suspend fun flushDirtyBlocks() {
        val blocksToSave = dirtyBlocks.toList()
        if (blocksToSave.isEmpty()) return

        val byNote = blocksToSave.groupBy { blockSourceMap[it] }
        val persisted = mutableSetOf<String>()

        try {
            SyncCoordinator.mutex.withLock {
                byNote.forEach { (location, blockIds) ->
                    if (location != null) {
                        val content = if (location.isDaily) repository.getDailyNote(location.noteId)
                        else repository.getNoteContent(location.noteId)

                        if (content == null) return@forEach

                        var updatedBlocks = content.blocks
                        blockIds.forEach { blockId ->
                            updatedBlocks = updateBlockInList(updatedBlocks, blockId) { target ->
                                val latestText = shownCheckbox(blockId)?.text ?: target.text
                                target.copy(text = latestText)
                            }
                        }

                        val updatedContent = NoteContent(blocks = updatedBlocks)
                        if (location.isDaily) {
                            repository.saveDailyNote(location.noteId, updatedContent)
                            repository.getDailyNoteMetadata(location.noteId)?.let { dailyMeta ->
                                repository.indexDailyNote(location.noteId, updatedContent, dailyMeta)
                            }
                        } else {
                            val meta = repository.getNoteById(location.noteId) ?: return@forEach
                            val updatedMeta = meta.copy(updatedAt = System.currentTimeMillis())
                            repository.saveNote(updatedMeta, updatedContent)
                            repository.indexNote(updatedMeta, updatedContent)
                        }
                        persisted.addAll(blockIds)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            dirtyBlocks.removeAll(persisted)
        }
    }

    /** Changes one to-do in a note's blocks and stamps it as just updated. */
    private fun updateBlockInList(
        blocks: List<NoteBlock>,
        targetId: String,
        updater: (CheckboxBlock) -> CheckboxBlock
    ): List<NoteBlock> = updateBlocksInList(blocks, setOf(targetId), updater)

    /** Changes the to-dos with these ids in a note's blocks and stamps them as just updated. */
    private fun updateBlocksInList(
        blocks: List<NoteBlock>,
        targetIds: Set<String>,
        updater: (CheckboxBlock) -> CheckboxBlock
    ): List<NoteBlock> {
        val now = System.currentTimeMillis()

        return blocks.map { block ->
            if (block.id in targetIds && block is CheckboxBlock) {
                updater(block).copy(updatedAt = now)
            } else {
                block
            }
        }
    }

    fun handleEnter(id: String, textBefore: String, textAfter: String) {
        val originalLoc = blockSourceMap[id] ?: return

        val newId = UUID.randomUUID().toString()
        val newBlock = CheckboxBlock(newId, textAfter, false, 0)

        _activeBlocks.update { list ->
            val idx = list.indexOfFirst { it.id == id }
            if (idx == -1) return@update list
            val newList = list.toMutableList()
            newList[idx] = (list[idx] as CheckboxBlock).copy(text = textBefore)
            newList.add(idx + 1, newBlock)
            newList
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val isParentInbox = (originalLoc.noteId == ACCOUNT_TASKS_INBOX_NOTE_ID)

                val inboxLoc = BlockLocation(noteId = ACCOUNT_TASKS_INBOX_NOTE_ID, isDaily = false)
                blockSourceMap[newId] = inboxLoc
                sessionBlockCache[newId] = inboxLoc
                _blockLocations.value = blockSourceMap.toMap()
                localEditTimestamps[newId] = System.currentTimeMillis()

                SyncCoordinator.mutex.withLock {
                    val (inboxMeta, inboxContent) = getOrCreateInbox()
                    if (isParentInbox) {
                        val dbIdx = inboxContent.blocks.indexOfFirst { it.id == id }
                        val updatedInboxBlocks = if (dbIdx != -1) {
                            val mutableInbox = inboxContent.blocks.toMutableList()
                            mutableInbox[dbIdx] = (mutableInbox[dbIdx] as CheckboxBlock).copy(text = textBefore)
                            mutableInbox.add(dbIdx + 1, newBlock)
                            mutableInbox
                        } else {
                            listOf(newBlock) + inboxContent.blocks
                        }
                        val updatedInboxMeta = inboxMeta.copy(updatedAt = System.currentTimeMillis())
                        val updatedInboxContent = NoteContent(blocks = updatedInboxBlocks)
                        repository.saveNoteInSpace(ACCOUNT_SPACE_ID, updatedInboxMeta, updatedInboxContent)
                        repository.indexNote(updatedInboxMeta, updatedInboxContent)
                    } else {
                        if (originalLoc.isDaily) {
                            val content = repository.getDailyNote(originalLoc.noteId)
                            if (content != null) {
                                val updatedBlocks = updateBlockInList(content.blocks, id) { it.copy(text = textBefore) }
                                val updatedContent = NoteContent(blocks = updatedBlocks)
                                repository.saveDailyNote(originalLoc.noteId, updatedContent)
                                repository.getDailyNoteMetadata(originalLoc.noteId)?.let { dailyMeta ->
                                    repository.indexDailyNote(originalLoc.noteId, updatedContent, dailyMeta)
                                }
                            }
                        } else {
                            val meta = repository.getNoteById(originalLoc.noteId)
                            val content = repository.getNoteContent(originalLoc.noteId)
                            if (meta != null && content != null) {
                                val updatedBlocks = updateBlockInList(content.blocks, id) { it.copy(text = textBefore) }
                                val updatedMeta = meta.copy(updatedAt = System.currentTimeMillis())
                                val updatedContent = NoteContent(blocks = updatedBlocks)
                                repository.saveNote(updatedMeta, updatedContent)
                                repository.indexNote(updatedMeta, updatedContent)
                            }
                        }

                        val updatedInboxBlocks = listOf(newBlock) + inboxContent.blocks
                        val updatedInboxMeta = inboxMeta.copy(updatedAt = System.currentTimeMillis())
                        val updatedInboxContent = NoteContent(blocks = updatedInboxBlocks)
                        repository.saveNoteInSpace(ACCOUNT_SPACE_ID, updatedInboxMeta, updatedInboxContent)
                        repository.indexNote(updatedInboxMeta, updatedInboxContent)
                    }
                }

                _focusRequest.value = FocusRequest(id = newId)
            } catch (e: Exception) {
                e.printStackTrace()
                blockSourceMap.remove(newId)
                sessionBlockCache.remove(newId)
                localEditTimestamps.remove(newId)
                _activeBlocks.update { list ->
                    val newList = list.toMutableList()
                    newList.removeAll { it.id == newId }
                    val originalIdx = newList.indexOfFirst { it.id == id }
                    if (originalIdx != -1) {
                        newList[originalIdx] = (newList[originalIdx] as CheckboxBlock).copy(text = textBefore + textAfter)
                    }
                    newList
                }
            }
        }
    }

    fun handleBackspaceOnEmpty(id: String) {
        var focusPrevId: String? = null
        var removedIndex = -1
        var removedBlock: NoteBlock? = null

        _activeBlocks.update { list ->
            val idx = list.indexOfFirst { it.id == id }
            if (idx == -1) return@update list

            if (list.size > 1) {
                focusPrevId = if (idx > 0) list[idx - 1].id else list[idx + 1].id
            }

            removedIndex = idx
            removedBlock = list[idx]
            val newList = list.toMutableList()
            newList.removeAt(idx)
            newList
        }

        if (focusPrevId != null) {
            _focusRequest.value = null
            _focusRequest.value = FocusRequest(id = focusPrevId, placeCursorAtEnd = true)
        }

        val loc = blockSourceMap[id] ?: return
        sessionBlockCache.remove(id)

        viewModelScope.launch(Dispatchers.IO) {
            try {
                SyncCoordinator.mutex.withLock {
                    if (loc.isDaily) {
                        val content = repository.getDailyNote(loc.noteId) ?: return@withLock
                        val updatedBlocks = content.blocks.map { if (it.id == id) it.markDeleted() else it }
                        val updatedContent = NoteContent(blocks = updatedBlocks)
                        repository.saveDailyNote(loc.noteId, updatedContent)
                        repository.getDailyNoteMetadata(loc.noteId)?.let { dailyMeta ->
                            repository.indexDailyNote(loc.noteId, updatedContent, dailyMeta)
                        }
                    } else {
                        val meta = repository.getNoteById(loc.noteId) ?: return@withLock
                        val content = repository.getNoteContent(loc.noteId) ?: return@withLock
                        val updatedBlocks = content.blocks.map { if (it.id == id) it.markDeleted() else it }
                        val updatedMeta = meta.copy(updatedAt = System.currentTimeMillis())
                        val updatedContent = NoteContent(blocks = updatedBlocks)
                        repository.saveNote(updatedMeta, updatedContent)
                        repository.indexNote(updatedMeta, updatedContent)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                val toRestore = removedBlock
                if (toRestore != null) {
                    sessionBlockCache[id] = loc
                    _activeBlocks.update { list ->
                        val insertAt = removedIndex.coerceIn(0, list.size)
                        list.toMutableList().apply { add(insertAt, toRestore) }
                    }
                }
            }
        }
    }

    /** The selected to-dos with everything indented inside them, read from their notes in note order and skipping notes that are gone, or an empty list when reading fails. */
    suspend fun selectedBlocksWithEverythingInside(): List<NoteBlock> =
        withContext(Dispatchers.IO) {
            val chosenIds = _taskNesting.value.parentIdsBySubtaskId.idsWithSubtasksInside(_selectedBlockIds.value)
            try {
                chosenIds.groupBy { blockSourceMap[it] }.flatMap { (location, idsInNote) ->
                    liveBlocksWithEverythingInside(location, idsInNote.toSet())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                emptyList()
            }
        }

    /** The live blocks of one note that are these ids or sit inside them, or none when the note is unknown or gone. */
    private suspend fun liveBlocksWithEverythingInside(location: BlockLocation?, blockIds: Set<String>): List<NoteBlock> {
        if (location == null) return emptyList()
        val content = loadContent(location)
        if (content == null) return emptyList()
        val idsWithInsides = content.blocks.idsWithEverythingInside(blockIds)
        return content.blocks.filter { block -> block.id in idsWithInsides && !block.isDeleted }
    }

    /** These blocks with the given ones and everything indented inside them marked deleted. */
    private fun blocksMarkedDeletedWithEverythingInside(blocks: List<NoteBlock>, blockIds: Set<String>): List<NoteBlock> {
        val idsToDelete = blocks.idsWithEverythingInside(blockIds)
        return blocks.map { block -> if (block.id in idsToDelete) block.markDeleted() else block }
    }

    /** Deletes the selected to-dos from their notes with everything indented inside them, as deleting them in the note does. */
    fun deleteSelectedBlocks() {
        val toDelete = _taskNesting.value.parentIdsBySubtaskId.idsWithSubtasksInside(_selectedBlockIds.value)
        if (toDelete.isEmpty()) return

        val blocksByNote = toDelete.groupBy { blockSourceMap[it] }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                SyncCoordinator.mutex.withLock {
                    blocksByNote.forEach { (location, blockIdsToDelete) ->
                        blockIdsToDelete.forEach { sessionBlockCache.remove(it) }
                        if (location != null) {
                            if (location.isDaily) {
                                val content = repository.getDailyNote(location.noteId) ?: return@forEach
                                val updatedBlocks = blocksMarkedDeletedWithEverythingInside(content.blocks, blockIdsToDelete.toSet())
                                val updatedContent = NoteContent(blocks = updatedBlocks)
                                repository.saveDailyNote(location.noteId, updatedContent)
                                repository.getDailyNoteMetadata(location.noteId)?.let { dailyMeta ->
                                    repository.indexDailyNote(location.noteId, updatedContent, dailyMeta)
                                }
                            } else {
                                val meta = repository.getNoteById(location.noteId) ?: return@forEach
                                val content = repository.getNoteContent(location.noteId) ?: return@forEach
                                val updatedBlocks = blocksMarkedDeletedWithEverythingInside(content.blocks, blockIdsToDelete.toSet())
                                val updatedMeta = meta.copy(updatedAt = System.currentTimeMillis())
                                val updatedContent = NoteContent(blocks = updatedBlocks)
                                repository.saveNote(updatedMeta, updatedContent)
                                repository.indexNote(updatedMeta, updatedContent)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            clearSelection()
        }
    }

    fun toggleSelection(id: String) { _selectedBlockIds.update { if (it.contains(id)) it - id else it + id } }
    fun clearSelection() { _selectedBlockIds.value = emptySet() }
    fun clearFocusRequest() { _focusRequest.value = null }

    fun setFocusedBlock(id: String) {
        focusedBlockId = id
    }

    /** Selects every to-do the list shows, including subtasks shown from the other list. */
    fun selectAllBlocks() {
        _selectedBlockIds.value = visibleBlocks.value.map { it.id }.toSet()
    }
}