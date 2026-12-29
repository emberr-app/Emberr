// View model for the daily page editor: loads, saves and shows one day's blocks plus repeating daily to-dos.
package com.emberr.presentation.daily

import androidx.lifecycle.viewModelScope
import com.emberr.domain.calendar.NewItemDefaultsRepository
import com.emberr.domain.people.PeopleRepository
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.data.local.room.entity.datesShownOn
import com.emberr.data.local.room.entity.locationCoordinates
import com.emberr.data.local.room.entity.personNoteIdList
import com.emberr.data.local.room.entity.toAllDaySpan
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.domain.model.*
import com.emberr.domain.book.BookTitleSource
import com.emberr.domain.movie.MovieTitleSource
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.PropertyRepository
import com.emberr.domain.repository.TaskDetails
import com.emberr.domain.table.DeviceTableLayoutStore
import com.emberr.domain.tasks.recurrenceRuleForReminderAt
import com.emberr.domain.util.eventbus.AiEventBus
import com.emberr.domain.util.voice.AudioRecorder
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.media.WebImageFetcher
import com.emberr.domain.util.sync.DailyDaysOpenInEditor
import com.emberr.domain.util.sync.NoteSyncEvent
import com.emberr.domain.util.sync.SyncCoordinator
import com.emberr.domain.util.sync.SyncEventBus
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.currentDayFlow
import com.emberr.domain.util.eventbus.VoiceTaskEventBus
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.presentation.shared.FirstContentRenderSignal
import com.emberr.presentation.shared.editor.BaseEditorViewModel
import com.emberr.presentation.shared.editor.FocusRequest
import com.emberr.presentation.shared.editor.blocksShownInEditor
import com.emberr.presentation.shared.editor.columns.noteColumnLayoutOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.number
import kotlinx.coroutines.flow.flatMapLatest
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

