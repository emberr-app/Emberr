package com.emberr.presentation.home.overview.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.ACCOUNT_TASKS_INBOX_NOTE_ID
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.markDeleted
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

class TasksViewModel(
    private val repository: NoteRepository,
    private val calendarTaskRepository: CalendarTaskRepository,
    private val reminderScheduler: ReminderScheduler,
    private val spaceRepository: SpaceRepository,
    private val activeSpaceStore: ActiveSpaceStore
) : ViewModel() {

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _activeBlocks = MutableStateFlow<List<NoteBlock>>(emptyList())
    private val _completedBlocks = MutableStateFlow<List<NoteBlock>>(emptyList())

    private val _isShowingCompleted = MutableStateFlow(false)
    val isShowingCompleted: StateFlow<Boolean> = _isShowingCompleted.asStateFlow()

    val visibleBlocks = combine(_activeBlocks, _completedBlocks, _isShowingCompleted) { active, completed, isShowing ->
        if (isShowing) completed else active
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
    private val localToggleTimestamps = mutableMapOf<String, Long>()
    private val unfinishedRepeatDaysByBlockId = MutableStateFlow<Map<String, String>>(emptyMap())
    private val finishedRepeatDaysByBlockId = MutableStateFlow<Map<String, String>>(emptyMap())

    val visibleRepeatDaysByBlockId: StateFlow<Map<String, String>> =
        combine(unfinishedRepeatDaysByBlockId, finishedRepeatDaysByBlockId, _isShowingCompleted) { unfinished, finished, isShowing ->
            if (isShowing) finished else unfinished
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
                        val isRecentToggle = (currentTime - lastToggle) < 2000L

                        if (isRecentToggle) {
                            block
                        } else {
                            val dbTask = activeTasksById[block.id]
                            if (dbTask != null) {
                                val lastEdit = localEditTimestamps[block.id] ?: 0L
                                val isRecentEdit = (currentTime - lastEdit) < 3000L || dirtyBlocks.contains(block.id)
                                val textToUse = if (isRecentEdit) (block as CheckboxBlock).text else dbTask.text
                                val reminderToUse = if (dbTask.recurrenceFrequency != null) dbTask.reminderTimestamp else (block as CheckboxBlock).reminderTimestamp
                                (block as CheckboxBlock).copy(text = textToUse, isChecked = false, reminderTimestamp = reminderToUse)
                            } else if (completedTasksById.containsKey(block.id)) {
                                null
                            } else {
                                if (sessionBlockCache.containsKey(block.id)) block else null
                            }
                        }
                    }.toMutableList()

                    activeTasks.forEach { task ->
                        val lastToggle = localToggleTimestamps[task.blockId] ?: 0L
                        if ((currentTime - lastToggle) >= 2000L && updatedList.none { it.id == task.blockId }) {
                            updatedList.add(CheckboxBlock(task.blockId, task.text, false, 0, reminderTimestamp = task.reminderTimestamp))
                        }
                    }
                    updatedList
                }

                _completedBlocks.update { currentList ->
                    val updatedList = currentList.mapNotNull { block ->
                        val lastToggle = localToggleTimestamps[block.id] ?: 0L
                        val isRecentToggle = (currentTime - lastToggle) < 2000L

                        if (isRecentToggle) {
                            block
                        } else {
                            val dbTask = completedTasksById[block.id]
                            if (dbTask != null) {
                                val lastEdit = localEditTimestamps[block.id] ?: 0L
                                val isRecentEdit = (currentTime - lastEdit) < 3000L || dirtyBlocks.contains(block.id)
                                val textToUse = if (isRecentEdit) (block as CheckboxBlock).text else dbTask.text
                                val reminderToUse = if (dbTask.recurrenceFrequency != null) dbTask.reminderTimestamp else (block as CheckboxBlock).reminderTimestamp
                                (block as CheckboxBlock).copy(text = textToUse, isChecked = true, reminderTimestamp = reminderToUse)
                            } else if (activeTasksById.containsKey(block.id)) {
                                null
                            } else {
                                if (sessionBlockCache.containsKey(block.id)) block else null
                            }
                        }
                    }.toMutableList()

                    completedTasks.forEach { task ->
                        val lastToggle = localToggleTimestamps[task.blockId] ?: 0L
                        if ((currentTime - lastToggle) >= 2000L && updatedList.none { it.id == task.blockId }) {
                            updatedList.add(CheckboxBlock(task.blockId, task.text, true, 0, reminderTimestamp = task.reminderTimestamp))
                        }
                    }
                    updatedList
                }

                _isLoading.value = false
            }
        }
    }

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

    fun toggleCheckbox(blockId: String, isChecked: Boolean) {
        val loc = blockSourceMap[blockId] ?: return
        val repeatDay = if (isChecked) unfinishedRepeatDaysByBlockId.value[blockId] else finishedRepeatDaysByBlockId.value[blockId]
        if (repeatDay != null) {
            toggleRepeatDay(blockId, repeatDay, isChecked)
            return
        }
        val timestamp = if (isChecked) System.currentTimeMillis() else null

        localToggleTimestamps[blockId] = System.currentTimeMillis()

        if (isChecked) reminderScheduler.cancel(blockId)

        var movedBlock: NoteBlock? = null
        if (isChecked) {
            _activeBlocks.update { list ->
                val target = list.find { it.id == blockId } as? CheckboxBlock
                if (target != null) movedBlock = target.copy(isChecked = true, completedAt = timestamp)
                list.filterNot { it.id == blockId }
            }
            if (movedBlock != null) _completedBlocks.update { list -> listOf(movedBlock) + list }
        } else {
            _completedBlocks.update { list ->
                val target = list.find { it.id == blockId } as? CheckboxBlock
                if (target != null) movedBlock = target.copy(isChecked = false, completedAt = timestamp)
                list.filterNot { it.id == blockId }
            }
            if (movedBlock != null) _activeBlocks.update { list -> listOf(movedBlock) + list }
        }

        viewModelScope.launch(Dispatchers.IO) {
            var saved = false
            try {
                SyncCoordinator.mutex.withLock {
                    if (loc.isDaily) {
                        val content = repository.getDailyNote(loc.noteId)
                        if (content != null) {
                            val updatedBlocks = updateBlockInList(content.blocks, blockId) {
                                it.copy(isChecked = isChecked, completedAt = timestamp)
                            }
                            val updatedContent = NoteContent(blocks = updatedBlocks)
                            repository.saveDailyNote(loc.noteId, updatedContent)
                            saved = true
                            repository.getDailyNoteMetadata(loc.noteId)?.let { dailyMeta ->
                                repository.indexDailyNote(loc.noteId, updatedContent, dailyMeta)
                            }
                        }
                    } else {
                        val meta = repository.getNoteById(loc.noteId)
                        val content = if (meta != null) repository.getNoteContent(loc.noteId) else null
                        if (meta != null && content != null) {
                            val updatedBlocks = updateBlockInList(content.blocks, blockId) {
                                it.copy(isChecked = isChecked, completedAt = timestamp)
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

            if (!saved) {
                val reverted = movedBlock as? CheckboxBlock
                if (reverted != null) {
                    if (isChecked) {
                        _completedBlocks.update { list -> list.filterNot { it.id == blockId } }
                        _activeBlocks.update { list -> listOf(reverted.copy(isChecked = false, completedAt = null)) + list }
                    } else {
                        _activeBlocks.update { list -> list.filterNot { it.id == blockId } }
                        _completedBlocks.update { list -> listOf(reverted.copy(isChecked = true, completedAt = System.currentTimeMillis())) + list }
                    }
                }
            }
        }
        AutoSyncTrigger.requestSync()
    }

    fun updateReminder(blockId: String, timestamp: Long?, allDay: AllDaySpan?) {
        val loc = blockSourceMap[blockId] ?: return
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

    private suspend fun flushDirtyBlocks() {
        val blocksToSave = dirtyBlocks.toList()
        if (blocksToSave.isEmpty()) return

        val currentBlocks = if (_isShowingCompleted.value) _completedBlocks.value else _activeBlocks.value
        val byNote = blocksToSave.groupBy { blockSourceMap[it] }
        val persisted = mutableSetOf<String>()

        try {
            SyncCoordinator.mutex.withLock {
                byNote.forEach { (loc, bIds) ->
                    if (loc != null) {
                        val content = if (loc.isDaily) repository.getDailyNote(loc.noteId)
                        else repository.getNoteContent(loc.noteId)

                        if (content == null) return@forEach

                        var updatedBlocks = content.blocks
                        bIds.forEach { bId ->
                            updatedBlocks = updateBlockInList(updatedBlocks, bId) { target ->
                                val latestText = (currentBlocks.find { it.id == bId } as? CheckboxBlock)?.text ?: target.text
                                target.copy(text = latestText)
                            }
                        }

                        val updatedContent = NoteContent(blocks = updatedBlocks)
                        if (loc.isDaily) {
                            repository.saveDailyNote(loc.noteId, updatedContent)
                            repository.getDailyNoteMetadata(loc.noteId)?.let { dailyMeta ->
                                repository.indexDailyNote(loc.noteId, updatedContent, dailyMeta)
                            }
                        } else {
                            val meta = repository.getNoteById(loc.noteId) ?: return@forEach
                            val updatedMeta = meta.copy(updatedAt = System.currentTimeMillis())
                            repository.saveNote(updatedMeta, updatedContent)
                            repository.indexNote(updatedMeta, updatedContent)
                        }
                        persisted.addAll(bIds)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            dirtyBlocks.removeAll(persisted)
        }
    }

    private fun updateBlockInList(
        blocks: List<NoteBlock>,
        targetId: String,
        updater: (CheckboxBlock) -> CheckboxBlock
    ): List<NoteBlock> {
        val now = System.currentTimeMillis()

        return blocks.map { block ->
            if (block.id == targetId && block is CheckboxBlock) {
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

    fun deleteSelectedBlocks() {
        val toDelete = _selectedBlockIds.value
        if (toDelete.isEmpty()) return

        val blocksByNote = toDelete.groupBy { blockSourceMap[it] }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                SyncCoordinator.mutex.withLock {
                    blocksByNote.forEach { (loc, blockIdsToDelete) ->
                        blockIdsToDelete.forEach { sessionBlockCache.remove(it) }
                        if (loc != null) {
                            if (loc.isDaily) {
                                val content = repository.getDailyNote(loc.noteId) ?: return@forEach
                                val updatedBlocks = content.blocks.map { block ->
                                    if (block.id in blockIdsToDelete) block.markDeleted() else block
                                }
                                val updatedContent = NoteContent(blocks = updatedBlocks)
                                repository.saveDailyNote(loc.noteId, updatedContent)
                                repository.getDailyNoteMetadata(loc.noteId)?.let { dailyMeta ->
                                    repository.indexDailyNote(loc.noteId, updatedContent, dailyMeta)
                                }
                            } else {
                                val meta = repository.getNoteById(loc.noteId) ?: return@forEach
                                val content = repository.getNoteContent(loc.noteId) ?: return@forEach
                                val updatedBlocks = content.blocks.map { block ->
                                    if (block.id in blockIdsToDelete) block.markDeleted() else block
                                }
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

    fun selectAllBlocks() {
        val currentBlocks = if (_isShowingCompleted.value) _completedBlocks.value else _activeBlocks.value
        _selectedBlockIds.value = currentBlocks.map { it.id }.toSet()
    }
}