/** Edits the page of the selected day, and moves its to-dos to another day when their date changes. */
@OptIn(ExperimentalCoroutinesApi::class)
class DailyEditorViewModel(
    repository: NoteRepository,
    calendarTaskRepository: CalendarTaskRepository,
    propertyRepository: PropertyRepository,
    mediaStorageHelper: MediaStorageHelper,
    webImageFetcher: WebImageFetcher,
    reminderScheduler: ReminderScheduler,
    audioRecorder: AudioRecorder,
    appScope: CoroutineScope,
    deviceTableLayoutStore: DeviceTableLayoutStore,
    movieTitleSource: MovieTitleSource,
    bookTitleSource: BookTitleSource,
    peopleRepository: PeopleRepository,
    newItemDefaultsRepository: NewItemDefaultsRepository
) : BaseEditorViewModel(repository, calendarTaskRepository, propertyRepository, mediaStorageHelper, webImageFetcher, reminderScheduler, audioRecorder, appScope, deviceTableLayoutStore, movieTitleSource, bookTitleSource, peopleRepository, newItemDefaultsRepository) {

    // Date state
    private val _currentDateString = MutableStateFlow<String?>(null)
    private var currentDateString: String?
        get() = _currentDateString.value
        set(value) { _currentDateString.value = value }
    override val dailyPageDate: LocalDate?
        get() = currentDateString?.let(LocalDate::parse)
    private val _selectedDate =
        MutableStateFlow(Clock.System.todayIn(TimeZone.currentSystemDefault()))
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()
    private var lastSeenToday = _selectedDate.value

    /** Today's date, kept up to date while a screen collects it. */
    val today: StateFlow<LocalDate> = currentDayFlow()
        .onEach { newToday -> moveToNewDayIfShowingOldToday(newToday) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), lastSeenToday)

    /** Opens the new day when midnight passes while the page is still showing the old today. */
    private fun moveToNewDayIfShowingOldToday(newToday: LocalDate) {
        val previousToday = lastSeenToday
        lastSeenToday = newToday
        if (newToday != previousToday && _selectedDate.value == previousToday) {
            selectDate(newToday)
        }
    }

    private val _loadedDateString = MutableStateFlow<String?>(null)
    val loadedDateString: StateFlow<String?> = _loadedDateString.asStateFlow()

    // Preview cache
    private val _dayPreviews = MutableStateFlow<Map<String, DayPreview>>(emptyMap())
    val dayPreviews: StateFlow<Map<String, DayPreview>> = _dayPreviews.asStateFlow()

    private fun cachePreviewBlocks(dateString: String, blocks: List<NoteBlock>) {
        val preview = DayPreview(
            blocks = blocksShownInEditor(blocks),
            columnLayout = noteColumnLayoutOf(blocks, drawsRowsSideBySide = isDesktopPlatform)
        )
        _dayPreviews.update { it + (dateString to preview) }
    }

    private fun ensureTrailingEmptyBlock(blocks: List<NoteBlock>, dateString: String): List<NoteBlock> {
        if (blocks.isEmpty() || blocks.lastOrNull() !is TextBlock || (blocks.lastOrNull() as? TextBlock)?.text?.isNotEmpty() == true) {
            val cached = _dayPreviews.value[dateString]?.blocks
            val cachedTail = cached?.lastOrNull() as? TextBlock
            val tailId = if (cachedTail != null && cachedTail.text.isEmpty()) {
                cachedTail.id // Reuse the ID
            } else {
                UUID.randomUUID().toString()
            }
            return blocks + listOf(TextBlock(id = tailId, text = ""))
        }
        return blocks
    }

    fun prefetchDateIfNeeded(dateString: String) {
        if (_dayPreviews.value.containsKey(dateString)) return
        viewModelScope.launch(Dispatchers.IO) { refreshPreviewCacheEntry(dateString) }
    }

    // Reloads a single date's preview from the repository, overwriting any stale cached entry for it
    private suspend fun refreshPreviewCacheEntry(dateString: String) {
        repository.waitUntilDailyNotesAreInAccount()
        val pinnedContent = repository.getDailyNote("global_pinned")
        val pinnedBlocks = pinnedContent?.blocks?.filter { !it.isDeleted } ?: emptyList()

        val content = repository.getDailyNote(dateString)
        val blocks = content?.blocks?.filter { !it.isDeleted } ?: emptyList()

        var merged = pinnedBlocks + (if (isNoteActuallyEmpty(blocks)) emptyList() else blocks)
        merged = ensureTrailingEmptyBlock(merged, dateString)

        val resolved = blocksReadyToShow(merged)
        cachePreviewBlocks(dateString, resolved)
    }

    // Strips a single known block out of in-memory state directly rather than reloading the whole note,
    // so it can't be undone by a pending autosave still holding the note's content from before the edit.
    private fun removeBlockLocally(blockId: String, dateString: String) {
        if (dateString == currentDateString) {
            _blocks.update { blocks -> blocks.filterNot { it.id == blockId } }
        }
        if (dateString in _dayPreviews.value.keys) {
            _dayPreviews.update { cache ->
                val existing = cache[dateString] ?: return@update cache
                cache + (dateString to existing.copy(blocks = existing.blocks.filterNot { it.id == blockId }))
            }
        }
    }

    // Merges a single moved/edited block into in-memory state by id, fetching just that block from disk
    // rather than reloading the whole note - if this date is the open page and its in-memory snapshot is
    // never told about the block, a later selectDate/autosave would overwrite the file with the stale
    // snapshot and silently erase the block that was just written from elsewhere (e.g. Calendar)
    private suspend fun upsertBlockLocally(blockId: String, dateString: String) {
        val diskBlock = repository.getDailyNote(dateString)?.blocks?.firstOrNull { it.id == blockId } ?: return

        if (dateString == currentDateString) {
            _blocks.update { blocks ->
                if (blocks.any { it.id == blockId }) {
                    blocks.map { if (it.id == blockId) diskBlock else it }
                } else {
                    blocks + diskBlock
                }
            }
        }
        if (dateString in _dayPreviews.value.keys) {
            _dayPreviews.update { cache ->
                val existing = cache[dateString] ?: return@update cache
                val updated = if (existing.blocks.any { it.id == blockId }) {
                    existing.blocks.map { if (it.id == blockId) diskBlock else it }
                } else {
                    existing.blocks + diskBlock
                }
                cache + (dateString to existing.copy(blocks = updated))
            }
        }
    }

    /** Sets a to-do's date and moves it to that day's page, because the calendar shows a daily to-do on the page it is in. */
    override fun updateReminder(blockId: String, timestamp: Long?, allDay: AllDaySpan?) {
        val homeDateString = currentDateString
        val block = findBlockById(_blocks.value, blockId) as? CheckboxBlock
        val targetDateString = timestamp?.let {
            Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
        }

        if (homeDateString == null || block == null || targetDateString == null || targetDateString == homeDateString) {
            super.updateReminder(blockId, timestamp, allDay)
            return
        }

        autosaveJob?.cancel()
        val now = System.currentTimeMillis()
        val newItemDefaults = newItemDefaultsRepository.newItemDefaults.value
        val updatedBlock = block.withReminderDate(timestamp, allDay, newItemDefaults).copy(
            recurrenceRule = block.recurrenceRuleForReminderAt(timestamp),
            updatedAt = now
        )

        // Cancelling the pending autosave means any of the user's other unsaved edits in this note
        // would be lost if we re-fetched its content from disk, so persist the current in-memory
        // snapshot instead of what's still on disk.
        val homeSnapshot = _blocks.value.map { if (it.id == blockId) it.markDeleted() else it }
        removeBlockLocally(blockId, homeDateString)

        // Saves the to-do on its new day's page and removes it from this one, then sets its alarm; puts it back here if saving fails.
        viewModelScope.launch(Dispatchers.IO) {
            try {
                SyncCoordinator.mutex.withLock {
                    val targetBlocks = repository.getDailyNote(targetDateString)?.blocks ?: emptyList()
                    val newTargetBlocks = if (targetBlocks.any { it.id == blockId }) {
                        targetBlocks.map { if (it.id == blockId) updatedBlock else it }
                    } else {
                        listOf(updatedBlock) + targetBlocks
                    }
                    repository.saveDailyNote(targetDateString, NoteContent(blocks = newTargetBlocks))

                    val reconciledHome = reconcileWithDisk(homeDateString, homeSnapshot)
                    repository.saveDailyNote("global_pinned", NoteContent(blocks = reconciledHome.filter { it.isPinned }))
                    repository.saveDailyNote(homeDateString, NoteContent(blocks = reconciledHome.filter { !it.isPinned }))
                }

                SyncEventBus.emitBlockMoved(blockId, fromDateString = homeDateString, toDateString = targetDateString)

                calendarTaskRepository.refreshReminder(blockId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                if (homeDateString == currentDateString && _blocks.value.none { it.id == blockId }) {
                    _blocks.update { it + block }
                }
                _dayPreviews.update { cache ->
                    val existing = cache[homeDateString] ?: return@update cache
                    if (existing.blocks.any { it.id == blockId }) cache
                    else cache + (homeDateString to existing.copy(blocks = existing.blocks + block))
                }
            }
        }
    }

    fun evictPreviewCache(keepDates: Set<String>) {
        _dayPreviews.update { current -> current.filterKeys { it in keepDates } }
    }

    // Timeline (read-only recap of every day that actually has content)
    private val _timelineDays = MutableStateFlow<List<DailyTimelineDay>>(emptyList())
    val timelineDays: StateFlow<List<DailyTimelineDay>> = _timelineDays.asStateFlow()

    private val _isTimelineLoading = MutableStateFlow(false)
    val isTimelineLoading: StateFlow<Boolean> = _isTimelineLoading.asStateFlow()

    private var timelineLoadJob: Job? = null
    private var timelineFocusJob: Job? = null

    fun loadTimeline() {
        timelineLoadJob?.cancel()
        timelineLoadJob = viewModelScope.launch {
            _isTimelineLoading.value = true
            try {
                val anchorDate = _selectedDate.value
                val liveDateString = _loadedDateString.value
                val liveBlocks = _blocks.value.toList()

                val days = withContext(Dispatchers.IO) {
                    val dates = repository.getSavedDailyNoteDates()
                        .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
                        .toMutableSet()
                    dates.add(anchorDate)

                    dates.sorted().mapNotNull { date ->
                        val dateString = date.toString()
                        val sourceBlocks = if (dateString == liveDateString) {
                            liveBlocks
                        } else {
                            repository.getDailyNote(dateString)?.blocks ?: emptyList()
                        }
                        val visibleBlocks = sourceBlocks.filter {
                            !it.isDeleted && !it.isPinned && !isBlockHiddenFromTimeline(it)
                        }
                        when {
                            visibleBlocks.any { !isBlockEmptyForTimeline(it) } ->
                                DailyTimelineDay(date, recalculateNumberedLists(visibleBlocks))
                            date == anchorDate -> DailyTimelineDay(date, emptyList())
                            else -> null
                        }
                    }
                }
                _timelineDays.value = days
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                _timelineDays.value = emptyList()
            } finally {
                _isTimelineLoading.value = false
            }
        }
    }

    fun clearTimeline() {
        timelineLoadJob?.cancel()
        timelineLoadJob = null
        _timelineDays.value = emptyList()
        _isTimelineLoading.value = false
    }

    // Jumps the daily editor to the tapped timeline block: switching days reloads asynchronously,
    // so the focus request has to wait until that day's blocks are actually in memory.
    fun openTimelineBlock(date: LocalDate, blockId: String) {
        val dateString = date.toString()
        selectDate(date)
        timelineFocusJob?.cancel()
        timelineFocusJob = viewModelScope.launch {
            val isDayReady = withTimeoutOrNull(5000L.milliseconds) {
                _loadedDateString.first { it == dateString }
                true
            } ?: false
            if (!isDayReady) return@launch
            if (_blocks.value.none { it.id == blockId }) return@launch
            _focusRequest.value = FocusRequest(id = blockId)
        }
    }

    override fun scheduleAutosave() {
        isAiIndexDirty = true
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            currentDateString?.let { date ->
                cachePreviewBlocks(date, _blocks.value)
            }
            delay(1000L.milliseconds)
            performSave()
        }
    }

    // Init
    init {
        val todayDateString = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
        loadDailyNote(todayDateString)
        viewModelScope.launch {
            _loadedDateString.filterNotNull().first()
            FirstContentRenderSignal.reportContentRendered()
        }
        viewModelScope.launch {
            VoiceTaskEventBus.taskAddedEvent.collect { event ->
                if (event.dateString == currentDateString) {
                    val currentBlocks = _blocks.value.toMutableList()

                    if (currentBlocks.size == 1
                        && currentBlocks.first() is TextBlock
                        && (currentBlocks.first() as TextBlock).text.isBlank()
                    ) {
                        currentBlocks.clear()
                    }

                    currentBlocks.add(event.block)
                    _blocks.value = recalculateNumberedLists(currentBlocks)
                    scheduleAutosave()
                }
            }
        }
        viewModelScope.launch {
            SyncEventBus.events.collect { event ->
                when (event) {
                    // Block-level moves/removals are safe to apply even mid-autosave - they mutate only
                    // the one block id they name, so they can't clobber unrelated unsaved local edits
                    is NoteSyncEvent.BlockMoved -> {
                        event.fromDateString?.let { removeBlockLocally(event.blockId, it) }
                        if (event.toDateString == currentDateString) {
                            withContext(Dispatchers.IO) { upsertBlockLocally(event.blockId, event.toDateString) }
                        } else if (event.toDateString in _dayPreviews.value.keys) {
                            withContext(Dispatchers.IO) { refreshPreviewCacheEntry(event.toDateString) }
                        }
                    }
                    is NoteSyncEvent.BlockRemoved -> removeBlockLocally(event.blockId, event.dateString)
                    is NoteSyncEvent.NoteChanged -> {
                        val syncedEntityId = event.entityId

                        // If the remote edit affects a cached date other than the currently active one,
                        // refresh its entry in the preview cache directly.
                        if (syncedEntityId != currentDateString && syncedEntityId in _dayPreviews.value.keys) {
                            withContext(Dispatchers.IO) { refreshPreviewCacheEntry(syncedEntityId) }
                            return@collect
                        }

                        if (syncedEntityId == currentDateString || syncedEntityId == "global_pinned" || syncedEntityId == "import_complete") {
                            if (syncedEntityId == "import_complete") {
                                autosaveJob?.cancel()
                            } else if (autosaveJob?.isActive == true || isWithinLocalMutationCooldown()) {
                                currentDateString?.let { dateString -> refreshFromDiskOncePaused { reloadDailyFromDisk(dateString) } }
                                return@collect
                            }

                            currentDateString?.let { dateString -> reloadDailyFromDisk(dateString) }
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            _currentDateString
                .filterNotNull()
                .flatMapLatest { date -> repository.observeDailyNote(date) }
                .filterNotNull()
                .collect { freshContent ->
                    val date = currentDateString ?: return@collect
                    if (_loadedDateString.value != date) return@collect
                    if (autosaveJob?.isActive == true || isWithinLocalMutationCooldown()) {
                        refreshFromDiskOncePaused { reloadDailyFromDisk(date) }
                        return@collect
                    }

                    val pinnedContentRaw = repository.getDailyNote("global_pinned")?.blocks.orEmpty()
                    val pinnedBlocks = pinnedContentRaw.filter { !it.isDeleted }

                    val freshBlocksRaw = freshContent.blocks
                    val freshBlocks = freshBlocksRaw.filter { !it.isDeleted }
                    // See the identical comment in the NoteChanged handler above - tombstones must
                    // stay in preserveNewerLocalBlocks's input or a remote deletion looks exactly like
                    // an unsaved local block and gets resurrected.
                    val tombstones = (freshBlocksRaw.filter { it.isDeleted } + pinnedContentRaw.filter { it.isDeleted })
                    // Dropped again immediately after resolving - see the identical comment in the
                    // NoteChanged handler above.
                    var merged = preserveNewerLocalBlocks(
                        pinnedBlocks + (if (isNoteActuallyEmpty(freshBlocks)) emptyList() else freshBlocks) + tombstones
                    ).filter { !it.isDeleted }
                    merged = ensureTrailingEmptyBlock(merged, date)
                    val final = blocksReadyToShow(merged)

                    if (final != _blocks.value) {
                        _blocks.value = final
                        cachePreviewBlocks(date, final)
                    }
                }
        }
    }

    private suspend fun reconcileWithDisk(dateString: String, snapshot: List<NoteBlock>): List<NoteBlock> =
        editorDiskReconciler.reconcile(snapshot, storedBlocksOf(dateString))

    private suspend fun storedBlocksOf(dateString: String): List<NoteBlock> {
        val dayBlocks = repository.getDailyNote(dateString)?.blocks ?: emptyList()
        val pinnedBlocks = repository.getDailyNote("global_pinned")?.blocks ?: emptyList()
        val liveDayBlocks = dayBlocks.filter { !it.isDeleted }
        if (isNoteActuallyEmpty(liveDayBlocks)) editorDiskReconciler.rememberBlocksShown(liveDayBlocks)

        return DailyStoredBlocks.combineDayAndPinnedList(dayBlocks, pinnedBlocks)
    }

    private fun holdsTheSameBlocks(blocksToSave: List<NoteBlock>, savedBlocks: List<NoteBlock>): Boolean =
        blocksToSave.filter { !it.isDeleted } == savedBlocks.filter { !it.isDeleted }

    private suspend fun saveDayUnlessNothingChanged(dateString: String, reconciled: List<NoteBlock>) {
        val pinnedBlocks = reconciled.filter { it.isPinned }
        val dayBlocks = reconciled.filter { !it.isPinned }
        val savedPinnedBlocks = repository.getDailyNote("global_pinned")?.blocks.orEmpty()
        val savedDayBlocks = repository.getDailyNote(dateString)?.blocks.orEmpty()

        if (!holdsTheSameBlocks(pinnedBlocks, savedPinnedBlocks)) {
            repository.saveDailyNote("global_pinned", NoteContent(blocks = pinnedBlocks))
        }

        val dayChanged = !holdsTheSameBlocks(dayBlocks, savedDayBlocks)
        if (dayChanged && !DailyStoredBlocks.isBlankOnScreenAndInStorage(dayBlocks, savedDayBlocks)) {
            repository.saveDailyNote(dateString, NoteContent(blocks = dayBlocks))
        }
    }

    private suspend fun reloadDailyFromDisk(dateString: String) {
        if (currentDateString != dateString) return
        val pinnedContentRaw =
            withContext(Dispatchers.IO) { repository.getDailyNote("global_pinned") }?.blocks.orEmpty()
        val pinnedBlocks = pinnedContentRaw.filter { !it.isDeleted }
        val content = withContext(Dispatchers.IO) { repository.getDailyNote(dateString) }
        val newBlocksRaw = content?.blocks.orEmpty()
        val newBlocks = newBlocksRaw.filter { !it.isDeleted }

        // Include deleted blocks (tombstones) so preserveNewerLocalBlocks can distinguish
        // remotely deleted blocks from unsaved local blocks and prevent accidental resurrection.
        val tombstones = (newBlocksRaw.filter { it.isDeleted } + pinnedContentRaw.filter { it.isDeleted })

        // Filter out tombstones immediately after merging so they aren't displayed in UI state.
        var merged = preserveNewerLocalBlocks(
            pinnedBlocks + (if (isNoteActuallyEmpty(newBlocks)) emptyList() else newBlocks) + tombstones
        ).filter { !it.isDeleted }
        merged = ensureTrailingEmptyBlock(merged, dateString)
        val finalBlocks = blocksReadyToShow(merged)
        if (finalBlocks != _blocks.value) {
            _blocks.value = finalBlocks
            cachePreviewBlocks(dateString, finalBlocks)
        }
    }

    override suspend fun performSave(): Boolean {
        if (_loadedDateString.value == null || _loadedDateString.value != currentDateString) return false

        val dateToSave = currentDateString ?: return false

        return try {
            withContext(Dispatchers.IO) {
                SyncCoordinator.mutex.withLock {
                    // Re-validate now that the lock is actually held - acquiring it can be delayed for
                    // as long as a self-host sync pass holds the same mutex, and _blocks always tracks
                    // whichever date is CURRENTLY loaded, not dateToSave. Without this check, a save
                    // queued behind a long lock wait would write whatever date the user has since
                    // switched to into dateToSave's note instead of its own - cross-date contamination.
                    if (currentDateString != dateToSave) return@withLock false

                    val storedBlocks = storedBlocksOf(dateToSave)
                    val reconciled = _blocks.updateAndGet { editorBlocks -> editorDiskReconciler.reconcile(editorBlocks, storedBlocks) }

                    saveDayUnlessNothingChanged(dateToSave, reconciled)
                    true
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    override fun onCleared() {
        super.onCleared()
        DailyDaysOpenInEditor.closeEditor(editor = this)
    }

    override suspend fun spaceIdOfThisNote(): String = ACCOUNT_SPACE_ID

    // The reactive observeDailyNote collector drops every cache emission while _loadedDateString
    // doesn't yet match this date - if a background sync refreshed this exact date (or its pinned
    // blocks) during that load window, that update is gone for good (StateFlow doesn't redeliver a
    // value a collector already saw). Called once right after _loadedDateString flips to "ready" on
    // every exit path of loadDailyNote, so a sync landing mid-load isn't silently lost.
    private suspend fun refreshBlocksIfStale(dateString: String) {
        if (currentDateString != dateString) return
        val pinnedBlocks = repository.getDailyNote("global_pinned")?.blocks?.filter { !it.isDeleted } ?: emptyList()
        val existingBlocks = repository.getDailyNote(dateString)?.blocks?.filter { !it.isDeleted } ?: emptyList()
        val cleanExistingBlocks = if (isNoteActuallyEmpty(existingBlocks)) emptyList() else existingBlocks
        var mergedBlocks = pinnedBlocks + cleanExistingBlocks
        mergedBlocks = ensureTrailingEmptyBlock(mergedBlocks, dateString)
        val finalBlocks = blocksReadyToShow(mergedBlocks)
        if (currentDateString != dateString) return
        if (finalBlocks != _blocks.value) {
            _blocks.value = finalBlocks
            cachePreviewBlocks(dateString, finalBlocks)
        }
    }

    // Loading
    fun loadDailyNote(dateString: String) {
        if (currentDateString == dateString) return
        currentDateString = dateString
        DailyDaysOpenInEditor.showDay(editor = this, dateString = dateString)
        editorDiskReconciler.forgetBlocksShown()
        _loadedDateString.value = null

        AiEventBus.activeNoteId = dateString

        viewModelScope.launch(Dispatchers.IO) {
            repository.waitUntilDailyNotesAreInAccount()
            // These two reads must never propagate uncaught - the try/catch below is what guarantees
            // _loadedDateString eventually gets set (in both its success and fallback paths), and the
            // reactive sync collector drops every emission for this date while that stays null.
            val pinnedContent = try { repository.getDailyNote("global_pinned") } catch (e: Exception) { e.printStackTrace(); null }
            val pinnedBlocks = pinnedContent?.blocks?.filter { !it.isDeleted } ?: emptyList()

            val content = try { repository.getDailyNote(dateString) } catch (e: Exception) { e.printStackTrace(); null }
            val existingBlocks = content?.blocks?.filter { !it.isDeleted } ?: emptyList()

            try {
                val cleanExistingBlocks = if (isNoteActuallyEmpty(existingBlocks)) emptyList() else existingBlocks
                var mergedBlocks = pinnedBlocks + cleanExistingBlocks

                mergedBlocks = ensureTrailingEmptyBlock(mergedBlocks, dateString)

                val finalBlocks = blocksReadyToShow(mergedBlocks)
                if (currentDateString != dateString) return@launch
                _blocks.value = finalBlocks
                cachePreviewBlocks(dateString, finalBlocks)
                _loadedDateString.value = dateString
                lastIndexedContentHash = 0
                refreshBlocksIfStale(dateString)

            } catch (_: Exception) {
                val cleanExistingBlocks = if (isNoteActuallyEmpty(existingBlocks)) emptyList() else existingBlocks
                var mergedBlocks = pinnedBlocks + cleanExistingBlocks

                mergedBlocks = ensureTrailingEmptyBlock(mergedBlocks, dateString)

                val finalBlocks = blocksReadyToShow(mergedBlocks)
                if (currentDateString != dateString) return@launch
                _blocks.value = finalBlocks
                cachePreviewBlocks(dateString, finalBlocks)
                _loadedDateString.value = dateString
                lastIndexedContentHash = 0
                refreshBlocksIfStale(dateString)
            }
        }
    }

    // Date selection
    fun selectDate(date: LocalDate) {
        if (_selectedDate.value == date) return
        clearUndoHistory()
        clearFocusRequest()
        autosaveJob?.cancel()
        indexingJob?.cancel()

        val dateToSave = currentDateString
        val blocksToSave = _blocks.value.toList()
        val wasLoaded = _loadedDateString.value == dateToSave

        _selectedDate.value = date
        DailyDaysOpenInEditor.showDay(editor = this, dateString = date.toString())
        currentDateString = null
        _loadedDateString.value = null
        _blocks.value = emptyList()
        clearSelection()

        viewModelScope.launch {
            if (wasLoaded && dateToSave != null) {
                try {
                    withContext(Dispatchers.IO + NonCancellable) {
                        SyncCoordinator.mutex.withLock {
                            val reconciled = reconcileWithDisk(dateToSave, blocksToSave)
                            saveDayUnlessNothingChanged(dateToSave, reconciled)
                            repository.deleteDailyNoteIfLeftEmptyWhileSyncLockHeld(dateToSave)
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            loadDailyNote(date.toString())
        }
    }

    override suspend fun performIndexing() {
        if (_loadedDateString.value == null || _loadedDateString.value != currentDateString) return
        val dateToSave = currentDateString ?: return
        val snapshot = _blocks.value.toList()

        val dailyBlocks = snapshot.filter { !it.isPinned }

        withContext(Dispatchers.IO) {
            val meta = repository.getDailyNoteMetadata(dateToSave)
            if (meta != null) {
                repository.indexDailyNote(dateToSave, NoteContent(blocks = dailyBlocks), meta)
            }
        }
    }

    private val _virtualOccurrenceDates = MutableStateFlow<Map<String, String>>(emptyMap())
    override fun orderForDisplay(
        pinned: List<NoteBlock>,
        extra: List<NoteBlock>,
        rest: List<NoteBlock>
    ): List<NoteBlock> {
        if (extra.isEmpty() && rest.none { it is CheckboxBlock && it.recurrenceRule != null }) {
            return pinned + rest
        }

        val recurring = mutableListOf<NoteBlock>()
        val everythingElse = mutableListOf<NoteBlock>()
        for (block in rest) {
            if (block is CheckboxBlock && block.recurrenceRule != null) recurring += block
            else everythingElse += block
        }

        recurring += extra
        // Stable sort: equal timestamps keep their relative order, and anything somehow missing a
        // timestamp sinks to the end of the band rather than jumping to the front.
        recurring.sortBy { (it as? CheckboxBlock)?.reminderTimestamp ?: Long.MAX_VALUE }
        return pinned + recurring + everythingElse
    }

    override fun isVirtualOccurrence(blockId: String): Boolean = blockId in _virtualOccurrenceDates.value
    override fun virtualOccurrenceDate(blockId: String): String? = _virtualOccurrenceDates.value[blockId]

    /** A repeat day saved on another daily page as the checkbox this page shows for it. */
    private fun CalendarTaskEntity.toVirtualCheckboxBlock(): CheckboxBlock = CheckboxBlock(
        id = blockId,
        text = text,
        isChecked = isChecked,
        reminderTimestamp = reminderTimestamp,
        categoryId = categoryId,
        durationMinutes = durationMinutes,
        url = url,
        description = description,
        location = location,
        locationCoordinates = locationCoordinates(),
        recurrenceRule = toRecurrenceRule(),
        allDay = toAllDaySpan(),
        reminderMinutesBefore = reminderMinutesBeforeFromColumn(reminderMinutesBefore),
        personNoteIds = personNoteIdList(),
        updatedAt = System.currentTimeMillis(),
        isShownFromAnotherNote = true
    )

    /** Shows repeats of daily to-dos saved on another day as tickable checkboxes; to-dos from regular notes stay in the Inbox. */
    override val extraVisibleBlocks: StateFlow<List<NoteBlock>> = _currentDateString
        .filterNotNull()
        .flatMapLatest { date ->
            calendarTaskRepository.getCalendarTasksForDate(date).map { tasks ->
                val noteIdOfThisPage = repository.getDailyNoteMetadata(date)?.noteId
                tasks
                    .filter { it.sourceType == TaskSource.DAILY }
                    .filter { it.noteId != noteIdOfThisPage || it.targetDate != date }
                    .distinctBy { it.blockId }
            }
        }
        .onEach { tasks ->
            _virtualOccurrenceDates.value = tasks.mapNotNull { task -> task.targetDate?.let { task.blockId to it } }.toMap()
        }
        .map { tasks -> tasks.map { it.toVirtualCheckboxBlock() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    override fun onVirtualOccurrenceToggled(blockId: String, isChecked: Boolean) {
        val date = virtualOccurrenceDate(blockId) ?: return
        val current = extraVisibleBlocks.value.firstOrNull { it.id == blockId } as? CheckboxBlock ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (current.recurrenceRule != null) {
                    calendarTaskRepository.upsertOccurrenceCompletion(blockId, date, isChecked)
                } else {
                    calendarTaskRepository.toggleTaskCompletion(blockId, isChecked)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /** Saves new text for a to-do shown from another page; a repeating one changes only on this day. */
    override fun onVirtualOccurrenceTextEdited(blockId: String, text: String) {
        val date = virtualOccurrenceDate(blockId) ?: return
        val current = extraVisibleBlocks.value.firstOrNull { it.id == blockId } as? CheckboxBlock ?: return
        // Saves the text in the to-do store off the main thread.
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (current.recurrenceRule != null) {
                    calendarTaskRepository.applyScopedEdit(
                        blockId = blockId,
                        occurrenceDate = date,
                        scope = RecurrenceEditScope.THIS_OCCURRENCE,
                        editedDetails = TaskDetails(
                            text = text,
                            timestamp = current.reminderTimestamp ?: System.currentTimeMillis(),
                            categoryId = current.categoryId,
                            durationMinutes = current.durationMinutes,
                            url = current.url,
                            description = current.description,
                            location = current.location,
                            locationCoordinates = current.locationCoordinates,
                            allDay = current.allDay,
                            reminderMinutesBefore = current.reminderMinutesBefore,
                            personNoteIds = current.personNoteIds
                        )
                    )
                } else {
                    calendarTaskRepository.updateTaskText(blockId, text)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private val _visibleCalendarMonth = MutableStateFlow(Clock.System.todayIn(TimeZone.currentSystemDefault()))

    /** Daily-page to-dos per day of the month, used for the dots in the date picker sheet. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val calendarTaskMap: StateFlow<Map<LocalDate, List<CalendarTaskEntity>>> = _visibleCalendarMonth
        .flatMapLatest { date ->
            val monthStr = date.month.number.toString().padStart(2, '0')
            val yearMonth = "${date.year}-$monthStr"
            calendarTaskRepository.getCalendarTasksForMonth(yearMonth)
        }
        .map { tasks ->
            tasks
                .filter { task -> task.sourceType == TaskSource.DAILY }
                .flatMap { task -> task.datesShownOn().map { date -> date to task } }
                .groupBy({ (date, _) -> date }, { (_, task) -> task })
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())
}
// One day of the read-only timeline: the date plus every block on it that renders something.
data class DailyTimelineDay(
    val date: LocalDate,
    val blocks: List<NoteBlock>
)

/** Returns true for blocks the timeline leaves out, such as lists and media without a file. */
private fun isBlockHiddenFromTimeline(block: NoteBlock): Boolean = when (block) {
    is BookmarkBlock -> block.url.isBlank()
    is ImageBlock -> block.localFilePath.isNullOrBlank()
    is DocumentBlock -> block.localFilePath.isNullOrBlank()
    is VoiceBlock -> block.localFilePath.isNullOrBlank()
    is MovieBlock -> block.details == null
    is BookBlock -> block.details == null
    is WatchlistBlock -> true
    is ReadingListBlock -> true
    is CredentialsBlock -> block.hasNothingFilledIn()
    else -> false
}

/** Returns true when the block alone gives a day nothing worth showing. */
private fun isBlockEmptyForTimeline(block: NoteBlock): Boolean = when (block) {
    is TextBlock -> block.text.isBlank()
    is HeadingBlock -> block.text.isBlank()
    is QuoteBlock -> block.text.isBlank()
    is CheckboxBlock -> block.text.isBlank()
    is BulletedListBlock -> block.text.isBlank()
    is NumberedListBlock -> block.text.isBlank()
    is ToggleBlock -> block.text.isBlank()
    is CalloutBlock -> block.text.isBlank()
    is CodeBlock -> block.code.isBlank()
    is BookmarkBlock -> block.url.isBlank()
    is ImageBlock -> block.localFilePath.isNullOrBlank()
    is DocumentBlock -> block.localFilePath.isNullOrBlank()
    is VoiceBlock -> block.localFilePath.isNullOrBlank()
    is TableBlock -> block.rows.all { row -> row.all { cell -> cell.isBlank() } }
    is PropertyBlock -> block.valueAsText().isBlank() && block.personNoteIds.isEmpty()
    is MovieBlock -> block.details == null
    is BookBlock -> block.details == null
    is CredentialsBlock -> block.hasNothingFilledIn()
    is SolidDividerBlock -> true
    is ThreeDotDividerBlock -> true
    is ColumnsBlock -> true
    is ColumnBlock -> true
    else -> false
}
