// Editing logic shared by every block editor screen.
package com.emberr.presentation.shared.editor

import androidx.compose.runtime.Stable
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.domain.calendar.NewItemDefaultsRepository
import com.emberr.domain.people.PeopleRepository
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.book.BookTitleSource
import com.emberr.domain.book.newestReadingStateOf
import com.emberr.domain.book.showsBook
import com.emberr.domain.book.withReadingStateOnAllCopiesOf
import com.emberr.domain.database.DatabaseRowChange
import com.emberr.domain.database.DatabaseSettingsChange
import com.emberr.domain.database.HistoryDirection
import com.emberr.domain.database.LinkableDatabase
import com.emberr.domain.database.changedThroughView
import com.emberr.domain.database.combinedWith
import com.emberr.domain.database.mergedWith
import com.emberr.domain.database.withSettingTimesStamped
import com.emberr.domain.database.withSharedSettingsFrom
import com.emberr.domain.importer.ImportLinkResolver
import com.emberr.domain.importer.markdown.MarkdownToBlocks
import com.emberr.domain.move.NO_NOTE_DESTINATION_CHOICES
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.move.NO_NOTE_PLACES
import com.emberr.domain.move.NotePlaces
import com.emberr.domain.move.NoteDestinationChoices
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.BookmarkBlock
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CalloutBoxBlock
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.CanvasBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.code.languageAfterCodeEdit
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.CodeBlock
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.CredentialField
import com.emberr.domain.model.CredentialFieldKind
import com.emberr.domain.model.CredentialsBlock
import com.emberr.domain.model.CredentialsEdit
import com.emberr.domain.model.applyCredentialsEdit
import com.emberr.domain.model.openableLoginUrl
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DocumentBlock
import com.emberr.domain.model.HeadingBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.InlineSpan
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.NumberedListBlock
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyDateRange
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.QuoteBlock
import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.SolidDividerBlock
import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.TableCellStyle
import com.emberr.domain.model.TaskPriority
import com.emberr.domain.model.TextAlignment
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ThreeDotDividerBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.VoiceBlock
import com.emberr.domain.model.WatchlistBlock
import com.emberr.domain.model.calloutBoxRightAbove
import com.emberr.domain.model.defaultHighlightColorName
import com.emberr.domain.model.descendantIndexRangeOf
import com.emberr.domain.model.liveDescendantIndicesOf
import com.emberr.domain.model.maximumColumnsOfRowPlacedAt
import com.emberr.domain.model.selectionIdOfBlock
import com.emberr.domain.model.topRowBlockIdOfCalloutBox
import com.emberr.domain.model.withBlocksWrappedInCalloutBoxes
import com.emberr.domain.model.withTopRowsLeavingCalloutBoxesMovedAbove
import com.emberr.domain.tasks.recurrenceRuleForReminderAt
import com.emberr.domain.tasks.withRepeat
import com.emberr.domain.model.editableTextOrNull
import com.emberr.domain.model.backgroundColorNameOrNull
import com.emberr.domain.model.canHaveBlockColors
import com.emberr.domain.model.highlightColorNameOrNull
import com.emberr.domain.model.idsTickedWithSubtasks
import com.emberr.domain.model.idsWithEverythingInside
import com.emberr.domain.model.inlineSpansOrEmpty
import com.emberr.domain.model.markDeleted
import com.emberr.domain.model.openSubtasksInside
import com.emberr.domain.model.parentTaskIdsBySubtaskId
import com.emberr.domain.model.MovieDetails
import com.emberr.domain.model.ReadingState
import com.emberr.domain.model.WatchState
import com.emberr.domain.model.titleKey
import com.emberr.domain.model.watchState
import com.emberr.domain.model.summaryLine
import com.emberr.domain.model.textAlignmentOrNull
import com.emberr.domain.model.valueAsText
import com.emberr.domain.model.withBlocksPinnedLikeTheirColumnRow
import com.emberr.domain.model.withChildrenPinnedLikeTheirToggleOrCallout
import com.emberr.domain.model.withDateRange
import com.emberr.domain.model.withDeleted
import com.emberr.domain.model.withEditableText
import com.emberr.domain.model.textColorNameOrNull
import com.emberr.domain.model.withBackgroundColor
import com.emberr.domain.model.withBlockColorsOf
import com.emberr.domain.model.withTextColor
import com.emberr.domain.model.withHighlight
import com.emberr.domain.model.withId
import com.emberr.domain.model.withIndentationShiftedWithEverythingInside
import com.emberr.domain.model.withInlineSpans
import com.emberr.domain.model.withPin
import com.emberr.domain.model.withTextAlignment
import com.emberr.domain.model.withUpdatedAt
import com.emberr.domain.model.withValidColumnShape
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.table.withShape
import com.emberr.domain.util.media.ClipboardImage
import com.emberr.domain.util.media.ImageClipboard
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.showNativeToast
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.domain.movie.MovieTitleSource
import com.emberr.domain.movie.idsOfBlocksShowingTitle
import com.emberr.domain.movie.titleKeyOfBlock
import com.emberr.domain.movie.withWatchStateOnAllCopiesOf
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.PropertyRepository
import com.emberr.domain.table.DeviceTableLayoutStore
import com.emberr.domain.table.withActiveViewOf
import com.emberr.domain.util.eventbus.AiEventBus
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.media.WebImageFetcher
import com.emberr.domain.util.network.HtmlMetadataFetcher
import com.emberr.domain.util.sync.SyncCoordinator
import com.emberr.domain.util.voice.AudioRecorder
import com.emberr.presentation.shared.components.colorpicker.savedCustomColorHexOrNull
import com.emberr.presentation.shared.components.text.OTHERS_FOLDER_NAME
import com.emberr.presentation.shared.editor.blockViews.book.BookBlockEditor
import com.emberr.presentation.shared.editor.blockViews.book.ReadingListBlockEditor
import com.emberr.presentation.shared.editor.blockViews.book.BookBlockHost
import com.emberr.presentation.shared.editor.blockViews.checkbox.SubtaskProgress
import com.emberr.presentation.shared.editor.blockViews.checkbox.subtaskProgressByTaskId
import com.emberr.presentation.shared.editor.blockViews.credentials.defaultLabel
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.movie.MovieBlockEditor
import com.emberr.presentation.shared.editor.blockViews.movie.MovieBlockHost
import com.emberr.presentation.shared.editor.blockViews.movie.WatchlistBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockHost
import com.emberr.presentation.shared.editor.formatting.BackgroundFormatName
import com.emberr.presentation.shared.editor.formatting.RemoveColorKeyword
import com.emberr.presentation.shared.editor.formatting.TextColorFormatName
import com.emberr.presentation.shared.editor.columns.EmptyNoteColumnLayout
import com.emberr.presentation.shared.editor.columns.NoteColumnLayout
import com.emberr.presentation.shared.editor.columns.copiedWithWholeColumnRowsKept
import com.emberr.presentation.shared.editor.columns.idsWithEachRowBlockReplacedByItsRow
import com.emberr.presentation.shared.editor.columns.idsWithFullyChosenRowsReplacedByTheirRow
import com.emberr.presentation.shared.editor.columns.isInsideAColumn
import com.emberr.presentation.shared.editor.columns.lowestIndentationLevelFor
import com.emberr.presentation.shared.editor.columns.newColumnRow
import com.emberr.presentation.shared.editor.columns.noteColumnLayoutOf
import com.emberr.presentation.shared.editor.markdown.MarkdownShortcut
import com.emberr.presentation.shared.editor.markdown.blocksEmberrCopiedAs
import com.emberr.presentation.shared.editor.markdown.copiedBlocksReadyToPaste
import com.emberr.presentation.shared.editor.markdown.endsOnNewLine
import com.emberr.presentation.shared.editor.markdown.pasteBlocksIntoBlock
import com.emberr.presentation.shared.editor.markdown.readsAsMarkdown
import com.emberr.presentation.shared.editor.markdown.startsOnNewLine
import com.emberr.presentation.shared.editor.move.BlockDropTarget
import com.emberr.presentation.shared.editor.move.BlockMoveDirection
import com.emberr.presentation.shared.editor.move.blocksAfterDrop
import com.emberr.presentation.shared.editor.move.indentationLevelForDrop
import com.emberr.presentation.shared.editor.move.dropTargetForMovingOneStep
import com.emberr.presentation.shared.editor.move.idsOfBlocksMovedTogether
import com.emberr.presentation.shared.editor.selection.BlockTextPosition
import com.emberr.presentation.shared.editor.selection.CrossBlockTextRange
import com.emberr.presentation.shared.editor.selection.TextCaret
import com.emberr.presentation.shared.editor.selection.replaceTextInRange
import com.emberr.presentation.shared.editor.selection.spansMovedFrom
import com.emberr.ui.theme.HighlightColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import com.emberr.presentation.shared.editor.slash.customPropertyInsertKey
import com.emberr.presentation.shared.editor.slash.propertyInsertKey
import emberr.shared.generated.resources.editor_deleted_blocks
import emberr.shared.generated.resources.editor_deleted_bookmark
import emberr.shared.generated.resources.editor_deleted_credentials
import emberr.shared.generated.resources.editor_deleted_database
import emberr.shared.generated.resources.editor_deleted_document
import emberr.shared.generated.resources.editor_deleted_image
import emberr.shared.generated.resources.editor_deleted_movie
import emberr.shared.generated.resources.editor_deleted_table
import emberr.shared.generated.resources.editor_deleted_voice_note
import emberr.shared.generated.resources.editor_deleted_watchlist
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_deleted_book
import emberr.shared.generated.resources.editor_deleted_reading_list
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.StringResource
import emberr.shared.generated.resources.editor_failed_to_paste_image
import emberr.shared.generated.resources.editor_image_pasted

@Stable
data class FocusRequest(
    val id: String,
    val placeCursorAtEnd: Boolean = false,
    val nonce: String = UUID.randomUUID().toString()
)

@Stable
data class SelectionRequest(
    val blockId: String,
    val selection: TextRange,
    val nonce: String = UUID.randomUUID().toString()
)

data class RecurringDeletionTarget(val blockId: String, val occurrenceDate: String)

// Surfaced whenever a delete action (backspace-on-empty or the multi-select trash button) would
// remove a checkbox that's part of a recurring series - the screen shows RecurrenceScopeChooser
// and calls confirmRecurringDeletion(scope) once the user picks one of the four scopes.
// plainBlockIds carries any non-recurring blocks caught in the same multi-select delete, so a
// mixed selection resolves as a single confirmation instead of two.
@Stable
data class PendingRecurringDeletion(
    val recurringTargets: List<RecurringDeletionTarget>,
    val plainBlockIds: Set<String> = emptySet()
)

private val InlineFormatNames = listOf("bold", "italic", "strike", "underline", "highlight")

/** How long a deleted line waits after the cursor moves away, so the keyboard does not close in between. */
private val DeleteAfterFocusMovesDelay = 50.milliseconds

private data class FormatRequest(
    val name: String,
    val colorName: String?,
    val removesColor: Boolean
)

/** Keeps the open page's blocks, and handles typing, formatting, selection, undo and saving for every editor. */
abstract class BaseEditorViewModel(
    protected val repository: NoteRepository,
    protected val calendarTaskRepository: CalendarTaskRepository,
    propertyRepository: PropertyRepository,
    protected val mediaStorageHelper: MediaStorageHelper,
    protected val webImageFetcher: WebImageFetcher,
    protected val reminderScheduler: ReminderScheduler,
    protected val audioRecorder: AudioRecorder,
    protected val appScope: CoroutineScope,
    private val deviceTableLayoutStore: DeviceTableLayoutStore,
    movieTitleSource: MovieTitleSource,
    bookTitleSource: BookTitleSource,
    peopleRepository: PeopleRepository,
    protected val newItemDefaultsRepository: NewItemDefaultsRepository
) : ViewModel(), UnsavedWorkHolder {

    // AI event bus
    init {
        viewModelScope.launch {
            AiEventBus.indexRequest.collect {
                forceSyncAndIndexForAi()
            }
        }
        ActiveEditorRegistry.register(this)
    }

    fun forceSyncAndIndexForAi() {
        viewModelScope.launch(Dispatchers.IO) {
            forceSyncAndIndexForAiNow()
        }
    }

    // Suspends until this editor's own save+index has actually landed, unlike forceSyncAndIndexForAi()
    // which just fires the work off - callers that need the freshly typed content searchable before
    // they proceed (e.g. the AI chat about to query the vector index) must await this instead.
    suspend fun forceSyncAndIndexForAiNow() {
        val currentHash = computeBlocksHash()
        if (currentHash != lastIndexedContentHash) {
            withContext(Dispatchers.IO + NonCancellable) {
                performSave()
                try {
                    performIndexing()
                    lastIndexedContentHash = currentHash
                    hasEditsSinceLastIndexing = false
                    AiEventBus.notifyIndexComplete()
                } catch (_: Exception) {
                    // Handle error
                }
            }
        }
        databaseBlockEditor.indexChangedRowsForAiNow()
    }
    // ----

    protected val _blocks = MutableStateFlow<List<NoteBlock>>(emptyList())
    var lastIndexedContentHash: Int = 0
    /** Sums up everything AI chat indexes, so a changed note can be told from an unchanged one. */
    fun computeBlocksHash(): Int {
        return _blocks.value
            .filter { !it.isDeleted }
            .joinToString(separator = "|") { block ->
                when (block) {
                    is TextBlock -> "${block.id}:${block.text}"
                    is HeadingBlock -> "${block.id}:${block.text}"
                    is CheckboxBlock -> "${block.id}:${block.text}:${block.isChecked}"
                    is BulletedListBlock -> "${block.id}:${block.text}"
                    is NumberedListBlock -> "${block.id}:${block.text}"
                    is ToggleBlock -> "${block.id}:${block.text}"
                    is CalloutBlock -> "${block.id}:${block.text}"
                    is CodeBlock -> "${block.id}:${block.code}"
                    is QuoteBlock -> "${block.id}:${block.text}"
                    is PropertyBlock -> "${block.id}:${block.label}:${block.valueAsText()}:${block.personNoteIds.joinToString(",")}"
                    is DatabaseBlock -> "${block.id}:${block.title}"
                    is MovieBlock -> "${block.id}:${block.summaryLine()}"
                    is WatchlistBlock -> "${block.id}:${block.title}"
                    is ReadingListBlock -> "${block.id}:${block.title}"
                    is BookBlock -> "${block.id}:${block.summaryLine()}:${block.details?.genres}:${block.details?.description}"
                    is CredentialsBlock -> "${block.id}:${block.serviceName}:${block.loginUrl}"
                    else -> block.id
                }
            }
            .hashCode()
    }

    // Blocks materialized for display only, never persisted - overridden by DailyEditorViewModel to
    // surface other days'/notes' recurring checkboxes whose expansion lands on the currently loaded
    // day (see extraVisibleBlocks doc there). Kept entirely out of _blocks so every existing save
    // path (performSave, selectDate's reconcile-on-navigate-away, ...) stays untouched and can't
    // accidentally persist a virtual occurrence into the wrong note.
    protected open val extraVisibleBlocks: StateFlow<List<NoteBlock>> = MutableStateFlow(emptyList())

    // Deferred via `by lazy` rather than an eager property initializer: this combines with
    // extraVisibleBlocks, an `open val` a subclass constructor hasn't finished assigning yet at the
    // point this class's own constructor runs - evaluating it eagerly here would observe the
    // subclass's backing field before it's set. Lazy defers first evaluation to first access, which
    // never happens until after the subclass is fully constructed.
    val visibleBlocks: StateFlow<List<NoteBlock>> by lazy {
        combine(_blocks, extraVisibleBlocks) { allBlocks, extra ->
            val visible = blocksShownInEditor(allBlocks)
            val realIds = visible.mapTo(HashSet()) { it.id }
            val (pinnedReal, unpinnedReal) = visible.partition { it.isPinned }

            val ordered = orderForDisplay(pinnedReal, extra.filter { it.id !in realIds }, unpinnedReal)

            val deduped = LinkedHashMap<String, NoteBlock>()
            ordered.forEach { deduped[it.id] = it }
            deduped.values.toList()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    /** How many of each to-do's direct subtasks in this note are done, for to-dos that have any. */
    val subtaskProgressById: StateFlow<Map<String, SubtaskProgress>> = _blocks
        .map { allBlocks -> subtaskProgressByTaskId(allBlocks, allBlocks.parentTaskIdsBySubtaskId()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val noteColumnLayout: StateFlow<NoteColumnLayout> = _blocks
        .map { allBlocks -> noteColumnLayoutOf(allBlocks, drawsRowsSideBySide = isDesktopPlatform) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, EmptyNoteColumnLayout)

    protected val _focusRequest = MutableStateFlow<FocusRequest?>(null)
    val focusRequest: StateFlow<FocusRequest?> = _focusRequest.asStateFlow()

    protected val _selectionRequest = MutableStateFlow<SelectionRequest?>(null)
    val selectionRequest: StateFlow<SelectionRequest?> = _selectionRequest.asStateFlow()

    protected val _selectedBlockIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedBlockIds: StateFlow<Set<String>> = _selectedBlockIds.asStateFlow()
    val selectedBlockIdsWithEverythingInside: StateFlow<Set<String>> =
        combine(_selectedBlockIds, _blocks) { selectedIds, allBlocks -> allBlocks.idsWithEverythingInside(selectedIds) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    protected val _pendingRecurringDeletion = MutableStateFlow<PendingRecurringDeletion?>(null)
    val pendingRecurringDeletion: StateFlow<PendingRecurringDeletion?> = _pendingRecurringDeletion.asStateFlow()

    // A "virtual occurrence" is a CheckboxBlock materialized into _blocks for a recurring series
    // whose literal storage lives elsewhere (see DailyEditorViewModel) - only DailyEditorViewModel
    // overrides these; NoteEditorViewModel never has any, so the defaults are all no-ops/false.
    // Interleaves the three display groups. Base keeps them as three contiguous runs; only
    // DailyEditorViewModel overrides this, to merge recurring checkboxes into the virtual band and
    // sort the result by reminder time. Purely presentational - `extra` is display-only and the
    // real blocks keep their _blocks order, so nothing here reaches a save path. Implementations
    // must return every input block exactly once and must not fabricate new ones.
    protected open fun orderForDisplay(
        pinned: List<NoteBlock>,
        extra: List<NoteBlock>,
        rest: List<NoteBlock>
    ): List<NoteBlock> = pinned + extra + rest

    protected open fun isVirtualOccurrence(blockId: String): Boolean = false
    protected open fun onVirtualOccurrenceToggled(blockId: String, isChecked: Boolean) {}
    protected open fun onVirtualOccurrenceTextEdited(blockId: String, text: String) {}
    protected open fun virtualOccurrenceDate(blockId: String): String? = null
    open val dailyPageDate: LocalDate? get() = null

    private fun occurrenceDateFor(block: CheckboxBlock, blockId: String): String? {
        if (isVirtualOccurrence(blockId)) return virtualOccurrenceDate(blockId)
        return block.reminderTimestamp?.let {
            Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
        }
    }

    protected fun requestRecurringDeletion(recurringTargets: List<RecurringDeletionTarget>, plainBlockIds: Set<String> = emptySet()) {
        _pendingRecurringDeletion.value = PendingRecurringDeletion(recurringTargets, plainBlockIds)
    }

    fun dismissRecurringDeletion() {
        _pendingRecurringDeletion.value = null
    }

    // Removes the affected blocks from view immediately (optimistic - the repository call below is
    // the actual source of truth) without going through modifyBlocks/scheduleAutosave, matching
    // DailyEditorViewModel.removeBlockLocally's precedent for edits that persist themselves rather
    // than through the normal whole-note save path.
    fun confirmRecurringDeletion(scope: RecurrenceEditScope) {
        val pending = _pendingRecurringDeletion.value ?: return
        _pendingRecurringDeletion.value = null
        autosaveJob?.cancel()

        val idsToStrip = pending.recurringTargets.mapTo(mutableSetOf()) { it.blockId } + pending.plainBlockIds
        _blocks.update { list -> list.filterNot { it.id in idsToStrip } }
        clearSelection()

        viewModelScope.launch(Dispatchers.IO) {
            try {
                pending.recurringTargets.forEach { target ->
                    calendarTaskRepository.applyScopedDelete(target.blockId, target.occurrenceDate, scope)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (pending.plainBlockIds.isNotEmpty()) {
            performPlainDeletion(pending.plainBlockIds)
        }
    }

    protected var currentlyFocusedBlockId: String? = null
    protected var autosaveJob: Job? = null
    protected var indexingJob: Job? = null

    // Returns whether the write actually persisted - implementations catch their own IO failures
    // rather than throwing, so callers that need to react to (e.g. revert an optimistic UI change on)
    // a failed save must check this rather than relying on an exception
    protected abstract suspend fun performSave(): Boolean
    protected abstract suspend fun performIndexing()
    protected abstract suspend fun spaceIdOfThisNote(): String?

    /** Where this note can move inside its space, which is also where its table rows can become pages; none for daily pages. */
    open val destinationChoices: StateFlow<NoteDestinationChoices> = MutableStateFlow(NO_NOTE_DESTINATION_CHOICES).asStateFlow()

    /** Copies the notes into another space's folder and returns how many copies were made; none where the screen offers no other space. */
    open suspend fun copyNotesToSpace(noteIds: List<String>, destination: NoteDestination): Int = 0

    /** Loads the places in every space, the notes' own first, and a few recent ones to suggest; none where the screen offers no folders. */
    open suspend fun loadMovePlaces(noteIds: List<String>): NotePlaces = NO_NOTE_PLACES

    val allLinkableNotes: StateFlow<List<NoteMetadataEntity>> = combine(
        repository.getLinkableNotesWithDailyPageNotes(),
        peopleRepository.observePeople()
    ) { notes, people -> notes + people }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val notesInEverySpace: StateFlow<List<NoteMetadataEntity>> = repository.getNotesInEverySpaceForMentions()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val customProperties: StateFlow<List<CustomPropertyEntity>> = propertyRepository.getCustomProperties()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    protected var lastLocalMutationTime: Long = 0L
    private val LOCAL_MUTATION_COOLDOWN_MS = 3000L

    protected fun isWithinLocalMutationCooldown(): Boolean =
        System.currentTimeMillis() - lastLocalMutationTime < LOCAL_MUTATION_COOLDOWN_MS

    private val POSTPONED_REFRESH_SHORTEST_WAIT_MS = 100L
    private var postponedDiskRefreshJob: Job? = null

    protected fun refreshFromDiskOncePaused(refresh: suspend () -> Unit) {
        postponedDiskRefreshJob?.cancel()
        postponedDiskRefreshJob = viewModelScope.launch {
            while (true) {
                autosaveJob?.join()
                val cooldownLeftMs = LOCAL_MUTATION_COOLDOWN_MS - (System.currentTimeMillis() - lastLocalMutationTime)
                if (cooldownLeftMs <= 0 && autosaveJob?.isActive != true) break
                delay(maxOf(cooldownLeftMs, POSTPONED_REFRESH_SHORTEST_WAIT_MS).milliseconds)
            }
            refresh()
        }
    }

    protected val editorDiskReconciler = EditorDiskReconciler()

    init {
        viewModelScope.launch {
            _blocks.collect { blocks -> editorDiskReconciler.rememberBlocksShown(blocks) }
        }
    }

    protected var hasEditsSinceLastIndexing = false

    /** Saves one second after the last edit; the next save is stored before the old one is cancelled, so a waiting refresh always sees it. */
    open fun scheduleAutosave() {
        hasEditsSinceLastIndexing = true

        val replacedAutosaveJob = autosaveJob
        // Waits for a pause in typing, then saves
        autosaveJob = viewModelScope.launch {
            delay(1000L.milliseconds)
            performSave()
        }
        replacedAutosaveJob?.cancel()
    }

    suspend fun flushPendingSave() {
        if (autosaveJob?.isActive == true) {
            autosaveJob?.cancel()
            performSave()
        }
    }

    /** Writes the table rows and then the page; an edited page that could not be stored counts as unsaved. */
    override suspend fun saveUnsavedWork(): Boolean {
        if (isDiscarded) return true
        val areTableRowsSaved = databaseBlockEditor.finishWritesAndReport()
        autosaveJob?.cancel()
        val isPageSaved = performSave() || !hasEditsSinceLastIndexing
        return areTableRowsSaved && isPageSaved
    }

    private var isDiscarded = false

    // Called when the note this editor is bound to is being deleted while the editor is still
    // open. Without this, the save in onCleared would write the note straight back to disk.
    fun discardPendingWrites() {
        isDiscarded = true
        autosaveJob?.cancel()
    }

    // A reactive collector's disk/sync snapshot can legitimately be older than what's already in
    // _blocks (e.g. it was queued before a just-completed local edit committed, or a self-host sync
    // pass reconciled a not-yet-pushed prior state) - the LOCAL_MUTATION_COOLDOWN_MS window is a
    // heuristic, not a guarantee the write has landed everywhere in time. Blindly replacing _blocks
    // with such a snapshot flips a field like isPinned back momentarily until the next correct
    // emission reasserts it, which is exactly what shows up as a block un-pinning and re-pinning
    // itself. Reconciling per-block by updatedAt (the same last-write-wins principle used throughout
    // the sync/merge code) keeps whichever version - incoming or already in memory - is actually newer.
    protected fun preserveNewerLocalBlocks(incoming: List<NoteBlock>): List<NoteBlock> {
        val current = _blocks.value
        if (current.isEmpty()) return incoming
        val currentById = current.associateBy { it.id }
        val reconciled = incoming.map { block ->
            val existing = currentById[block.id]
            if (existing != null && existing.updatedAt > block.updatedAt) existing else block
        }
        val reconciledIds = reconciled.mapTo(HashSet()) { it.id }
        val localOnly = current.filter { it.id !in reconciledIds }
        return if (localOnly.isEmpty()) reconciled else reconciled + localOnly
    }

    protected fun isNoteActuallyEmpty(blocks: List<NoteBlock>): Boolean {
        if (blocks.isEmpty()) return true
        if (blocks.size == 1) {
            val first = blocks.first()
            return first is TextBlock && first.text.isBlank()
        }
        return false
    }

    fun togglePinSelectedBlocks() {
        val toToggle = _selectedBlockIds.value
        if (toToggle.isEmpty()) return
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            val idsToFlip = list.idsWithEachRowBlockReplacedByItsRow(toToggle)
            list.map { b -> if (b.id in idsToFlip) b.withPin(!b.isPinned, now) else b }
        }
        clearSelection()
        scheduleAutosave()
    }

    // Non-null only while every alignable block currently shares one alignment - drives which icon
    // in NoteOptions shows as active. A mixed note (or one with no alignable blocks yet) shows none.
    val blockAlignment: StateFlow<TextAlignment?> = _blocks.map { list ->
        list.mapNotNullTo(HashSet()) { it.textAlignmentOrNull() }.singleOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setAllBlocksAlignment(alignment: TextAlignment) {
        val now = System.currentTimeMillis()
        modifyBlocks { list -> list.map { it.withTextAlignment(alignment, now) } }
        scheduleAutosave()
    }

    /** Aligns the text of the selected blocks; a selected Callout 2 aligns its top row. */
    fun setSelectedBlocksAlignment(alignment: TextAlignment) {
        val ids = selectedIdsWithCalloutBoxesAsTheirTopRow()
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        modifyBlocks { list -> list.map { b -> if (b.id in ids) b.withTextAlignment(alignment, now) else b } }
        scheduleAutosave()
    }

    fun setSelectedBlocksBackgroundColor(colorName: String?) {
        setBackgroundColorOfBlocks(_selectedBlockIds.value, colorName)
    }

    /** Colors the text of the selected blocks; a selected Callout 2 colors its top row. */
    fun setSelectedBlocksTextColor(colorName: String?) {
        val ids = selectedIdsWithCalloutBoxesAsTheirTopRow()
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            list.map { b -> if (b.id in ids) withWholeBlockTextColorSet(b, colorName, now) else b }
        }
        scheduleAutosave()
    }

    protected fun modifyBlocks(action: (List<NoteBlock>) -> List<NoteBlock>) {
        lateinit var newList: List<NoteBlock>
        val currentList = _blocks.getAndUpdate { list ->
            val now = System.currentTimeMillis()
            val rawList = withValidColumnShape(action(list), now)
                .withChildrenPinnedLikeTheirToggleOrCallout(now)
                .withBlocksPinnedLikeTheirColumnRow(now)

            val segregatedList = if (rawList.any { it.isPinned }) {
                val pinned = rawList.filter { it.isPinned }
                val unpinned = rawList.filter { !it.isPinned }
                pinned + unpinned
            } else {
                rawList
            }

            val renumbered = if (segregatedList.any { it is NumberedListBlock }) {
                recalculateNumberedLists(segregatedList)
            } else {
                segregatedList
            }

            val withTrailingBlock = renumbered.toMutableList()
            val lastVisible = withTrailingBlock.lastOrNull { !it.isDeleted }
            val needsTrailing = lastVisible == null ||
                    lastVisible !is TextBlock ||
                    lastVisible.text.isNotEmpty() ||
                    lastVisible.isPinned ||
                    withTrailingBlock.isInsideAColumn(lastVisible.id)
            if (needsTrailing) {
                withTrailingBlock.add(
                    TextBlock(
                        id = UUID.randomUUID().toString(),
                        text = "",
                        indentationLevel = 0,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }

            newList = withTrailingBlock
            newList
        }

        if (currentList == newList) return

        lastLocalMutationTime = System.currentTimeMillis()
        if (!isApplyingHistory && !isRecordingDatabaseStepByHand) recordHistory(currentList, newList)
    }

    private data class HistoryEntry(
        val before: List<NoteBlock>,
        val after: List<NoteBlock>,
        val coalescingKey: String?,
        val databaseRowChanges: List<DatabaseRowChange> = emptyList(),
        val databaseSettingsChanges: List<DatabaseSettingsChange> = emptyList()
    )

    private val undoStack = ArrayDeque<HistoryEntry>()
    private val redoStack = ArrayDeque<HistoryEntry>()
    private var isApplyingHistory = false
    private var isRecordingDatabaseStepByHand = false
    private var historyGeneration = 0
    private var historyCoalescingSealed = true
    private val maxHistoryDepth = 100

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private fun historyTextOf(block: NoteBlock): String? = when (block) {
        is TextBlock -> block.text
        is HeadingBlock -> block.text
        is CheckboxBlock -> block.text
        is BulletedListBlock -> block.text
        is NumberedListBlock -> block.text
        is ToggleBlock -> block.text
        is CalloutBlock -> block.text
        is QuoteBlock -> block.text
        is CodeBlock -> block.code
        is PropertyBlock -> block.text
        is DatabaseBlock -> block.title + block.views.flatMap { it.filters }.joinToString(separator = "") { it.text }
        else -> null
    }

    private fun changedBlockIds(before: List<NoteBlock>, after: List<NoteBlock>): Set<String> {
        val beforeById = before.associateBy { it.id }
        val afterById = after.associateBy { it.id }
        return (beforeById.keys + afterById.keys).filterTo(mutableSetOf()) { beforeById[it] != afterById[it] }
    }

    private fun coalescingKeyFor(before: List<NoteBlock>, after: List<NoteBlock>): String? {
        val changed = changedBlockIds(before, after)
        if (changed.size != 1) return null
        val id = changed.first()
        val previous = before.firstOrNull { it.id == id } ?: return null
        val current = after.firstOrNull { it.id == id } ?: return null
        if (previous::class != current::class || previous.isDeleted != current.isDeleted) return null
        val previousText = historyTextOf(previous) ?: return null
        val currentText = historyTextOf(current) ?: return null
        return if (previousText == currentText) null else id
    }

    private fun endsOnWordBoundary(after: List<NoteBlock>, id: String): Boolean {
        val text = after.firstOrNull { it.id == id }?.let { historyTextOf(it) } ?: return true
        return text.isEmpty() || text.last().isWhitespace()
    }

    private fun mergesIntoCreationStreak(before: List<NoteBlock>, after: List<NoteBlock>, top: HistoryEntry?): Boolean {
        if (top == null) return false
        val id = changedBlockIds(before, after).singleOrNull() ?: return false
        val newBlock = after.firstOrNull { it.id == id } ?: return false
        if (historyTextOf(newBlock) != null) return false
        return changedBlockIds(top.before, top.after) == setOf(id) && top.before.none { it.id == id }
    }

    private fun recordHistory(before: List<NoteBlock>, after: List<NoteBlock>) {
        redoStack.clear()
        val top = undoStack.lastOrNull()

        if (mergesIntoCreationStreak(before, after, top)) {
            undoStack[undoStack.lastIndex] = top!!.copy(after = after)
            historyCoalescingSealed = true
            updateHistoryFlags()
            return
        }

        val key = coalescingKeyFor(before, after)
        val coalesced = key != null && !historyCoalescingSealed && top != null && top.coalescingKey == key
        if (coalesced) {
            undoStack[undoStack.lastIndex] = top.copy(after = after)
        } else {
            undoStack.addLast(HistoryEntry(before, after, key))
            while (undoStack.size > maxHistoryDepth) undoStack.removeFirst()
        }
        historyCoalescingSealed = key == null || endsOnWordBoundary(after, key)
        updateHistoryFlags()
    }

    private fun sealHistoryCoalescing() { historyCoalescingSealed = true }

    /** Makes the next text change its own undo step instead of part of the typing before it. */
    fun startNewUndoStep() = sealHistoryCoalescing()

    private fun updateHistoryFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    protected fun clearUndoHistory() {
        undoStack.clear()
        redoStack.clear()
        historyGeneration++
        historyCoalescingSealed = true
        updateHistoryFlags()
    }

    private fun pushHistoryEntry(entry: HistoryEntry) {
        redoStack.clear()
        undoStack.addLast(entry)
        while (undoStack.size > maxHistoryDepth) undoStack.removeFirst()
        historyCoalescingSealed = true
        updateHistoryFlags()
    }

    fun undo() {
        if (databaseBlockEditor.hasUnfinishedWrites()) {
            viewModelScope.launch {
                databaseBlockEditor.finishWrites()
                undoLatestStep()
            }
            return
        }
        undoLatestStep()
    }

    fun redo() {
        if (databaseBlockEditor.hasUnfinishedWrites()) {
            viewModelScope.launch {
                databaseBlockEditor.finishWrites()
                redoLatestStep()
            }
            return
        }
        redoLatestStep()
    }

    private fun undoLatestStep() {
        val entry = undoStack.removeLastOrNull() ?: return
        if (entry.before !== entry.after) {
            applyHistory(entry, restoreBefore = true)
            focusHistoryTarget(entry, restoreBefore = true)
        }
        databaseBlockEditor.applyHistoryStep(entry.databaseRowChanges, entry.databaseSettingsChanges, HistoryDirection.UNDO)
        redoStack.addLast(entry)
        historyCoalescingSealed = true
        updateHistoryFlags()
        scheduleAutosave()
    }

    private fun redoLatestStep() {
        val entry = redoStack.removeLastOrNull() ?: return
        if (entry.before !== entry.after) {
            applyHistory(entry, restoreBefore = false)
            focusHistoryTarget(entry, restoreBefore = false)
        }
        databaseBlockEditor.applyHistoryStep(entry.databaseRowChanges, entry.databaseSettingsChanges, HistoryDirection.REDO)
        undoStack.addLast(entry)
        historyCoalescingSealed = true
        updateHistoryFlags()
        scheduleAutosave()
    }

    private val databaseBlockHost: DatabaseBlockHost = object : DatabaseBlockHost {
        override val historyGeneration: Int
            get() = this@BaseEditorViewModel.historyGeneration

        override val blocks: StateFlow<List<NoteBlock>>
            get() = _blocks

        override val pageDestinationChoices: StateFlow<NoteDestinationChoices>
            get() = destinationChoices

        override suspend fun copyNotesToSpace(noteIds: List<String>, destination: NoteDestination): Int =
            this@BaseEditorViewModel.copyNotesToSpace(noteIds, destination)

        override suspend fun loadMovePlaces(noteIds: List<String>): NotePlaces =
            this@BaseEditorViewModel.loadMovePlaces(noteIds)

        override fun findDatabaseBlock(blockId: String): DatabaseBlock? {
            val viewBlock = databaseViewBlock(blockId) ?: return null
            val settings = databaseBlockEditor.settingsOf(viewBlock.databaseId) ?: return null
            return viewBlock.withSharedSettingsFrom(settings).withActiveViewOf(deviceTableLayoutStore.currentLayoutOf(blockId))
        }

        override fun changeDatabaseBlock(blockId: String, change: (DatabaseBlock) -> DatabaseBlock) {
            changeDatabaseThroughView(blockId, change, rowChanges = emptyList(), now = System.currentTimeMillis())
        }

        override fun showDatabaseView(blockId: String, viewId: String) {
            deviceTableLayoutStore.setActiveViewId(blockId, viewId)
        }

        override fun changeDatabaseBlockTogetherWithRows(
            blockId: String,
            rowChanges: List<DatabaseRowChange>,
            historyGeneration: Int,
            change: (DatabaseBlock) -> DatabaseBlock
        ) {
            if (historyGeneration != this@BaseEditorViewModel.historyGeneration) return
            changeDatabaseThroughView(blockId, change, rowChanges, now = System.currentTimeMillis())
        }

        override fun recordDatabaseRowStep(rowChanges: List<DatabaseRowChange>, typingKey: String?, historyGeneration: Int) {
            if (historyGeneration != this@BaseEditorViewModel.historyGeneration || rowChanges.isEmpty()) return
            val top = undoStack.lastOrNull()
            if (typingKey != null && !historyCoalescingSealed && top != null && top.coalescingKey == typingKey) {
                redoStack.clear()
                undoStack[undoStack.lastIndex] = top.copy(databaseRowChanges = top.databaseRowChanges.mergedWith(rowChanges))
                updateHistoryFlags()
                return
            }
            val currentBlocks = _blocks.value
            pushHistoryEntry(HistoryEntry(currentBlocks, currentBlocks, coalescingKey = typingKey, databaseRowChanges = rowChanges))
            historyCoalescingSealed = typingKey == null
        }

        override fun endDatabaseTypingStep() {
            sealHistoryCoalescing()
        }
    }

    val databaseBlockEditor: DatabaseBlockEditor = DatabaseBlockEditor(repository, propertyRepository, appScope, databaseBlockHost)

    private val movieBlockHost: MovieBlockHost = object : MovieBlockHost {
        override fun changeMovieBlock(blockId: String, change: (MovieBlock) -> MovieBlock) {
            val now = System.currentTimeMillis()
            modifyBlocks { list -> mapBlockById(list, blockId) { if (it is MovieBlock) change(it).copy(updatedAt = now) else it } }
            scheduleAutosave()
        }

        override fun applyWatchStateToTitle(blockId: String, state: WatchState) {
            val now = System.currentTimeMillis()
            modifyBlocks { list -> list.withWatchStateOnAllCopiesOf(blockId, state, now) }
            scheduleAutosave()
            val blocksNow = _blocks.value
            val titleKey = blocksNow.titleKeyOfBlock(blockId) ?: return
            appScope.launch {
                val spaceId = spaceIdOfThisNote() ?: return@launch
                SyncCoordinator.mutex.withLock {
                    repository.shareWatchStateWithOtherNotes(spaceId, titleKey, state, blocksNow.idsOfBlocksShowingTitle(titleKey))
                }
            }
        }

        override suspend fun newestWatchStateInThisSpace(details: MovieDetails): WatchState? {
            val titleKey = details.titleKey()
            val stateInThisNote = _blocks.value
                .filterIsInstance<MovieBlock>()
                .filter { !it.isDeleted && it.titleKey() == titleKey }
                .maxByOrNull { it.watchStateChangedAt }
                ?.watchState()
            val stateElsewhere = spaceIdOfThisNote()?.let { spaceId -> repository.findNewestWatchState(spaceId, titleKey) }
            return listOfNotNull(stateInThisNote, stateElsewhere).maxByOrNull { it.changedAt }
        }
    }

    val movieBlockEditor: MovieBlockEditor = MovieBlockEditor(movieTitleSource, webImageFetcher, viewModelScope, movieBlockHost)

    private val bookBlockHost: BookBlockHost = object : BookBlockHost {
        /** Changes the block and marks it as edited, unless the change left it the same. */
        override fun changeBookBlock(blockId: String, change: (BookBlock) -> BookBlock) {
            val now = System.currentTimeMillis()
            modifyBlocks { list ->
                mapBlockById(list, blockId) { block ->
                    val changedBlock = if (block is BookBlock) change(block) else block
                    if (changedBlock == block) block else changedBlock.withUpdatedAt(now)
                }
            }
            scheduleAutosave()
        }

        /** Updates the copies in this note at once, then the ones in the space's other notes. */
        override fun applyReadingStateToBook(blockId: String, state: ReadingState) {
            val openLibraryId = (_blocks.value.firstOrNull { it.id == blockId } as? BookBlock)?.details?.openLibraryId ?: return
            val now = System.currentTimeMillis()
            modifyBlocks { list -> list.withReadingStateOnAllCopiesOf(openLibraryId, state, now) }
            scheduleAutosave()
            val changedBlockIds = _blocks.value.filter { it.showsBook(openLibraryId) }.mapTo(HashSet()) { it.id }
            // Runs in the app's scope so the other notes are still updated when this note is closed right away.
            appScope.launch {
                val spaceId = spaceIdOfThisNote() ?: return@launch
                SyncCoordinator.mutex.withLock {
                    repository.shareReadingStateWithOtherNotes(spaceId, openLibraryId, state, changedBlockIds)
                }
            }
        }

        /** Compares this note, which may have unsaved changes, with the rest of the space. */
        override suspend fun newestReadingStateInThisSpace(openLibraryId: String): ReadingState? {
            val stateInThisNote = _blocks.value.newestReadingStateOf(openLibraryId)
            val stateElsewhere = spaceIdOfThisNote()?.let { spaceId -> repository.findNewestReadingState(spaceId, openLibraryId) }
            return listOfNotNull(stateInThisNote, stateElsewhere).maxByOrNull { it.changedAt }
        }
    }

    /** Changes the book blocks of this note. */
    val bookBlockEditor: BookBlockEditor = BookBlockEditor(bookTitleSource, webImageFetcher, viewModelScope, bookBlockHost)

    val watchlistBlockEditor: WatchlistBlockEditor = WatchlistBlockEditor(repository, movieTitleSource, webImageFetcher, appScope, deviceTableLayoutStore) { blockId, change ->
        val now = System.currentTimeMillis()
        modifyBlocks { list -> mapBlockById(list, blockId) { if (it is WatchlistBlock) change(it).copy(updatedAt = now) else it } }
        scheduleAutosave()
    }

    /** Changes the reading lists of this note and the books in them. */
    val readingListBlockEditor: ReadingListBlockEditor = ReadingListBlockEditor(
        repository = repository,
        titleSource = bookTitleSource,
        webImageFetcher = webImageFetcher,
        appScope = appScope,
        deviceTableLayoutStore = deviceTableLayoutStore
    ) { blockId, change ->
        val now = System.currentTimeMillis()
        modifyBlocks { list -> mapBlockById(list, blockId) { if (it is ReadingListBlock) change(it).copy(updatedAt = now) else it } }
        scheduleAutosave()
    }

    init {
        viewModelScope.launch { databaseBlockEditor.keepDatabaseSettingsUpdated() }
        viewModelScope.launch { databaseBlockEditor.restoreColumnsEditedAfterTheyWereRemoved() }
    }

    private fun DatabaseBlock.changedTo(changedBlock: DatabaseBlock, now: Long): DatabaseBlock =
        if (changedBlock == this) this else changedBlock.copy(updatedAt = now).withSettingTimesStamped(before = this, now)

    private fun databaseViewBlock(blockId: String): DatabaseBlock? =
        _blocks.value.firstOrNull { it.id == blockId && !it.isDeleted } as? DatabaseBlock

    private fun changeDatabaseThroughView(
        blockId: String,
        change: (DatabaseBlock) -> DatabaseBlock,
        rowChanges: List<DatabaseRowChange>,
        now: Long
    ) {
        val viewBlock = databaseViewBlock(blockId)
        val settings = viewBlock?.let { databaseBlockEditor.settingsOf(it.databaseId) }
        if (viewBlock == null || settings == null) {
            if (rowChanges.isNotEmpty()) {
                val currentBlocks = _blocks.value
                pushHistoryEntry(HistoryEntry(currentBlocks, currentBlocks, coalescingKey = null, databaseRowChanges = rowChanges))
            }
            return
        }
        val viewChange = viewBlock.changedThroughView(settings, change)
        val settingsAfter = settings.changedTo(viewChange.settings, now)
        val settingsChanges = if (settingsAfter === settings) {
            emptyList()
        } else {
            listOf(DatabaseSettingsChange(before = settings, after = settingsAfter))
        }
        fun withViewChanged(list: List<NoteBlock>): List<NoteBlock> =
            mapBlockById(list, viewBlock.id) { if (it is DatabaseBlock) it.changedTo(viewChange.viewBlock, now) else it }

        if (settingsChanges.isEmpty() && rowChanges.isEmpty()) {
            modifyBlocks(::withViewChanged)
            scheduleAutosave()
            return
        }

        val blocksBefore = _blocks.value
        isRecordingDatabaseStepByHand = true
        modifyBlocks(::withViewChanged)
        isRecordingDatabaseStepByHand = false
        val blocksAfter = _blocks.value

        val titleTypingKey = settingsChanges.singleOrNull()
            ?.takeIf { it.changesOnlyTheTitle && blocksAfter === blocksBefore && rowChanges.isEmpty() }
            ?.let { "database-title:${viewBlock.databaseId}" }
        if (settingsChanges.isNotEmpty()) {
            databaseBlockEditor.saveSettings(settingsAfter, waitsForMoreTyping = titleTypingKey != null)
        }

        val top = undoStack.lastOrNull()
        if (titleTypingKey != null && !historyCoalescingSealed && top != null && top.coalescingKey == titleTypingKey) {
            redoStack.clear()
            undoStack[undoStack.lastIndex] = top.copy(databaseSettingsChanges = top.databaseSettingsChanges.combinedWith(settingsChanges))
            updateHistoryFlags()
        } else {
            pushHistoryEntry(
                HistoryEntry(
                    before = blocksBefore,
                    after = blocksAfter,
                    coalescingKey = titleTypingKey,
                    databaseRowChanges = rowChanges,
                    databaseSettingsChanges = settingsChanges
                )
            )
        }
        historyCoalescingSealed = titleTypingKey == null || settingsAfter.title.isEmpty() || settingsAfter.title.last().isWhitespace()
        scheduleAutosave()
    }

    suspend fun getLinkableDatabases(): List<LinkableDatabase> = repository.getLinkableDatabases()

    private fun focusHistoryTarget(entry: HistoryEntry, restoreBefore: Boolean) {
        val changed = changedBlockIds(entry.before, entry.after)
        val current = _blocks.value

        // Only blocks that host a text field can take focus. NoteBlockItem attaches its
        // FocusRequester exclusively inside the isTextBased branch, so targeting an
        // ImageBlock/VoiceBlock leaves the requester unattached:
        // requestFocus() throws, nothing claims the input session, and the IME closes.
        val target = current.firstOrNull { it.id in changed && !it.isDeleted && historyTextOf(it) != null }
            ?: nearestTextNeighbour(current, changed)
            ?: return

        val toText = historyTextOf(target)
        val fromSnapshot = if (restoreBefore) entry.after else entry.before
        val fromText = fromSnapshot.firstOrNull { it.id == target.id }?.let { historyTextOf(it) }
        val offset = if (toText != null && fromText != null) cursorOffsetAfterChange(fromText, toText) else null

        if (target.id != currentlyFocusedBlockId) {
            currentlyFocusedBlockId = target.id
            _focusRequest.value = FocusRequest(id = target.id, placeCursorAtEnd = offset == null)
        }
        if (offset != null) {
            _selectionRequest.value = SelectionRequest(blockId = target.id, selection = TextRange(offset))
        }
    }

    // When the only thing an entry touched is a media block, park the caret on the closest
    // text block instead - preferring the one after it, which is normally the trailing empty block.
    private fun nearestTextNeighbour(current: List<NoteBlock>, changed: Set<String>): NoteBlock? {
        val anchor = current.indexOfFirst { it.id in changed && !it.isDeleted }
        if (anchor == -1) return null
        for (i in anchor + 1 until current.size) {
            val b = current[i]
            if (!b.isDeleted && historyTextOf(b) != null) return b
        }
        for (i in anchor - 1 downTo 0) {
            val b = current[i]
            if (!b.isDeleted && historyTextOf(b) != null) return b
        }
        return null
    }

    private fun cursorOffsetAfterChange(fromText: String, toText: String): Int {
        val prefix = fromText.commonPrefixWith(toText).length
        val suffix = fromText.commonSuffixWith(toText).length
            .coerceAtMost(minOf(fromText.length, toText.length) - prefix)
        return (toText.length - suffix).coerceIn(0, toText.length)
    }

    private fun historySameContent(a: NoteBlock, b: NoteBlock): Boolean =
        a.withUpdatedAt(0L) == b.withUpdatedAt(0L)

    private fun applyHistory(entry: HistoryEntry, restoreBefore: Boolean) {
        val target = if (restoreBefore) entry.before else entry.after
        val expected = if (restoreBefore) entry.after else entry.before
        val changed = changedBlockIds(entry.before, entry.after)
        val targetById = target.associateBy { it.id }
        val expectedById = expected.associateBy { it.id }
        val now = System.currentTimeMillis()

        isApplyingHistory = true
        modifyBlocks { live ->
            val liveById = live.associateBy { it.id }
            val placed = HashSet<String>()
            val result = mutableListOf<NoteBlock>()

            for (targetBlock in target) {
                if (!placed.add(targetBlock.id)) continue
                val liveBlock = liveById[targetBlock.id]
                if (targetBlock.id in changed) {
                    val expectedBlock = expectedById[targetBlock.id]
                    if (liveBlock != null && expectedBlock != null && !historySameContent(liveBlock, expectedBlock)) {
                        result.add(liveBlock)
                    } else {
                        val restoredBlock = targetBlock.withUpdatedAt(now)
                        result.add(
                            if (restoredBlock is DatabaseBlock && liveBlock is DatabaseBlock) {
                                restoredBlock.withSettingTimesStamped(before = liveBlock, now)
                            } else {
                                restoredBlock
                            }
                        )
                    }
                } else {
                    result.add(liveBlock ?: targetBlock)
                }
            }

            for (liveBlock in live) {
                if (!placed.add(liveBlock.id)) continue
                val createdByEntry = liveBlock.id in changed &&
                        !targetById.containsKey(liveBlock.id) &&
                        expectedById.containsKey(liveBlock.id)
                if (createdByEntry) {
                    val expectedBlock = expectedById[liveBlock.id]
                    if (expectedBlock != null && !historySameContent(liveBlock, expectedBlock)) result.add(liveBlock)
                    else result.add(liveBlock.markDeleted())
                } else {
                    result.add(liveBlock)
                }
            }
            result
        }
        isApplyingHistory = false
    }

    fun startHardwareRecording() {
        audioRecorder.startRecording()
    }

    fun stopHardwareRecording(blockId: String, cancel: Boolean = false) {
        val result = audioRecorder.stopRecording(cancel)
        if (result != null && !cancel) {
            handleVoiceRecorded(blockId, result.first, result.second)
        }
    }

    fun playAudio(fileName: String, onComplete: () -> Unit) {
        audioRecorder.play(fileName, onComplete)
    }

    fun stopAudio() {
        audioRecorder.stopPlaying()
    }

    /** Checks or unchecks a to-do in this note, or one day of a repeating to-do shown from another note. */
    fun toggleCheckbox(blockId: String, isChecked: Boolean) {
        if (isVirtualOccurrence(blockId)) {
            onVirtualOccurrenceToggled(blockId, isChecked)
            return
        }
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is CheckboxBlock) {
                    if (isChecked) reminderScheduler.cancel(blockId)
                    it.withChecked(isChecked).copy(updatedAt = now)
                } else it
            }
        }
        scheduleAutosave()
    }

    /** How many unchecked, non-repeating subtasks sit inside this to-do in this note. */
    fun countOpenSubtasks(blockId: String): Int {
        val blocks = _blocks.value
        return blocks.openSubtasksInside(blockId, blocks.parentTaskIdsBySubtaskId()).size
    }

    /** Checks this to-do and every open subtask inside it in this note. */
    fun checkTaskWithSubtasks(blockId: String) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            val idsToCheck = list.idsTickedWithSubtasks(blockId, list.parentTaskIdsBySubtaskId())
            list.map { block ->
                if (block.id in idsToCheck && block is CheckboxBlock) {
                    reminderScheduler.cancel(block.id)
                    block.withChecked(true).copy(updatedAt = now)
                } else block
            }
        }
        scheduleAutosave()
    }

    fun toggleFoldedState(blockId: String) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                when (it) {
                    is ToggleBlock -> it.copy(isExpanded = !it.isExpanded, updatedAt = now)
                    is CalloutBlock -> it.copy(isExpanded = !it.isExpanded, updatedAt = now)
                    else -> it
                }
            }
        }
        scheduleAutosave()
    }

    // A real (non-collapsed) text selection means "format just this range" - otherwise format applies
    // to the whole block.
    fun toggleFormat(format: String) {
        typingStyle = null
        val id = currentlyFocusedBlockId ?: return
        val request = parseFormatRequest(format)
        val selection = GlobalEditorState.currentSelection
        val focusedCellKey = GlobalEditorState.currentlyFocusedTableCellKey
        if (request.name == BackgroundFormatName) {
            if (focusedCellKey == null) setBackgroundColorOfBlocks(setOf(id), request.colorName)
            return
        }
        if (focusedCellKey != null) {
            when (_blocks.value.firstOrNull { it.id == id }) {
                is TableBlock -> {
                    toggleTableCellFormat(id, focusedCellKey, request, selection)
                    return
                }
                else -> Unit
            }
        }
        if (!selection.collapsed) {
            toggleInlineFormat(id, request, selection)
            return
        }
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, id) { b ->
                when (request.name) {
                    "bold" -> updateFormat(b, !b.isBold, b.isItalic, b.isStrikeThrough, b.isUnderlined, b.isHighlighted, now)
                    "italic" -> updateFormat(b, b.isBold, !b.isItalic, b.isStrikeThrough, b.isUnderlined, b.isHighlighted, now)
                    "strike" -> updateFormat(b, b.isBold, b.isItalic, !b.isStrikeThrough, b.isUnderlined, b.isHighlighted, now)
                    "underline" -> updateFormat(b, b.isBold, b.isItalic, b.isStrikeThrough, !b.isUnderlined, b.isHighlighted, now)
                    "highlight" -> withHighlightRequestApplied(b, request, now)
                    TextColorFormatName -> withWholeBlockTextColorSet(b, request.colorName, now)
                    else -> b
                }
            }
        }
        scheduleAutosave()
    }

    private fun withWholeBlockTextColorSet(b: NoteBlock, colorName: String?, now: Long): NoteBlock {
        if (!b.canHaveBlockColors()) return b
        return withTextColorClearedFromSpans(b, now).withBlockColorSet(colorName, now, NoteBlock::textColorNameOrNull, NoteBlock::withTextColor)
    }

    private fun withTextColorClearedFromSpans(b: NoteBlock, now: Long): NoteBlock {
        val spans = b.inlineSpansOrEmpty()
        if (spans.none { span -> span.textColorName != null }) return b

        val spansKeepingOtherFormats = spans
            .map { span -> span.copy(textColorName = null) }
            .filter { span -> span.bold || span.italic || span.strikeThrough || span.underline || span.highlight }
        return b.withInlineSpans(spansKeepingOtherFormats, now)
    }

    private fun NoteBlock.withBlockColorSet(
        colorName: String?,
        now: Long,
        currentColorOf: (NoteBlock) -> String?,
        withColor: NoteBlock.(String?, Long) -> NoteBlock
    ): NoteBlock {
        if (!canHaveBlockColors()) return this
        return if (colorName == currentColorOf(this)) this else withColor(colorName, now)
    }

    fun toggleFormatFromShortcut(format: String) {
        val selection = GlobalEditorState.currentSelection
        if (!selection.collapsed) {
            toggleFormat(format)
            return
        }
        if (GlobalEditorState.currentlyFocusedTableCellKey != null) return
        val id = currentlyFocusedBlockId ?: return
        val block = _blocks.value.firstOrNull { it.id == id && !it.isDeleted } ?: return
        if (block is CodeBlock || block.editableTextOrNull() == null) return
        val caret = selection.start
        val currentStyle = typingStyle?.takeIf { it.blockId == id && it.caret == caret }?.formats
            ?: formatsOfCharacterBeforeCaret(block, caret)
        val toggledStyle = currentStyle.copy().apply { setFormat(format, isOn = !hasFormat(format)) }
        typingStyle = TypingStyle(blockId = id, caret = caret, formats = toggledStyle)
    }

    private fun formatsOfCharacterBeforeCaret(block: NoteBlock, caret: Int): CharFormatFlags {
        val text = getBlockText(block)
        val characterIndex = (if (caret > 0) caret - 1 else caret).coerceAtMost(text.length - 1)
        val formats = if (characterIndex >= 0) {
            block.inlineSpansOrEmpty().toFlagsArray(text.length)[characterIndex].copy()
        } else {
            CharFormatFlags()
        }
        InlineFormatNames.filter { format -> isFormatApplied(block, format) }.forEach { format ->
            formats.setFormat(format, isOn = true, chosenColorName = block.highlightColorNameOrNull())
        }
        return formats
    }

    private fun withTypedTextStyled(b: NoteBlock, newText: String, typedRange: TextRange, style: CharFormatFlags, now: Long): NoteBlock {
        val typedLength = typedRange.length
        val shiftedSpans = b.inlineSpansOrEmpty().map { span ->
            span.copy(
                start = if (span.start < typedRange.start) span.start else span.start + typedLength,
                end = if (span.end <= typedRange.start) span.end else span.end + typedLength
            )
        }
        var styledBlock = withText(b, newText, now, shiftedSpans)
        InlineFormatNames.filter { format -> isFormatApplied(styledBlock, format) && !style.hasFormat(format) }.forEach { format ->
            styledBlock = withWholeBlockFormatMovedIntoSpans(styledBlock, format, newText.length, now)
        }
        val flags = styledBlock.inlineSpansOrEmpty().toFlagsArray(newText.length)
        for (index in typedRange.start until typedRange.end) flags[index] = style.copy()
        return styledBlock.withInlineSpans(flags.toSpans(), now)
    }

    private fun parseFormatRequest(format: String): FormatRequest {
        val chosenColorName = format.substringAfter(':', "")
        return FormatRequest(
            name = format.substringBefore(':'),
            colorName = chosenColorName.takeIf { name ->
                name.isNotEmpty() && name != RemoveColorKeyword
            },
            removesColor = chosenColorName == RemoveColorKeyword
        )
    }

    private fun withHighlightRequestApplied(b: NoteBlock, request: FormatRequest, now: Long): NoteBlock {
        val plainBlock = withHighlightClearedFromSpans(b, now)
        if (request.removesColor) return plainBlock.withHighlight(false, null, now)

        val requestedColorName = request.colorName
        if (requestedColorName == null) {
            if (b.isHighlighted) return plainBlock.withHighlight(false, null, now)
            return plainBlock.withHighlight(true, defaultHighlightColorName, now)
        }

        val currentColorName = b.highlightColorNameOrNull() ?: defaultHighlightColorName
        if (b.isHighlighted && currentColorName == requestedColorName) {
            return plainBlock.withHighlight(false, null, now)
        }
        return plainBlock.withHighlight(true, requestedColorName, now)
    }

    private fun withHighlightClearedFromSpans(b: NoteBlock, now: Long): NoteBlock {
        val spans = b.inlineSpansOrEmpty()
        if (spans.none { span -> span.highlight }) return b

        val spansKeepingOtherFormats = spans
            .map { span -> span.copy(highlight = false, highlightColorName = null) }
            .filter { span -> span.bold || span.italic || span.strikeThrough || span.underline || span.textColorName != null }
        return b.withInlineSpans(spansKeepingOtherFormats, now)
    }

    private fun updateFormat(b: NoteBlock, bld: Boolean, itl: Boolean, stk: Boolean, und: Boolean, hlt: Boolean, now: Long) = when (b) {
        is TextBlock -> b.copy(isBold = bld, isItalic = itl, isStrikeThrough = stk, isUnderlined = und, isHighlighted = hlt, updatedAt = now)
        is HeadingBlock -> b.copy(isBold = bld, isItalic = itl, isStrikeThrough = stk, isUnderlined = und, isHighlighted = hlt, updatedAt = now)
        is CheckboxBlock -> b.copy(isBold = bld, isItalic = itl, isStrikeThrough = stk, isUnderlined = und, isHighlighted = hlt, updatedAt = now)
        is BulletedListBlock -> b.copy(isBold = bld, isItalic = itl, isStrikeThrough = stk, isUnderlined = und, isHighlighted = hlt, updatedAt = now)
        is NumberedListBlock -> b.copy(isBold = bld, isItalic = itl, isStrikeThrough = stk, isUnderlined = und, isHighlighted = hlt, updatedAt = now)
        is ToggleBlock -> b.copy(isBold = bld, isItalic = itl, isStrikeThrough = stk, isUnderlined = und, isHighlighted = hlt, updatedAt = now)
        is CalloutBlock -> b.copy(isBold = bld, isItalic = itl, isStrikeThrough = stk, isUnderlined = und, isHighlighted = hlt, updatedAt = now)
        is CodeBlock -> b
        is QuoteBlock -> b.copy(isBold = bld, isItalic = itl, isStrikeThrough = stk, isUnderlined = und, isHighlighted = hlt, updatedAt = now)
        else -> b
    }

    private fun isFormatApplied(b: NoteBlock, format: String): Boolean = when (format) {
        "bold" -> b.isBold
        "italic" -> b.isItalic
        "strike" -> b.isStrikeThrough
        "underline" -> b.isUnderlined
        "highlight" -> b.isHighlighted
        TextColorFormatName -> b.textColorNameOrNull() != null
        else -> false
    }

    /** Turns a format on or off for the selected blocks, on everywhere when only some have it; a selected Callout 2 formats its top row. */
    fun toggleFormatForSelectedBlocks(format: String) {
        val ids = selectedIdsWithCalloutBoxesAsTheirTopRow()
        if (ids.isEmpty()) return
        val request = parseFormatRequest(format)
        val now = System.currentTimeMillis()
        val turnOn = _blocks.value.any { it.id in ids && !isFormatApplied(it, request.name) }
        modifyBlocks { list ->
            list.map { b ->
                if (b.id !in ids) return@map b
                when (request.name) {
                    "bold" -> updateFormat(b, turnOn, b.isItalic, b.isStrikeThrough, b.isUnderlined, b.isHighlighted, now)
                    "italic" -> updateFormat(b, b.isBold, turnOn, b.isStrikeThrough, b.isUnderlined, b.isHighlighted, now)
                    "strike" -> updateFormat(b, b.isBold, b.isItalic, turnOn, b.isUnderlined, b.isHighlighted, now)
                    "underline" -> updateFormat(b, b.isBold, b.isItalic, b.isStrikeThrough, turnOn, b.isHighlighted, now)
                    "highlight" -> withSelectedBlockHighlight(b, request, turnOn, now)
                    else -> b
                }
            }
        }
        scheduleAutosave()
    }

    private fun withSelectedBlockHighlight(
        b: NoteBlock,
        request: FormatRequest,
        turnOn: Boolean,
        now: Long
    ): NoteBlock {
        val plainBlock = withHighlightClearedFromSpans(b, now)
        if (request.removesColor) return plainBlock.withHighlight(false, null, now)

        val requestedColorName = request.colorName
        return when {
            turnOn -> plainBlock.withHighlight(true, requestedColorName ?: defaultHighlightColorName, now)
            requestedColorName != null -> plainBlock.withHighlight(true, requestedColorName, now)
            else -> plainBlock.withHighlight(false, null, now)
        }
    }

    // Applies [format] to exactly [start, end) of one block's text, leaving the rest of the block
    // untouched. Delegates to toggleInlineSpanFormat, which expands the existing spans + this range
    // into a flat per-character flag array, flips the target flag, and re-derives minimal spans from
    // that - simpler to get right than manually splitting/merging overlapping InlineSpan ranges.
    private fun toggleInlineFormat(blockId: String, request: FormatRequest, selection: TextRange) {
        val now = System.currentTimeMillis()
        var newSelection: TextRange? = null
        modifyBlocks { list ->
            mapBlockById(list, blockId) { b ->
                val text = getBlockText(b)
                val start = selection.min.coerceIn(0, text.length)
                val end = selection.max.coerceIn(0, text.length)
                if (start >= end) return@mapBlockById b
                newSelection = TextRange(start, end)
                val spanBased = withWholeBlockFormatMovedIntoSpans(b, request.name, text.length, now)
                val newSpans = toggleInlineSpanFormat(
                    spanBased.inlineSpansOrEmpty(), text.length, start, end, request
                )
                spanBased.withInlineSpans(newSpans, now)
            }
        }
        newSelection?.let { _selectionRequest.value = SelectionRequest(blockId, it) }
        scheduleAutosave()
    }

    private fun toggleTableCellFormat(blockId: String, cellKey: String, request: FormatRequest, selection: TextRange) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) { b ->
                if (b !is TableBlock) return@mapBlockById b
                val cellText = tableCellTextAt(b.rows, cellKey)
                val start = selection.min.coerceIn(0, cellText.length)
                val end = selection.max.coerceIn(0, cellText.length)

                if (start < end) {
                    val spansBefore = spansWithCellStyleMovedIn(
                        b.cellSpans[cellKey].orEmpty(), b.cellStyles[cellKey], request.name, cellText.length
                    )
                    val newSpans = toggleInlineSpanFormat(spansBefore, cellText.length, start, end, request)
                    b.copy(
                        cellSpans = b.cellSpans + (cellKey to newSpans),
                        cellStyles = withCellFormatCleared(b.cellStyles, cellKey, request.name),
                        updatedAt = now
                    )
                } else {
                    val newStyle = withFormatToggled(b.cellStyles[cellKey] ?: TableCellStyle(), request)
                        ?: return@mapBlockById b
                    b.copy(
                        cellStyles = b.cellStyles + (cellKey to newStyle),
                        cellSpans = withHighlightClearedFromCellSpans(b.cellSpans, cellKey, request.name),
                        updatedAt = now
                    )
                }
            }
        }
        scheduleAutosave()
    }

    private fun withWholeBlockFormatMovedIntoSpans(
        b: NoteBlock,
        format: String,
        textLength: Int,
        now: Long
    ): NoteBlock {
        if (textLength <= 0 || !isFormatApplied(b, format)) return b
        val spansCoveringEverything = if (format == TextColorFormatName) {
            spansWithMissingTextColorFilledIn(b.inlineSpansOrEmpty(), textLength, b.textColorNameOrNull())
        } else {
            setInlineSpanFormat(
                b.inlineSpansOrEmpty(),
                textLength,
                0,
                textLength,
                format,
                isOn = true,
                chosenColorName = b.highlightColorNameOrNull()
            )
        }
        return withBlockFormatCleared(b, format, now).withInlineSpans(spansCoveringEverything, now)
    }

    private fun spansWithMissingTextColorFilledIn(spans: List<InlineSpan>, textLength: Int, colorName: String?): List<InlineSpan> {
        val flags = spans.toFlagsArray(textLength)
        for (characterFlags in flags) {
            if (characterFlags.textColorName == null) characterFlags.textColorName = colorName
        }
        return flags.toSpans()
    }

    private fun spansWithCellStyleMovedIn(
        spans: List<InlineSpan>,
        style: TableCellStyle?,
        format: String,
        textLength: Int
    ): List<InlineSpan> {
        if (style == null || textLength <= 0 || !isFormatApplied(style, format)) return spans
        return setInlineSpanFormat(
            spans,
            textLength,
            0,
            textLength,
            format,
            isOn = true,
            chosenColorName = highlightColorNameForCellHex(style.backgroundColorHex)
        )
    }

    private fun withCellFormatCleared(
        styles: Map<String, TableCellStyle>,
        cellKey: String,
        format: String
    ): Map<String, TableCellStyle> {
        val style = styles[cellKey] ?: return styles
        if (!isFormatApplied(style, format)) return styles
        return styles + (cellKey to withFormatCleared(style, format))
    }

    private fun withBlockFormatCleared(b: NoteBlock, format: String, now: Long): NoteBlock = when (format) {
        "bold" -> updateFormat(b, false, b.isItalic, b.isStrikeThrough, b.isUnderlined, b.isHighlighted, now)
        "italic" -> updateFormat(b, b.isBold, false, b.isStrikeThrough, b.isUnderlined, b.isHighlighted, now)
        "strike" -> updateFormat(b, b.isBold, b.isItalic, false, b.isUnderlined, b.isHighlighted, now)
        "underline" -> updateFormat(b, b.isBold, b.isItalic, b.isStrikeThrough, false, b.isHighlighted, now)
        "highlight" -> b.withHighlight(false, null, now)
        TextColorFormatName -> b.withTextColor(null, now)
        else -> b
    }

    private fun isFormatApplied(style: TableCellStyle, format: String): Boolean = when (format) {
        "bold" -> style.isBold
        "italic" -> style.isItalic
        "strike" -> style.isStrikeThrough
        "underline" -> style.isUnderlined
        "highlight" -> style.backgroundColorHex != null &&
                highlightColorNameForCellHex(style.backgroundColorHex) != null
        else -> false
    }

    private fun withFormatCleared(style: TableCellStyle, format: String): TableCellStyle = when (format) {
        "bold" -> style.copy(isBold = false)
        "italic" -> style.copy(isItalic = false)
        "strike" -> style.copy(isStrikeThrough = false)
        "underline" -> style.copy(isUnderlined = false)
        "highlight" -> style.copy(backgroundColorHex = null)
        else -> style
    }

    private fun withFormatToggled(style: TableCellStyle, request: FormatRequest): TableCellStyle? = when (request.name) {
        "bold" -> style.copy(isBold = !style.isBold)
        "italic" -> style.copy(isItalic = !style.isItalic)
        "strike" -> style.copy(isStrikeThrough = !style.isStrikeThrough)
        "underline" -> style.copy(isUnderlined = !style.isUnderlined)
        "highlight" -> style.copy(backgroundColorHex = nextCellHighlightHex(style.backgroundColorHex, request))
        else -> null
    }

    private fun withHighlightClearedFromCellSpans(
        cellSpans: Map<String, List<InlineSpan>>,
        cellKey: String,
        format: String
    ): Map<String, List<InlineSpan>> {
        if (format != "highlight") return cellSpans

        val spans = cellSpans[cellKey].orEmpty()
        if (spans.none { span -> span.highlight }) return cellSpans

        val spansKeepingOtherFormats = spans
            .map { span -> span.copy(highlight = false, highlightColorName = null) }
            .filter { span -> span.bold || span.italic || span.strikeThrough || span.underline || span.textColorName != null }
        return cellSpans + (cellKey to spansKeepingOtherFormats)
    }

    private fun nextCellHighlightHex(currentHex: String?, request: FormatRequest): String? {
        if (request.removesColor) return null

        val requestedColorName = request.colorName
        if (requestedColorName == null) {
            val cellIsAlreadyHighlighted = highlightColorNameForCellHex(currentHex) != null
            return if (cellIsAlreadyHighlighted) null else HighlightColor.defaultColor.cellBackgroundHex
        }

        val requestedHex = savedCustomColorHexOrNull(requestedColorName) ?: HighlightColor.named(requestedColorName).cellBackgroundHex
        return if (currentHex == requestedHex) null else requestedHex
    }

    private fun highlightColorNameForCellHex(cellHex: String?): String? =
        HighlightColor.entries.firstOrNull { color -> color.cellBackgroundHex == cellHex }?.storageName

    private fun tableCellTextAt(rows: List<List<String>>, cellKey: String): String {
        val rowIndex = cellKey.substringBefore(':').toIntOrNull() ?: return ""
        val columnIndex = cellKey.substringAfter(':').toIntOrNull() ?: return ""
        return rows.getOrNull(rowIndex)?.getOrNull(columnIndex) ?: ""
    }

    private fun shiftTableCellSpans(block: TableBlock, newRows: List<List<String>>): Map<String, List<InlineSpan>> {
        if (block.cellSpans.isEmpty()) return block.cellSpans
        val gridShapeIsUnchanged = block.rows.size == newRows.size &&
                block.rows.indices.all { block.rows[it].size == newRows[it].size }
        if (!gridShapeIsUnchanged) return block.cellSpans

        return block.cellSpans.mapValues { (cellKey, spans) ->
            shiftSpansForEdit(spans, tableCellTextAt(block.rows, cellKey), tableCellTextAt(newRows, cellKey))
        }
    }

    private data class TypingStyle(val blockId: String, val caret: Int, val formats: CharFormatFlags)

    private var typingStyle: TypingStyle? = null

    private data class CharFormatFlags(
        var bold: Boolean = false,
        var italic: Boolean = false,
        var strike: Boolean = false,
        var underline: Boolean = false,
        var highlight: Boolean = false,
        var highlightColorName: String? = null,
        var textColorName: String? = null
    )

    private fun CharFormatFlags.hasFormat(format: String): Boolean = when (format) {
        "bold" -> bold
        "italic" -> italic
        "strike" -> strike
        "underline" -> underline
        "highlight" -> highlight
        TextColorFormatName -> textColorName != null
        else -> false
    }

    private fun CharFormatFlags.setFormat(
        format: String,
        isOn: Boolean,
        chosenColorName: String? = null
    ) {
        when (format) {
            "bold" -> bold = isOn
            "italic" -> italic = isOn
            "strike" -> strike = isOn
            "underline" -> underline = isOn
            "highlight" -> {
                highlight = isOn
                highlightColorName =
                    if (isOn) chosenColorName ?: highlightColorName else null
            }
            TextColorFormatName -> textColorName = if (isOn) chosenColorName else null
        }
    }

    private fun List<InlineSpan>.toFlagsArray(length: Int): Array<CharFormatFlags> {
        val flags = Array(length) { CharFormatFlags() }
        for (span in this) {
            val start = span.start.coerceIn(0, length)
            val end = span.end.coerceIn(0, length)
            for (i in start until end) {
                if (span.bold) flags[i].bold = true
                if (span.italic) flags[i].italic = true
                if (span.strikeThrough) flags[i].strike = true
                if (span.underline) flags[i].underline = true
                if (span.highlight) {
                    flags[i].highlight = true
                    flags[i].highlightColorName = span.highlightColorName
                }
                if (span.textColorName != null) flags[i].textColorName = span.textColorName
            }
        }
        return flags
    }

    private fun Array<CharFormatFlags>.toSpans(): List<InlineSpan> {
        val result = mutableListOf<InlineSpan>()
        var i = 0
        while (i < size) {
            val f = this[i]
            if (!f.bold && !f.italic && !f.strike && !f.underline && !f.highlight && f.textColorName == null) {
                i++
                continue
            }
            var j = i + 1
            while (j < size && this[j] == f) j++
            result.add(
                InlineSpan(
                    start = i,
                    end = j,
                    bold = f.bold,
                    italic = f.italic,
                    strikeThrough = f.strike,
                    underline = f.underline,
                    highlight = f.highlight,
                    highlightColorName = f.highlightColorName,
                    textColorName = f.textColorName
                )
            )
            i = j
        }
        return result
    }

    private fun toggleInlineSpanFormat(
        spans: List<InlineSpan>,
        textLength: Int,
        start: Int,
        end: Int,
        request: FormatRequest
    ): List<InlineSpan> {
        if (start >= end || textLength <= 0) return spans
        if (request.removesColor) {
            return setInlineSpanFormat(spans, textLength, start, end, request.name, isOn = false)
        }
        if (request.name == TextColorFormatName) {
            return setInlineSpanFormat(spans, textLength, start, end, request.name, isOn = true, chosenColorName = request.colorName)
        }

        val flags = spans.toFlagsArray(textLength)
        val requestedColorName = request.colorName
        val isFullyOn = (start until end).all { i ->
            flags[i].hasFormat(request.name) &&
                    (requestedColorName == null || effectiveColorNameOf(flags[i], request.name) == requestedColorName)
        }
        return setInlineSpanFormat(
            spans,
            textLength,
            start,
            end,
            request.name,
            isOn = !isFullyOn,
            chosenColorName = requestedColorName
        )
    }

    private fun effectiveColorNameOf(flags: CharFormatFlags, format: String): String? =
        if (format == TextColorFormatName) flags.textColorName else flags.highlightColorName ?: defaultHighlightColorName

    private fun setInlineSpanFormat(
        spans: List<InlineSpan>,
        textLength: Int,
        start: Int,
        end: Int,
        format: String,
        isOn: Boolean,
        chosenColorName: String? = null
    ): List<InlineSpan> {
        if (start >= end || textLength <= 0) return spans
        val flags = spans.toFlagsArray(textLength)
        for (i in start until end) flags[i].setFormat(format, isOn, chosenColorName)
        return flags.toSpans()
    }

    // Keeps InlineSpan offsets valid as the underlying text is edited. Assumes a single contiguous
    // insert/delete (true for normal typing/backspacing/pasting with one cursor) - finds the common
    // prefix/suffix between old and new text and shifts anything outside that edited region by the
    // resulting length delta. A span whose start falls inside the edited region collapses its start
    // to the edit point rather than producing a nonsensical range.
    private fun shiftSpansForEdit(spans: List<InlineSpan>, oldText: String, newText: String): List<InlineSpan> {
        if (spans.isEmpty() || oldText == newText) return spans
        val prefixLen = oldText.commonPrefixWith(newText).length
        val maxSuffix = minOf(oldText.length, newText.length) - prefixLen
        var suffixLen = 0
        while (suffixLen < maxSuffix && oldText[oldText.length - 1 - suffixLen] == newText[newText.length - 1 - suffixLen]) {
            suffixLen++
        }
        val oldChangeStart = prefixLen
        val oldChangeEnd = oldText.length - suffixLen
        val delta = (newText.length - suffixLen) - oldChangeEnd

        fun mapOffset(old: Int): Int = when {
            old <= oldChangeStart -> old
            old >= oldChangeEnd -> old + delta
            else -> oldChangeStart
        }

        return spans.mapNotNull { span ->
            val newStart = mapOffset(span.start)
            val newEnd = mapOffset(span.end)
            if (newStart >= newEnd) null else span.copy(start = newStart, end = newEnd)
        }
    }

    fun setFocusedBlockAlignment(alignment: TextAlignment) {
        val id = currentlyFocusedBlockId ?: return
        val now = System.currentTimeMillis()
        modifyBlocks { list -> mapBlockById(list, id) { it.withTextAlignment(alignment, now) } }
        scheduleAutosave()
    }

    private fun withIndentation(b: NoteBlock, newLevel: Int, now: Long): NoteBlock = when (b) {
        is TextBlock -> b.copy(indentationLevel = newLevel, updatedAt = now)
        is HeadingBlock -> b.copy(indentationLevel = newLevel, updatedAt = now)
        is CheckboxBlock -> b.copy(indentationLevel = newLevel, updatedAt = now)
        is BulletedListBlock -> b.copy(indentationLevel = newLevel, updatedAt = now)
        is NumberedListBlock -> b.copy(indentationLevel = newLevel, updatedAt = now)
        is ToggleBlock -> b.copy(indentationLevel = newLevel, updatedAt = now)
        is CalloutBlock -> b.copy(indentationLevel = newLevel, updatedAt = now)
        is QuoteBlock -> b.copy(indentationLevel = newLevel, updatedAt = now)
        else -> b
    }

    fun adjustIndentation(increment: Boolean) {
        val id = currentlyFocusedBlockId ?: return
        adjustIndentationOfBlocks(setOf(id), increment)
    }

    fun canMoveBlock(blockId: String): Boolean = !isVirtualOccurrence(blockId)

    fun moveBlocks(blockIds: Set<String>, target: BlockDropTarget): Boolean {
        val blocksBeforeMove = _blocks.value
        val now = System.currentTimeMillis()
        modifyBlocks { list -> blocksAfterDrop(list, list.idsWithFullyChosenRowsReplacedByTheirRow(blockIds), target, now) }
        val hasMoved = _blocks.value != blocksBeforeMove
        if (hasMoved) scheduleAutosave()
        return hasMoved
    }

    fun indentationLevelAfterDrop(blockIds: Set<String>, target: BlockDropTarget): Int? =
        indentationLevelForDrop(_blocks.value, idsToMove(blockIds), target)

    fun idsMovedTogetherWhenDragging(blockIds: Set<String>): Set<String> =
        idsOfBlocksMovedTogether(_blocks.value, idsToMove(blockIds))

    private fun idsToMove(blockIds: Set<String>): Set<String> = _blocks.value.idsWithFullyChosenRowsReplacedByTheirRow(blockIds)

    fun setColumnWidthShares(widthSharesByColumnId: Map<String, Float>) {
        if (widthSharesByColumnId.isEmpty()) return
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            list.map { block ->
                val widthShare = widthSharesByColumnId[block.id]
                if (block is ColumnBlock && widthShare != null) block.copy(widthShare = widthShare, updatedAt = now) else block
            }
        }
        scheduleAutosave()
    }

    fun moveBlocksOneStep(blockIds: Set<String>, direction: BlockMoveDirection) {
        val target = dropTargetForMovingOneStep(_blocks.value, idsToMove(blockIds), direction) ?: return
        moveBlocks(blockIds, target)
    }

    fun adjustIndentationForSelectedBlocks(increment: Boolean) = adjustIndentationOfBlocks(_selectedBlockIds.value, increment)

    /** Indents or outdents blocks with everything inside them; outdenting a Callout 2's top row out of the box moves it above the box. */
    fun adjustIndentationOfBlocks(ids: Set<String>, increment: Boolean) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            val readyToShift = if (increment) list else list.withTopRowsLeavingCalloutBoxesMovedAbove(ids)
            readyToShift.withIndentationShiftedWithEverythingInside(ids, increment, readyToShift::lowestIndentationLevelFor, now)
        }
        scheduleAutosave()
    }

    /** Changes the focused block to the chosen type after removing its slash search text; Callout 2 puts the block inside a new box. */
    fun changeFocusedBlockType(type: String) {
        val id = currentlyFocusedBlockId ?: return
        if (type == "callout_box") {
            clearActiveSlashQuery()
            wrapBlocksInCalloutBoxes(setOf(id))
            return
        }
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            spliceAtBlock(list, id) { mutable, idx ->
                val b = mutable[idx]
                val blockHoldsEditableText = b.textAlignmentOrNull() != null
                if (!blockHoldsEditableText) return@spliceAtBlock
                val rawText = getBlockText(b)

                val slashIndex = rawText.lastIndexOf('/')
                val isActivelySearching = slashIndex != -1 && !rawText.substring(slashIndex).contains(" ")
                val cleanedText = if (isActivelySearching) rawText.substring(0, slashIndex) else rawText

                val isNonTextBlock = type == "divider_solid" || type == "divider_dots" || type == "voice"

                if (isNonTextBlock && cleanedText.isNotEmpty()) {
                    val updatedText = when (b) {
                        is TextBlock -> b.copy(text = cleanedText, updatedAt = now)
                        is HeadingBlock -> b.copy(text = cleanedText, updatedAt = now)
                        is CheckboxBlock -> b.copy(text = cleanedText, updatedAt = now)
                        is BulletedListBlock -> b.copy(text = cleanedText, updatedAt = now)
                        is NumberedListBlock -> b.copy(text = cleanedText, updatedAt = now)
                        is ToggleBlock -> b.copy(text = cleanedText, updatedAt = now)
                        is CalloutBlock -> b.copy(text = cleanedText, updatedAt = now)
                        is CodeBlock -> b.copy(code = cleanedText, updatedAt = now)
                        is QuoteBlock -> b.copy(text = cleanedText, updatedAt = now)
                        else -> b
                    }
                    mutable[idx] = updatedText

                    val newId = UUID.randomUUID().toString()
                    val place = placeForNewBlockBelow(mutable, idx)
                    val newBlock = when (type) {
                        "divider_solid" -> SolidDividerBlock(id = newId, indentationLevel = place.indentationLevel, updatedAt = now)
                        "divider_dots" -> ThreeDotDividerBlock(id = newId, indentationLevel = place.indentationLevel, updatedAt = now)
                        "voice" -> VoiceBlock(id = newId, indentationLevel = place.indentationLevel, updatedAt = now)
                        else -> b
                    }
                    mutable.add(place.index, newBlock.withPin(b.isPinned, now))
                } else {
                    val inheritedAlignment = b.textAlignmentOrNull() ?: TextAlignment.LEFT
                    val inheritedSpans = shiftSpansForEdit(b.inlineSpansOrEmpty(), rawText, cleanedText)
                    val newBlock = blockOfType(type, b, cleanedText, inheritedSpans, now)

                    mutable[idx] = newBlock.withPin(b.isPinned, now)

                    if (type == "toggle" || type == "callout") {
                        val nextBlock = mutable.getOrNull(idx + 1)
                        if (nextBlock == null || nextBlock.indentationLevel <= b.indentationLevel) {
                            mutable.add(idx + 1, TextBlock(UUID.randomUUID().toString(), "", b.indentationLevel + 1, inheritedAlignment, updatedAt = now))
                        }
                    }
                }
            }
        }
        scheduleAutosave()
    }

    /** Puts each given block, with everything inside it, into its own new Callout 2 box. */
    private fun wrapBlocksInCalloutBoxes(blockIds: Set<String>) {
        val now = System.currentTimeMillis()
        modifyBlocks { list -> list.withBlocksWrappedInCalloutBoxes(blockIds, { UUID.randomUUID().toString() }, now) }
        scheduleAutosave()
    }

    /** Adds an empty first line inside an empty Callout 2 box and puts the cursor on it. */
    fun startTypingInCalloutBox(boxId: String) {
        val newLineId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            spliceAtBlock(list, boxId) { mutable, boxIndex ->
                val box = mutable[boxIndex]
                val firstLine = TextBlock(id = newLineId, indentationLevel = box.indentationLevel + 1, isPinned = box.isPinned, updatedAt = now)
                mutable.add(boxIndex + 1, firstLine)
            }
        }
        _focusRequest.value = FocusRequest(id = newLineId)
        scheduleAutosave()
    }

    private fun blockOfType(type: String, b: NoteBlock, text: String, spans: List<InlineSpan>, now: Long): NoteBlock {
        val id = b.id
        val inheritedAlignment = b.textAlignmentOrNull() ?: TextAlignment.LEFT
        return when (type) {
            "text" -> TextBlock(id, text, b.indentationLevel, inheritedAlignment, spans, updatedAt = now)
            "h1" -> HeadingBlock(id, text, 1, b.indentationLevel, inheritedAlignment, spans, updatedAt = now)
            "h2" -> HeadingBlock(id, text, 2, b.indentationLevel, inheritedAlignment, spans, updatedAt = now)
            "h3" -> HeadingBlock(id, text, 3, b.indentationLevel, inheritedAlignment, spans, updatedAt = now)
            "h4" -> HeadingBlock(id, text, 4, b.indentationLevel, inheritedAlignment, spans, updatedAt = now)
            "checkbox" -> CheckboxBlock(id, text, false, b.indentationLevel, inheritedAlignment, spans, updatedAt = now)
            "quote" -> QuoteBlock(id, text, b.indentationLevel, inheritedAlignment, spans, updatedAt = now)
            "bullet" -> BulletedListBlock(id, text, b.indentationLevel, inheritedAlignment, spans, updatedAt = now)
            "number" -> NumberedListBlock(id, text, 1, b.indentationLevel, inheritedAlignment, spans, updatedAt = now)
            "toggle" -> ToggleBlock(id, text, true, b.indentationLevel, inheritedAlignment, spans, updatedAt = now)
            "callout" -> CalloutBlock(id, text, indentationLevel = b.indentationLevel, textAlignment = inheritedAlignment, inlineSpans = spans, updatedAt = now)
            "code" -> CodeBlock(id, text, indentationLevel = b.indentationLevel, textAlignment = inheritedAlignment, updatedAt = now)
            "voice" -> VoiceBlock(id, indentationLevel = b.indentationLevel, updatedAt = now)
            "divider_solid" -> SolidDividerBlock(id = id, indentationLevel = b.indentationLevel, updatedAt = now)
            "divider_dots" -> ThreeDotDividerBlock(id = id, indentationLevel = b.indentationLevel, updatedAt = now)
            else -> b
        }.withBlockColorsOf(b, now)
    }

    fun applyMarkdownShortcut(blockId: String, literalText: String, shortcut: MarkdownShortcut): Boolean {
        if (isVirtualOccurrence(blockId)) return false
        val block = _blocks.value.firstOrNull { it.id == blockId && !it.isDeleted } ?: return false
        val isSupported = when (shortcut) {
            is MarkdownShortcut.TurnInto, MarkdownShortcut.Divider -> block is TextBlock
            is MarkdownShortcut.InlineFormat -> block !is CodeBlock && block.editableTextOrNull() != null
        }
        if (!isSupported) return false

        updateBlockText(blockId, literalText)
        sealHistoryCoalescing()
        val now = System.currentTimeMillis()
        when (shortcut) {
            is MarkdownShortcut.TurnInto -> modifyBlocks { list ->
                mapBlockById(list, blockId) { b ->
                    val spans = shiftSpansForEdit(b.inlineSpansOrEmpty(), literalText, shortcut.convertedText)
                    blockOfType(shortcut.blockType, b, shortcut.convertedText, spans, now).withPin(b.isPinned, now)
                }
            }
            MarkdownShortcut.Divider -> {
                val newTextBlockId = UUID.randomUUID().toString()
                modifyBlocks { list ->
                    spliceAtBlock(list, blockId) { mutable, idx ->
                        val b = mutable[idx]
                        mutable[idx] = SolidDividerBlock(id = blockId, indentationLevel = b.indentationLevel, updatedAt = now).withPin(b.isPinned, now)
                        val place = placeForNewBlockBelow(mutable, idx)
                        mutable.add(place.index, TextBlock(newTextBlockId, "", place.indentationLevel, updatedAt = now).withPin(b.isPinned, now))
                    }
                }
                _focusRequest.value = FocusRequest(id = newTextBlockId)
            }
            is MarkdownShortcut.InlineFormat -> modifyBlocks { list ->
                mapBlockById(list, blockId) { b -> withInlineMarkdownShortcutApplied(b, literalText, shortcut, now) }
            }
        }
        sealHistoryCoalescing()
        scheduleAutosave()
        return true
    }

    private fun withInlineMarkdownShortcutApplied(
        b: NoteBlock,
        literalText: String,
        shortcut: MarkdownShortcut.InlineFormat,
        now: Long
    ): NoteBlock {
        val markerLength = (literalText.length - shortcut.convertedText.length) / 2
        val closingMarkerStart = shortcut.formattedEnd + markerLength
        val textWithoutClosingMarker = literalText.removeRange(closingMarkerStart, closingMarkerStart + markerLength)
        val spansWithoutClosingMarker = shiftSpansForEdit(b.inlineSpansOrEmpty(), literalText, textWithoutClosingMarker)
        val spansWithoutMarkers = shiftSpansForEdit(spansWithoutClosingMarker, textWithoutClosingMarker, shortcut.convertedText)
        val textLength = shortcut.convertedText.length
        val spanBased = withWholeBlockFormatMovedIntoSpans(
            withText(b, shortcut.convertedText, now, spansWithoutMarkers),
            shortcut.format,
            textLength,
            now
        )
        val formattedSpans = setInlineSpanFormat(
            spans = spanBased.inlineSpansOrEmpty(),
            textLength = textLength,
            start = shortcut.formattedStart,
            end = shortcut.formattedEnd,
            format = shortcut.format,
            isOn = true
        )
        return spanBased.withInlineSpans(formattedSpans, now)
    }

    /** Changes every selected text block to the chosen type, a selected Callout 2's top row included; Callout 2 puts each selected block inside its own new box. */
    fun changeBlockTypeForSelectedBlocks(type: String) {
        val ids = _selectedBlockIds.value
        if (ids.isEmpty()) return
        if (type == "callout_box") {
            wrapBlocksInCalloutBoxes(ids)
            return
        }
        val idsToChange = selectedIdsWithCalloutBoxesAsTheirTopRow()
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            list.map { b ->
                val alignment = b.textAlignmentOrNull()
                if (b.id !in idsToChange || alignment == null) return@map b
                val text = getBlockText(b)
                val spans = b.inlineSpansOrEmpty()
                val newBlock = when (type) {
                    "text" -> TextBlock(b.id, text, b.indentationLevel, alignment, spans, updatedAt = now)
                    "h1" -> HeadingBlock(b.id, text, 1, b.indentationLevel, alignment, spans, updatedAt = now)
                    "h2" -> HeadingBlock(b.id, text, 2, b.indentationLevel, alignment, spans, updatedAt = now)
                    "h3" -> HeadingBlock(b.id, text, 3, b.indentationLevel, alignment, spans, updatedAt = now)
                    "h4" -> HeadingBlock(b.id, text, 4, b.indentationLevel, alignment, spans, updatedAt = now)
                    "checkbox" -> CheckboxBlock(b.id, text, false, b.indentationLevel, alignment, spans, updatedAt = now)
                    "quote" -> QuoteBlock(b.id, text, b.indentationLevel, alignment, spans, updatedAt = now)
                    "bullet" -> BulletedListBlock(b.id, text, b.indentationLevel, alignment, spans, updatedAt = now)
                    "number" -> NumberedListBlock(b.id, text, 1, b.indentationLevel, alignment, spans, updatedAt = now)
                    "toggle" -> ToggleBlock(b.id, text, true, b.indentationLevel, alignment, spans, updatedAt = now)
                    "callout" -> CalloutBlock(b.id, text, indentationLevel = b.indentationLevel, textAlignment = alignment, inlineSpans = spans, updatedAt = now)
                    "code" -> CodeBlock(b.id, text, indentationLevel = b.indentationLevel, textAlignment = alignment, updatedAt = now)
                    else -> b
                }
                newBlock.withPin(b.isPinned, now).withBlockColorsOf(b, now)
            }
        }
        scheduleAutosave()
    }

    // The single authoritative slash strip. Runs synchronously against _blocks.value rather than a
    // composition snapshot, and uses the text itself rather than slashQuery - which desyncs the moment
    // isSlashKilled forces it to "" while the block text keeps its "/whatever".
    fun clearActiveSlashQuery() = replaceActiveSlashQuery("")

    fun replaceActiveSlashQuery(replacement: String) {
        val id = currentlyFocusedBlockId ?: return
        val block = _blocks.value.firstOrNull { it.id == id } ?: return
        val raw = getBlockText(block)
        val slashIndex = raw.lastIndexOf('/')
        if (slashIndex == -1) return
        if (raw.substring(slashIndex).contains(" ")) return
        updateBlockText(id, raw.substring(0, slashIndex) + replacement)
    }

    private fun getBlockText(b: NoteBlock) = when (b) {
        is TextBlock -> b.text
        is HeadingBlock -> b.text
        is CheckboxBlock -> b.text
        is BulletedListBlock -> b.text
        is NumberedListBlock -> b.text
        is ToggleBlock -> b.text
        is CalloutBlock -> b.text
        is CodeBlock -> b.code
        is QuoteBlock -> b.text
        else -> ""
    }

    fun handleShiftEnter(id: String, textBefore: String, textAfter: String) {
        val block = _blocks.value.firstOrNull { it.id == id && !it.isDeleted } ?: return
        if (block is CodeBlock) {
            leaveCodeBlock(block)
        } else {
            handleEnter(id, textBefore, textAfter, removesStyleOfEmptyLine = false)
        }
    }

    private fun leaveCodeBlock(codeBlock: CodeBlock) {
        val shownBlocks = visibleBlocks.value
        val blockBelow = shownBlocks.getOrNull(shownBlocks.indexOfFirst { it.id == codeBlock.id } + 1)
        val emptyLineBelow = (blockBelow as? TextBlock)?.takeIf { it.text.isEmpty() && it.indentationLevel >= codeBlock.indentationLevel }
        if (emptyLineBelow != null) {
            _focusRequest.value = FocusRequest(id = emptyLineBelow.id)
            return
        }
        val newId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            spliceAtBlock(list, codeBlock.id) { mutable, idx ->
                val place = placeForNewBlockBelow(mutable, idx)
                mutable.add(place.index, TextBlock(id = newId, text = "", indentationLevel = place.indentationLevel, isPinned = codeBlock.isPinned, updatedAt = now))
            }
        }
        _focusRequest.value = FocusRequest(id = newId)
        scheduleAutosave()
    }

    fun handleEnter(id: String, textBefore: String, textAfter: String, removesStyleOfEmptyLine: Boolean = true) {
        val block = _blocks.value.firstOrNull { it.id == id && !it.isDeleted }
        val isEmptyListOrQuote = (block is BulletedListBlock || block is NumberedListBlock || block is CheckboxBlock || block is QuoteBlock) &&
            block?.editableTextOrNull().isNullOrEmpty() &&
            textBefore.isEmpty() &&
            textAfter.isEmpty()
        if (removesStyleOfEmptyLine && isEmptyListOrQuote && !touchesRecurringTask(listOf(id))) {
            val now = System.currentTimeMillis()
            modifyBlocks { list ->
                val lowestLevel = list.lowestIndentationLevelFor(id)
                mapBlockById(list, id) { b ->
                    if (b.indentationLevel > lowestLevel) {
                        withIndentation(b, b.indentationLevel - 1, now)
                    } else {
                        blockOfType("text", b, "", emptyList(), now).withPin(b.isPinned, now)
                    }
                }
            }
            _focusRequest.value = FocusRequest(id = id)
            scheduleAutosave()
            return
        }

        if (isVirtualOccurrence(id)) {
            val firstUnpinned = _blocks.value.firstOrNull { !it.isDeleted && !it.isPinned }
            if (firstUnpinned is TextBlock && firstUnpinned.text.isEmpty()) {
                _focusRequest.value = FocusRequest(id = firstUnpinned.id, placeCursorAtEnd = true)
                return
            }
            val newId = UUID.randomUUID().toString()
            modifyBlocks { list ->
                list.toMutableList().apply {
                    add(0, TextBlock(id = newId, text = "", indentationLevel = 0, updatedAt = System.currentTimeMillis()))
                }
            }
            _focusRequest.value = FocusRequest(id = newId, placeCursorAtEnd = true)
            scheduleAutosave()
            return
        }
        val currentText = block?.editableTextOrNull()
        if (block != null && !currentText.isNullOrEmpty() && textBefore.isEmpty() && textAfter == currentText) {
            insertEmptyLineAbove(block)
            return
        }

        var blockToFocusId = ""
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            val (splitBlocks, newBlockId) = blocksWithBlockSplit(list, id, textBefore, textAfter, now)
            blockToFocusId = newBlockId.orEmpty()
            splitBlocks
        }

        if (blockToFocusId.isNotEmpty()) {
            _focusRequest.value = FocusRequest(id = blockToFocusId)
            scheduleAutosave()
        }
    }

    private fun insertEmptyLineAbove(block: NoteBlock) {
        val now = System.currentTimeMillis()
        val newId = UUID.randomUUID().toString()
        val alignment = block.textAlignmentOrNull() ?: TextAlignment.LEFT
        val emptyLine = when (block) {
            is BulletedListBlock -> BulletedListBlock(newId, "", block.indentationLevel, alignment, isPinned = block.isPinned, updatedAt = now)
            is NumberedListBlock -> NumberedListBlock(newId, "", block.number, block.indentationLevel, alignment, isPinned = block.isPinned, updatedAt = now)
            is CheckboxBlock -> CheckboxBlock(newId, "", false, block.indentationLevel, alignment, isPinned = block.isPinned, updatedAt = now)
            else -> TextBlock(newId, "", block.indentationLevel, alignment, isPinned = block.isPinned, updatedAt = now)
        }
        modifyBlocks { list ->
            spliceAtBlock(list, block.id) { mutable, idx -> mutable.add(idx, emptyLine) }
        }
        scheduleAutosave()
    }

    /** Splits a line at the cursor on Enter and returns the blocks with the new line placed below it, plus the new line's id. */
    private fun blocksWithBlockSplit(
        blocks: List<NoteBlock>,
        id: String,
        textBefore: String,
        textAfter: String,
        now: Long
    ): Pair<List<NoteBlock>, String?> {
        var newBlockId: String? = null
        val splitBlocks = spliceAtBlock(blocks, id) { mutable, blockIndex ->
            val currentBlock = mutable[blockIndex]
            val newId = UUID.randomUUID().toString()
            newBlockId = newId
            val placeBelow = placeForNewBlockBelow(mutable, blockIndex)
            val insertIndex = placeBelow.index
            val newLevel = placeBelow.indentationLevel

            val currentText = getBlockText(currentBlock)
            val selectedTextWasRemoved = currentText.length >= textBefore.length + textAfter.length &&
                currentText.startsWith(textBefore) &&
                currentText.endsWith(textAfter)
            val afterStart = if (selectedTextWasRemoved) currentText.length - textAfter.length else textBefore.length
            val spansBefore = spansMovedFrom(currentBlock.inlineSpansOrEmpty(), 0, textBefore.length, newStart = 0)
            val spansAfter = spansMovedFrom(currentBlock.inlineSpansOrEmpty(), afterStart, currentText.length, newStart = 0)
            val updatedCurrent = withText(currentBlock, textBefore, now, spansBefore)

            val inheritedAlignment = currentBlock.textAlignmentOrNull() ?: TextAlignment.LEFT
            val newBlock = when (currentBlock) {
                is CheckboxBlock -> CheckboxBlock(newId, textAfter, false, newLevel, inheritedAlignment, spansAfter, isPinned = currentBlock.isPinned, updatedAt = now)
                is BulletedListBlock -> BulletedListBlock(newId, textAfter, newLevel, inheritedAlignment, spansAfter, isPinned = currentBlock.isPinned, updatedAt = now)
                is NumberedListBlock -> NumberedListBlock(newId, textAfter, currentBlock.number + 1, newLevel, inheritedAlignment, spansAfter, isPinned = currentBlock.isPinned, updatedAt = now)
                is HeadingBlock -> TextBlock(newId, textAfter, newLevel, inheritedAlignment, spansAfter, isPinned = currentBlock.isPinned, updatedAt = now)
                is QuoteBlock -> QuoteBlock(newId, textAfter, newLevel, inheritedAlignment, spansAfter, isPinned = currentBlock.isPinned, updatedAt = now)
                is ToggleBlock -> {
                    if (currentBlock.isExpanded) {
                        TextBlock(newId, textAfter, currentBlock.indentationLevel + 1, inheritedAlignment, spansAfter, isPinned = currentBlock.isPinned, updatedAt = now)
                    } else {
                        ToggleBlock(newId, textAfter, false, currentBlock.indentationLevel, inheritedAlignment, spansAfter, isPinned = currentBlock.isPinned, updatedAt = now)
                    }
                }
                is CalloutBlock -> {
                    if (currentBlock.showsBody) {
                        TextBlock(newId, textAfter, currentBlock.indentationLevel + 1, inheritedAlignment, spansAfter, isPinned = currentBlock.isPinned, updatedAt = now)
                    } else {
                        TextBlock(newId, textAfter, currentBlock.indentationLevel, inheritedAlignment, spansAfter, isPinned = currentBlock.isPinned, updatedAt = now)
                    }
                }
                else -> TextBlock(newId, textAfter, newLevel, inheritedAlignment, spansAfter, isPinned = currentBlock.isPinned, updatedAt = now)
            }

            mutable[blockIndex] = updatedCurrent
            mutable.add(insertIndex, newBlock)
        }
        return splitBlocks to newBlockId
    }

    /** Handles Backspace on an empty line: outdents it, turns it into text, or deletes it and moves the cursor. */
    fun handleBackspaceOnEmpty(id: String): TextCaret? {
        val currentBlocks = _blocks.value
        val idx = currentBlocks.indexOfFirst { it.id == id }
        if (idx == -1) return null

        val cur = currentBlocks[idx]
        val now = System.currentTimeMillis()

        // An empty recurring to-do asks which occurrences to delete instead of turning into text.
        if (cur is CheckboxBlock && (isVirtualOccurrence(id) || cur.recurrenceRule != null)) {
            val occurrenceDate = occurrenceDateFor(cur, id)
            if (occurrenceDate != null) {
                requestRecurringDeletion(listOf(RecurringDeletionTarget(id, occurrenceDate)))
                return null
            }
        }

        if (cur !is TextBlock) {
            val hiddenChildIds = hiddenChildrenOf(id).map { it.id }
            if (touchesRecurringTask(hiddenChildIds)) return null
            val inheritedAlignment = cur.textAlignmentOrNull() ?: TextAlignment.LEFT
            modifyBlocks { list ->
                val withTextBlock = spliceAtBlock(list, id) { mutable, i ->
                    mutable[i] = TextBlock(cur.id, "", cur.indentationLevel, inheritedAlignment, isPinned = cur.isPinned, updatedAt = now)
                }
                withTextBlock.map { block -> if (block.id in hiddenChildIds) block.markDeleted() else block }
            }
            announceDeletedBlocks(hiddenChildIds)
            scheduleAutosave()
            return null
        }

        val calloutBoxAround = currentBlocks.calloutBoxRightAbove(id)
        if (calloutBoxAround != null) {
            val boxIndex = currentBlocks.indexOfFirst { it.id == calloutBoxAround.id }
            val isOnlyLineInBox = currentBlocks.liveDescendantIndicesOf(boxIndex).size == 1
            if (isOnlyLineInBox) return deleteCalloutBoxWithItsOnlyLine(calloutBoxAround.id, id)
            deleteEmptyTopRowOfCalloutBox(id)
            return null
        }

        if (cur.indentationLevel > currentBlocks.lowestIndentationLevelFor(id)) {
            modifyBlocks { list ->
                mapBlockById(list, id) { b -> withIndentation(b, b.indentationLevel - 1, now) }
            }
            scheduleAutosave()
            return null
        }

        val shownBlocks = visibleBlocks.value
        val shownIndex = shownBlocks.indexOfFirst { it.id == id }
        if (shownIndex == -1 || shownBlocks.size <= 1) return null

        val prevBlock = shownBlocks.getOrNull(shownIndex - 1)
        val nextBlock = shownBlocks.getOrNull(shownIndex + 1)

        if (prevBlock != null) {
            val previousBlockText = prevBlock.editableTextOrNull()

            if (previousBlockText == null) {
                modifyBlocks { list ->
                    deleteBlockEverywhereById(list, prevBlock.id)
                }
                announceDeletedBlocks(listOf(prevBlock.id))
                scheduleAutosave()
            } else {
                deleteAfterFocusMoves(FocusRequest(id = prevBlock.id, placeCursorAtEnd = true), listOf(id))
                return TextCaret(BlockTextPosition(prevBlock.id, previousBlockText.length), previousBlockText)
            }
        } else if (nextBlock != null) {
            deleteAfterFocusMoves(FocusRequest(id = nextBlock.id, placeCursorAtEnd = false), listOf(id))
        }
        return null
    }

    /** Deletes an empty Callout 2 together with its only line, moving the cursor to the line above or below the box. */
    private fun deleteCalloutBoxWithItsOnlyLine(boxId: String, lineId: String): TextCaret? {
        val shownBlocks = visibleBlocks.value
        val blockAbove = shownBlocks.getOrNull(shownBlocks.indexOfFirst { it.id == boxId } - 1)
        val blockBelow = shownBlocks.getOrNull(shownBlocks.indexOfFirst { it.id == lineId } + 1)
        val textAbove = blockAbove?.editableTextOrNull()
        if (blockAbove != null && textAbove != null) {
            deleteAfterFocusMoves(FocusRequest(id = blockAbove.id, placeCursorAtEnd = true), listOf(boxId, lineId))
            return TextCaret(BlockTextPosition(blockAbove.id, textAbove.length), textAbove)
        }
        val focusOnBlockBelow = if (blockBelow != null) FocusRequest(id = blockBelow.id, placeCursorAtEnd = false) else null
        deleteAfterFocusMoves(focusOnBlockBelow, listOf(boxId, lineId))
        return null
    }

    /** Deletes the empty first line of a Callout 2 so the line below moves up beside the icon. */
    private fun deleteEmptyTopRowOfCalloutBox(lineId: String) {
        val shownBlocks = visibleBlocks.value
        val lineBelow = shownBlocks.getOrNull(shownBlocks.indexOfFirst { it.id == lineId } + 1) ?: return
        deleteAfterFocusMoves(FocusRequest(id = lineBelow.id, placeCursorAtEnd = false), listOf(lineId))
    }

    /** Moves the cursor first, then deletes the blocks a moment later so the deleted line is no longer focused. */
    private fun deleteAfterFocusMoves(focusRequest: FocusRequest?, idsToDelete: List<String>) {
        if (focusRequest != null) _focusRequest.value = focusRequest
        // Waits for the focus to move before deleting the blocks.
        viewModelScope.launch {
            delay(DeleteAfterFocusMovesDelay)
            modifyBlocks { list ->
                idsToDelete.fold(list) { blocks, idToDelete -> deleteBlockEverywhereById(blocks, idToDelete) }
            }
            scheduleAutosave()
        }
    }

    /** Handles Backspace at the start of a line: turns it into text, outdents it, or joins it to the line above. */
    fun handleBackspaceAtStartOfText(id: String): TextCaret? {
        if (touchesRecurringTask(listOf(id))) return null
        val block = _blocks.value.firstOrNull { it.id == id && !it.isDeleted } ?: return null
        val text = block.editableTextOrNull() ?: return null
        val caretAtStart = TextCaret(BlockTextPosition(id, 0), text)
        val now = System.currentTimeMillis()

        if (turnsIntoTextBeforeMerging(block)) {
            modifyBlocks { list ->
                mapBlockById(list, id) { b -> blockOfType("text", b, text, b.inlineSpansOrEmpty(), now).withPin(b.isPinned, now) }
            }
            scheduleAutosave()
            return caretAtStart
        }

        val calloutBoxAround = _blocks.value.calloutBoxRightAbove(id)
        val isIndented = block.indentationLevel > _blocks.value.lowestIndentationLevelFor(id)
        if (calloutBoxAround == null && isIndented) {
            modifyBlocks { list ->
                mapBlockById(list, id) { b -> withIndentation(b, b.indentationLevel - 1, now) }
            }
            scheduleAutosave()
            return caretAtStart
        }

        val idToLookAbove = calloutBoxAround?.id ?: id
        val shownBlocks = visibleBlocks.value
        val blockAbove = shownBlocks.getOrNull(shownBlocks.indexOfFirst { it.id == idToLookAbove } - 1) ?: return null
        if (touchesRecurringTask(listOf(blockAbove.id))) return null
        if (blockAbove.editableTextOrNull().isNullOrEmpty()) {
            modifyBlocks { list -> deleteBlockEverywhereById(list, blockAbove.id) }
            announceDeletedBlocks(listOf(blockAbove.id))
            scheduleAutosave()
            return caretAtStart
        }

        return pullBlockAboveIntoThisOne(block, blockAbove)
    }

    private fun pullBlockAboveIntoThisOne(block: NoteBlock, shownBlockAbove: NoteBlock): TextCaret? {
        val blockAbove = _blocks.value.firstOrNull { it.id == shownBlockAbove.id && !it.isDeleted } ?: return null
        val text = block.editableTextOrNull() ?: return null
        val textAbove = blockAbove.editableTextOrNull() ?: return null
        val joinedText = textAbove + text
        val joinedSpans = blockAbove.inlineSpansOrEmpty() +
            spansMovedFrom(block.inlineSpansOrEmpty(), 0, text.length, newStart = textAbove.length)
        val now = System.currentTimeMillis()
        val mergedBlock = blockAbove.withEditableText(joinedText, joinedSpans, now).withId(block.id)
        modifyBlocks { list ->
            list.filterNot { it.id == block.id }.flatMap { b ->
                if (b.id == blockAbove.id) listOf(mergedBlock, b.markDeleted()) else listOf(b)
            }
        }
        scheduleAutosave()
        return TextCaret(BlockTextPosition(block.id, textAbove.length), joinedText)
    }

    fun backspaceLeavesTopOfNote(id: String): Boolean {
        val firstBlock = visibleBlocks.value.firstOrNull() ?: return false
        val isIndented = firstBlock.indentationLevel > _blocks.value.lowestIndentationLevelFor(id)
        if (firstBlock.id != id || isIndented || touchesRecurringTask(listOf(id))) return false
        val isEmpty = firstBlock.editableTextOrNull().isNullOrEmpty()
        return if (isEmpty) firstBlock is TextBlock else !turnsIntoTextBeforeMerging(firstBlock)
    }

    /** Handles Delete at the end of a line: joins the line below onto it, or deletes the line or block below. */
    fun handleDeleteAtEndOfText(id: String): TextCaret? {
        val shownBlocks = visibleBlocks.value
        val index = shownBlocks.indexOfFirst { it.id == id }
        val block = shownBlocks.getOrNull(index) ?: return null
        val text = block.editableTextOrNull() ?: return null
        val nextShownBlock = shownBlocks.getOrNull(index + 1) ?: return null
        val blockBelow = topRowBlockOfCalloutBoxOrItself(nextShownBlock)
        if (touchesRecurringTask(listOf(id, blockBelow.id))) return null
        val textBelow = blockBelow.editableTextOrNull()

        if (textBelow == null) {
            modifyBlocks { list -> deleteBlockEverywhereById(list, blockBelow.id) }
            announceDeletedBlocks(listOf(blockBelow.id))
            scheduleAutosave()
            return TextCaret(BlockTextPosition(id, text.length), text)
        }

        if (text.isEmpty()) {
            if (hiddenChildrenOf(id).isNotEmpty()) return null
            modifyBlocks { list -> deleteBlockEverywhereById(list, id) }
            scheduleAutosave()
            return TextCaret(BlockTextPosition(blockBelow.id, 0), textBelow)
        }

        val joinPoint = CrossBlockTextRange(BlockTextPosition(id, text.length), BlockTextPosition(blockBelow.id, 0))
        return replaceTextAcrossBlocks(joinPoint, listOf(id, blockBelow.id), "")
    }

    /** Gives the block beside a Callout 2's icon when given a box that holds blocks, so Delete joins that line and keeps the box. */
    private fun topRowBlockOfCalloutBoxOrItself(block: NoteBlock): NoteBlock {
        val blocks = _blocks.value
        val topRowBlockId = blocks.topRowBlockIdOfCalloutBox(block.id) ?: return block
        return blocks.firstOrNull { it.id == topRowBlockId } ?: block
    }

    private fun turnsIntoTextBeforeMerging(block: NoteBlock): Boolean =
        block is BulletedListBlock ||
            block is NumberedListBlock ||
            block is CalloutBlock ||
            block is QuoteBlock ||
            block is ToggleBlock ||
            block is CheckboxBlock ||
            block is CodeBlock

    private fun deleteBlockEverywhereById(list: List<NoteBlock>, id: String): List<NoteBlock> {
        val spliced = spliceAtBlock(list, id) { mutable, i -> mutable[i] = mutable[i].markDeleted() }
        return mapBlockById(spliced, id) { it.markDeleted() }
    }

    private fun announceDeletedBlocks(blockIds: Collection<String>) {
        val idsToCheck = blockIds.toSet()
        val deletedBlocks = _blocks.value.filter { it.id in idsToCheck && it.isDeleted }
        val messagesOfDeletedBlocks = deletedBlocks.mapNotNull { messageShownWhenDeleted(it) }
        if (messagesOfDeletedBlocks.isEmpty()) return
        val deletedCount = deletedBlocks.size
        viewModelScope.launch {
            val message = if (deletedCount == 1) {
                getString(messagesOfDeletedBlocks.single())
            } else {
                getPluralString(Res.plurals.editor_deleted_blocks, deletedCount, deletedCount)
            }
            showNativeToast(message)
        }
    }

    /** Returns the message for deleting this block, or null for blocks deleted without one. */
    private fun messageShownWhenDeleted(block: NoteBlock): StringResource? = when (block) {
        is ImageBlock -> Res.string.editor_deleted_image
        is DocumentBlock -> Res.string.editor_deleted_document
        is VoiceBlock -> Res.string.editor_deleted_voice_note
        is BookmarkBlock -> Res.string.editor_deleted_bookmark
        is TableBlock -> Res.string.editor_deleted_table
        is DatabaseBlock -> Res.string.editor_deleted_database
        is MovieBlock -> Res.string.editor_deleted_movie
        is WatchlistBlock -> Res.string.editor_deleted_watchlist
        is BookBlock -> Res.string.editor_deleted_book
        is ReadingListBlock -> Res.string.editor_deleted_reading_list
        is CredentialsBlock -> Res.string.editor_deleted_credentials
        else -> null
    }

    fun addBlankBlockBelowFocused() {
        val targetId = currentlyFocusedBlockId ?: _blocks.value.lastOrNull()?.id
        val newId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            val idx = if (targetId == null) -1 else list.indexOfFirst { it.id == targetId }
            val indent = if (idx != -1) list[idx].indentationLevel else 0
            val isPinnedContext = if (idx != -1) list[idx].isPinned else false
            val alignmentContext = if (idx != -1) list[idx].textAlignmentOrNull() ?: TextAlignment.LEFT else TextAlignment.LEFT
            val new = TextBlock(id = newId, text = "", indentationLevel = indent, textAlignment = alignmentContext, isPinned = isPinnedContext, updatedAt = now)
            list.toMutableList().apply {
                if (idx != -1) add(idx + 1, new) else add(new)
            }
        }
        _focusRequest.value = FocusRequest(id = newId)
        scheduleAutosave()
    }

    fun setFocusedBlock(id: String) {
        if (id != currentlyFocusedBlockId) sealHistoryCoalescing()
        currentlyFocusedBlockId = id
    }

    fun clearFocusRequest() { _focusRequest.value = null }
    /** Selects or unselects a block; a Callout 2's top row stands for the whole box. */
    fun toggleSelection(id: String) {
        val selectionId = _blocks.value.selectionIdOfBlock(id)
        if (isHighlightedOnlyBecauseItsParentIsSelected(selectionId)) return
        _selectedBlockIds.update { if (it.contains(selectionId)) it - selectionId else it + selectionId }
    }

    /** Gives the selected ids with each selected Callout 2 swapped for the block on its top row, which text actions change. */
    private fun selectedIdsWithCalloutBoxesAsTheirTopRow(): Set<String> {
        val blocks = _blocks.value
        return _selectedBlockIds.value.mapTo(HashSet()) { id -> blocks.topRowBlockIdOfCalloutBox(id) ?: id }
    }

    /** Sets or removes a Callout 2's icon. */
    fun setCalloutBoxIcon(boxId: String, icon: String?) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, boxId) { block -> if (block is CalloutBoxBlock) block.copy(icon = icon, updatedAt = now) else block }
        }
        scheduleAutosave()
    }

    private fun isHighlightedOnlyBecauseItsParentIsSelected(blockId: String): Boolean {
        val selectedIds = _selectedBlockIds.value
        return blockId !in selectedIds && blockId in _blocks.value.idsWithEverythingInside(selectedIds)
    }
    fun clearSelection() { _selectedBlockIds.value = emptySet() }
    fun selectBlocks(ids: Set<String>) { _selectedBlockIds.value = ids }
    fun selectAllBlocks() { _selectedBlockIds.value = blocksShownInEditor(_blocks.value).map { it.id }.toSet() }

    private fun selectedBlocksWithEverythingInside(): List<NoteBlock> {
        val allBlocks = _blocks.value
        val idsWithInsides = allBlocks.idsWithEverythingInside(_selectedBlockIds.value)
        return allBlocks.filter { it.id in idsWithInsides }
    }

    fun selectedBlocksToCopy(): List<NoteBlock> = _blocks.value.copiedWithWholeColumnRowsKept(selectedBlocksWithEverythingInside())

    fun deleteSelectedBlocksWithEverythingInside() {
        _selectedBlockIds.value = selectedBlocksWithEverythingInside().map { it.id }.toSet()
        deleteSelectedBlocks()
    }

    fun deleteSelectedBlocks() {
        val toDelete = _selectedBlockIds.value
        val currentBlocks = _blocks.value

        val recurringTargets = mutableListOf<RecurringDeletionTarget>()
        val plainIds = mutableSetOf<String>()
        for (id in toDelete) {
            val block = currentBlocks.firstOrNull { it.id == id }
            val occurrenceDate = (block as? CheckboxBlock)
                ?.takeIf { isVirtualOccurrence(id) || it.recurrenceRule != null }
                ?.let { occurrenceDateFor(it, id) }
            if (occurrenceDate != null) {
                recurringTargets.add(RecurringDeletionTarget(id, occurrenceDate))
            } else {
                plainIds.add(id)
            }
        }

        if (recurringTargets.isNotEmpty()) {
            requestRecurringDeletion(recurringTargets, plainIds)
            return
        }

        performPlainDeletion(plainIds)
        clearSelection()
    }

    private fun performPlainDeletion(toDelete: Set<String>) {
        if (toDelete.isEmpty()) return
        val now = System.currentTimeMillis()

        modifyBlocks { list ->
            val afterDelete = list.map { b -> if (b.id in toDelete) b.markDeleted() else b }
            val hasVisible = afterDelete.any { !it.isDeleted }
            if (!hasVisible) {
                afterDelete + listOf(TextBlock(id = UUID.randomUUID().toString(), text = "", updatedAt = now))
            } else {
                afterDelete
            }
        }
        announceDeletedBlocks(toDelete)

        scheduleAutosave()
    }

    fun replaceTextAcrossBlocks(range: CrossBlockTextRange, visibleBlockIdsInRange: List<String>, replacement: String): TextCaret? {
        val blockIdsInRange = withHiddenChildrenOfRemovedBlocks(range, visibleBlockIdsInRange)
        if (touchesRecurringTask(blockIdsInRange)) return null

        val newBlockId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        var caret: TextCaret? = null
        modifyBlocks { list ->
            val edit = replaceTextInRange(list, range, blockIdsInRange, replacement, newBlockId, now) ?: return@modifyBlocks list
            caret = edit.caret
            edit.blocks
        }
        if (caret != null) {
            announceDeletedBlocks(blockIdsInRange)
            scheduleAutosave()
        }
        return caret
    }

    fun pasteOverTextAcrossBlocks(range: CrossBlockTextRange, visibleBlockIdsInRange: List<String>, pastedText: String): TextCaret? {
        if (!readsAsMarkdown(pastedText, GlobalEditorState.lastCopiedMarkdown)) {
            return replaceTextAcrossBlocks(range, visibleBlockIdsInRange, pastedText.replace("\r", "").trimEnd('\n'))
        }
        val blockIdsInRange = withHiddenChildrenOfRemovedBlocks(range, visibleBlockIdsInRange)
        if (touchesRecurringTask(blockIdsInRange)) return null
        val firstBlock = _blocks.value.firstOrNull { it.id == range.start.blockId } ?: return null
        val now = System.currentTimeMillis()
        val pastedBlocks = blocksToPaste(pastedText, firstBlock.indentationLevel, now)

        var caret: TextCaret? = null
        modifyBlocks { list ->
            val cleared = replaceTextInRange(list, range, blockIdsInRange, "", UUID.randomUUID().toString(), now)
                ?: return@modifyBlocks list
            val caretOffset = cleared.caret.position.offset
            val pasted = pasteBlocksIntoBlock(
                blocks = cleared.blocks,
                blockId = cleared.caret.position.blockId,
                replacedStart = caretOffset,
                replacedEnd = caretOffset,
                pastedBlocks = pastedBlocks,
                keepsHeadSeparate = startsOnNewLine(pastedText),
                keepsTailSeparate = endsOnNewLine(pastedText),
                newBlockId = { UUID.randomUUID().toString() },
                now = now
            ) ?: cleared
            caret = pasted.caret
            pasted.blocks
        }
        if (caret != null) {
            announceDeletedBlocks(blockIdsInRange)
            scheduleAutosave()
        }
        return caret
    }

    fun splitAtTextAcrossBlocks(range: CrossBlockTextRange, visibleBlockIdsInRange: List<String>): TextCaret? {
        val blockIdsInRange = withHiddenChildrenOfRemovedBlocks(range, visibleBlockIdsInRange)
        if (touchesRecurringTask(blockIdsInRange)) return null
        val now = System.currentTimeMillis()
        var caret: TextCaret? = null
        modifyBlocks { list ->
            val cleared = replaceTextInRange(list, range, blockIdsInRange, "", UUID.randomUUID().toString(), now)
                ?: return@modifyBlocks list
            val caretPosition = cleared.caret.position
            if (cleared.blocks.firstOrNull { it.id == caretPosition.blockId } is CodeBlock) {
                val withLineBreak = replaceTextInRange(list, range, blockIdsInRange, "\n", UUID.randomUUID().toString(), now)
                    ?: return@modifyBlocks list
                caret = withLineBreak.caret
                return@modifyBlocks withLineBreak.blocks
            }
            val caretBlockText = cleared.caret.blockText
            val (splitBlocks, newBlockId) = blocksWithBlockSplit(
                blocks = cleared.blocks,
                id = caretPosition.blockId,
                textBefore = caretBlockText.substring(0, caretPosition.offset),
                textAfter = caretBlockText.substring(caretPosition.offset),
                now = now
            )
            val newBlockText = splitBlocks.firstOrNull { it.id == newBlockId }?.editableTextOrNull()
            caret = if (newBlockId != null && newBlockText != null) {
                TextCaret(BlockTextPosition(newBlockId, 0), newBlockText)
            } else {
                cleared.caret
            }
            splitBlocks
        }
        if (caret != null) {
            announceDeletedBlocks(blockIdsInRange)
            scheduleAutosave()
        }
        return caret
    }

    fun toggleFormatAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>, format: String) {
        val request = parseFormatRequest(format)
        val idsInRange = blockIdsInRange.toSet()
        val now = System.currentTimeMillis()

        fun selectedPartOf(block: NoteBlock): IntRange? {
            if (block.id !in idsInRange || block is CodeBlock || isVirtualOccurrence(block.id)) return null
            val text = block.editableTextOrNull() ?: return null
            val start = if (block.id == range.start.blockId) range.start.offset.coerceIn(0, text.length) else 0
            val end = if (block.id == range.end.blockId) range.end.offset.coerceIn(start, text.length) else text.length
            return if (start < end) start until end else null
        }

        fun spanBasedCopyOf(block: NoteBlock): NoteBlock =
            withWholeBlockFormatMovedIntoSpans(block, request.name, block.editableTextOrNull().orEmpty().length, now)

        val isAlreadyFullyOn = _blocks.value.all { block ->
            val selectedPart = selectedPartOf(block) ?: return@all true
            val flags = spanBasedCopyOf(block).inlineSpansOrEmpty().toFlagsArray(block.editableTextOrNull().orEmpty().length)
            selectedPart.all { index ->
                flags[index].hasFormat(request.name) &&
                    (request.colorName == null || effectiveColorNameOf(flags[index], request.name) == request.colorName)
            }
        }
        val turnsFormatOn = !request.removesColor && (request.name == TextColorFormatName || !isAlreadyFullyOn)

        modifyBlocks { list ->
            list.map { block ->
                val selectedPart = selectedPartOf(block) ?: return@map block
                val spanBased = spanBasedCopyOf(block)
                val newSpans = setInlineSpanFormat(
                    spans = spanBased.inlineSpansOrEmpty(),
                    textLength = block.editableTextOrNull().orEmpty().length,
                    start = selectedPart.first,
                    end = selectedPart.last + 1,
                    format = request.name,
                    isOn = turnsFormatOn,
                    chosenColorName = request.colorName
                )
                spanBased.withInlineSpans(newSpans, now)
            }
        }
        scheduleAutosave()
    }

    private fun setBackgroundColorOfBlocks(blockIds: Set<String>, colorName: String?) {
        if (blockIds.isEmpty()) return
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            list.map { b ->
                if (b.id in blockIds && !isVirtualOccurrence(b.id)) {
                    b.withBlockColorSet(colorName, now, NoteBlock::backgroundColorNameOrNull, NoteBlock::withBackgroundColor)
                } else {
                    b
                }
            }
        }
        scheduleAutosave()
    }

    private fun withHiddenChildrenOfRemovedBlocks(range: CrossBlockTextRange, visibleBlockIdsInRange: List<String>): List<String> {
        val middleBlockIds = visibleBlockIdsInRange.toSet() - range.start.blockId - range.end.blockId
        val endBlockIds = if (selectionRemovesWholeEndBlock(range)) listOf(range.end.blockId) else emptyList()
        return visibleBlockIdsInRange + (middleBlockIds + endBlockIds).flatMap { hiddenChildrenOf(it) }.map { it.id }
    }

    private fun selectionRemovesWholeEndBlock(range: CrossBlockTextRange): Boolean {
        if (range.start.blockId == range.end.blockId) return false
        val startBlock = _blocks.value.firstOrNull { it.id == range.start.blockId } ?: return false
        if (startBlock.editableTextOrNull() == null) return false
        val endBlockText = _blocks.value.firstOrNull { it.id == range.end.blockId }?.editableTextOrNull() ?: return false
        return range.end.offset >= endBlockText.length
    }

    fun blocksToCopy(range: CrossBlockTextRange, visibleBlocksInRange: List<NoteBlock>): List<NoteBlock> {
        val blocksInRange = visibleBlocksInRange.flatMap { block ->
            val isMiddleBlock = block.id != range.start.blockId && block.id != range.end.blockId
            val isWholeEndBlock = block.id == range.end.blockId && selectionRemovesWholeEndBlock(range)
            if (isMiddleBlock || isWholeEndBlock) listOf(block) + hiddenChildrenOf(block.id) else listOf(block)
        }
        return _blocks.value.copiedWithWholeColumnRowsKept(blocksInRange)
    }

    private fun hiddenChildrenOf(blockId: String): List<NoteBlock> {
        val allBlocks = _blocks.value
        val index = allBlocks.indexOfFirst { it.id == blockId }
        val block = allBlocks.getOrNull(index) ?: return emptyList()
        if (!block.hidesItsChildren()) return emptyList()
        return allBlocks.drop(index + 1)
            .filter { !it.isDeleted }
            .takeWhile { it.indentationLevel > block.indentationLevel }
    }

    private fun touchesRecurringTask(blockIds: List<String>): Boolean = blockIds.any { id ->
        isVirtualOccurrence(id) || (_blocks.value.firstOrNull { it.id == id } as? CheckboxBlock)?.recurrenceRule != null
    }

    fun pasteMarkdown(blockId: String, replacedStart: Int, replacedEnd: Int, markdown: String): TextCaret? {
        if (isVirtualOccurrence(blockId)) return null
        val target = _blocks.value.firstOrNull { it.id == blockId } ?: return null
        val now = System.currentTimeMillis()
        val pastedBlocks = blocksToPaste(markdown, target.indentationLevel, now)

        var caret: TextCaret? = null
        modifyBlocks { list ->
            val edit = pasteBlocksIntoBlock(
                blocks = list,
                blockId = blockId,
                replacedStart = replacedStart,
                replacedEnd = replacedEnd,
                pastedBlocks = pastedBlocks,
                keepsHeadSeparate = startsOnNewLine(markdown),
                keepsTailSeparate = endsOnNewLine(markdown),
                newBlockId = { UUID.randomUUID().toString() },
                now = now
            ) ?: return@modifyBlocks list
            caret = edit.caret
            edit.blocks
        }
        if (caret != null) scheduleAutosave()
        return caret
    }

    private fun blocksToPaste(pastedText: String, indentation: Int, now: Long): List<NoteBlock> =
        blocksEmberrCopiedAs(pastedText)?.let { copiedBlocksReadyToPaste(it, indentation, now) }
            ?: blocksFromPastedMarkdown(pastedText, indentation, now)

    private fun blocksFromPastedMarkdown(markdown: String, indentation: Int, now: Long): List<NoteBlock> =
        MarkdownToBlocks.convert(
            markdown = markdown,
            linkResolver = pastedMarkdownLinkResolver,
            now = now,
            newBlockId = { UUID.randomUUID().toString() },
            baseIndentation = indentation,
            keepsEmberrNoteLinks = true
        ).blocks.filterNot { it is ImageBlock && it.localFilePath == null }

    private val pastedMarkdownLinkResolver = object : ImportLinkResolver {
        override fun noteIdFor(linkTarget: String): String? = null
        override fun attachmentPathFor(linkTarget: String): String? = null
    }

    fun addBlockAboveSelection() {
        val topmostSelectedId = selectedBlocksInNoteOrder().firstOrNull()?.id ?: return
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            spliceAtBlock(list, topmostSelectedId) { mutable, idx ->
                val targetLevel = mutable[idx].indentationLevel
                val targetAlignment = mutable[idx].textAlignmentOrNull() ?: TextAlignment.LEFT
                mutable.add(idx, TextBlock(id = UUID.randomUUID().toString(), text = "", indentationLevel = targetLevel, textAlignment = targetAlignment, updatedAt = now))
            }
        }
        clearSelection()
        scheduleAutosave()
    }

    fun addBlockBelowSelection() {
        val bottommostSelectedId = selectedBlocksInNoteOrder().lastOrNull()?.id ?: return
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            spliceAtBlock(list, bottommostSelectedId) { mutable, idx ->
                val targetLevel = mutable[idx].indentationLevel
                val targetAlignment = mutable[idx].textAlignmentOrNull() ?: TextAlignment.LEFT
                val indexAfterChildren = mutable.descendantIndexRangeOf(idx).last + 1
                mutable.add(indexAfterChildren, TextBlock(id = UUID.randomUUID().toString(), text = "", indentationLevel = targetLevel, textAlignment = targetAlignment, updatedAt = now))
            }
        }
        clearSelection()
        scheduleAutosave()
    }

    private fun selectedBlocksInNoteOrder(): List<NoteBlock> {
        val selected = _selectedBlockIds.value
        return _blocks.value.filter { it.id in selected && !it.isDeleted }
    }

    private fun withText(b: NoteBlock, newText: String, now: Long, spans: List<InlineSpan> = b.inlineSpansOrEmpty()): NoteBlock = when (b) {
        is TextBlock -> b.copy(text = newText, inlineSpans = spans, updatedAt = now)
        is HeadingBlock -> b.copy(text = newText, inlineSpans = spans, updatedAt = now)
        is CheckboxBlock -> b.copy(text = newText, inlineSpans = spans, updatedAt = now)
        is BulletedListBlock -> b.copy(text = newText, inlineSpans = spans, updatedAt = now)
        is NumberedListBlock -> b.copy(text = newText, inlineSpans = spans, updatedAt = now)
        is ToggleBlock -> b.copy(text = newText, inlineSpans = spans, updatedAt = now)
        is CalloutBlock -> b.copy(text = newText, inlineSpans = spans, updatedAt = now)
        is CodeBlock -> b.copy(code = newText, updatedAt = now)
        is QuoteBlock -> b.copy(text = newText, inlineSpans = spans, updatedAt = now)
        else -> b
    }

    fun updateBlockText(blockId: String, newText: String) {
        if (isVirtualOccurrence(blockId)) {
            onVirtualOccurrenceTextEdited(blockId, newText)
            return
        }
        val existing = _blocks.value.firstOrNull { it.id == blockId }
        if (existing != null && !existing.isDeleted && getBlockText(existing) == newText) return

        val now = System.currentTimeMillis()
        val pendingStyle = typingStyle?.takeIf { it.blockId == blockId }
        typingStyle = null
        val oldText = existing?.let { getBlockText(it) }
        val caretNow = GlobalEditorState.currentSelection.takeIf { it.collapsed }?.start
        val typedRange = if (pendingStyle != null && oldText != null) {
            typedRangeAtCaret(oldText, newText, pendingStyle.caret)?.takeIf { it.end == caretNow }
        } else {
            null
        }
        val caretAfterBackspace = if (pendingStyle != null && oldText != null && typedRange == null) {
            caretAfterBackspace(oldText, newText, pendingStyle.caret)?.takeIf { it == caretNow }
        } else {
            null
        }
        val caretToKeepStyleAt = typedRange?.end ?: caretAfterBackspace
        if (pendingStyle != null && caretToKeepStyleAt != null) typingStyle = pendingStyle.copy(caret = caretToKeepStyleAt)

        modifyBlocks { list ->
            mapBlockById(list, blockId) { b ->
                if (pendingStyle != null && typedRange != null) {
                    withTypedTextStyled(b, newText, typedRange, pendingStyle.formats, now)
                } else {
                    val shiftedSpans = shiftSpansForEdit(b.inlineSpansOrEmpty(), getBlockText(b), newText)
                    withText(b, newText, now, shiftedSpans).withLanguageGuessedFromPaste(getBlockText(b))
                }
            }
        }
        scheduleAutosave()
    }

    private fun NoteBlock.withLanguageGuessedFromPaste(codeBefore: String): NoteBlock =
        if (this is CodeBlock) copy(language = languageAfterCodeEdit(codeBefore, code, language)) else this

    private fun typedRangeAtCaret(oldText: String, newText: String, caret: Int): TextRange? {
        val typedLength = newText.length - oldText.length
        if (typedLength <= 0 || caret > oldText.length) return null
        val keepsTextAroundCaret = newText.startsWith(oldText.substring(0, caret)) && newText.endsWith(oldText.substring(caret))
        return if (keepsTextAroundCaret) TextRange(caret, caret + typedLength) else null
    }

    private fun caretAfterBackspace(oldText: String, newText: String, caret: Int): Int? {
        val removedLength = oldText.length - newText.length
        if (removedLength <= 0 || removedLength > caret || caret > oldText.length) return null
        val newCaret = caret - removedLength
        return newCaret.takeIf { newText == oldText.substring(0, newCaret) + oldText.substring(caret) }
    }

    protected fun findBlockById(blocks: List<NoteBlock>, id: String): NoteBlock? =
        blocks.find { it.id == id }

    protected fun mapBlockById(
        blocks: List<NoteBlock>,
        id: String,
        transform: (NoteBlock) -> NoteBlock
    ): List<NoteBlock> = blocks.map { b -> if (b.id == id) transform(b) else b }

    protected fun spliceAtBlock(
        blocks: List<NoteBlock>,
        id: String,
        onFound: (MutableList<NoteBlock>, Int) -> Unit
    ): List<NoteBlock> {
        val idx = blocks.indexOfFirst { it.id == id }
        if (idx == -1) return blocks
        val mutable = blocks.toMutableList()
        onFound(mutable, idx)
        return mutable
    }

    protected fun blocksReadyToShow(blocks: List<NoteBlock>): List<NoteBlock> =
        recalculateNumberedLists(withValidColumnShape(blocks, now = System.currentTimeMillis()))

    protected fun recalculateNumberedLists(blocks: List<NoteBlock>): List<NoteBlock> {
        val uniqueBlocks = blocks.distinctBy { it.id }
        val counters = mutableMapOf<Int, Int>()
        val now = System.currentTimeMillis()
        return uniqueBlocks.map { block ->
            if (block is NumberedListBlock) {
                val currentNum = counters.getOrDefault(block.indentationLevel, 1)
                counters[block.indentationLevel] = currentNum + 1
                if (block.number != currentNum) {
                    block.copy(number = currentNum, updatedAt = now)
                } else block
            } else {
                val keysToReset = counters.keys.filter { it >= block.indentationLevel }
                keysToReset.forEach { counters.remove(it) }
                block
            }
        }
    }

    /** Sets or removes a to-do's date, adding the default duration and reminders to a new date, then saves the note and sets the alarm to match. */
    open fun updateReminder(blockId: String, timestamp: Long?, allDay: AllDaySpan?) {
        val now = System.currentTimeMillis()
        val block = findBlockById(_blocks.value, blockId) as? CheckboxBlock
        val recurrenceRule = block?.recurrenceRuleForReminderAt(timestamp)
        val newItemDefaults = newItemDefaultsRepository.newItemDefaults.value
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is CheckboxBlock) {
                    it.withReminderDate(timestamp, allDay, newItemDefaults).copy(recurrenceRule = recurrenceRule, updatedAt = now)
                } else it
            }
        }
        scheduleAutosave()

        // Saves the note right away and sets the alarm from what was saved, even when the note is closed meanwhile.
        viewModelScope.launch {
            withContext(NonCancellable) {
                flushPendingSave()
                calendarTaskRepository.refreshReminder(blockId)
            }
        }
    }

    /** Sets how the to-do repeats and updates its reminder to match. */
    fun updateRepeat(blockId: String, rule: RecurrenceRule?) {
        val block = findBlockById(_blocks.value, blockId) as? CheckboxBlock ?: return
        val repeatingBlock = block.withRepeat(rule, dailyPageDate, newItemDefaultsRepository.newItemDefaults.value) ?: return
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is CheckboxBlock) it.copy(recurrenceRule = repeatingBlock.recurrenceRule, updatedAt = now) else it
            }
        }
        updateReminder(blockId, repeatingBlock.reminderTimestamp, repeatingBlock.allDay)
    }

    /** Sets the priority of the to-do with this id. */
    fun updatePriority(blockId: String, priority: TaskPriority) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is CheckboxBlock) it.copy(priorityName = priority.name, updatedAt = now) else it
            }
        }
        scheduleAutosave()
    }

    /** Marks the to-do with this id in progress or not started; marking a done to-do in progress unchecks it. */
    fun updateInProgress(blockId: String, isInProgress: Boolean) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is CheckboxBlock) it.withInProgress(isInProgress).copy(updatedAt = now) else it
            }
        }
        scheduleAutosave()
    }

    /** How many columns a row made from the slash menu at this block may have; 0 when no row may go there. */
    fun mostColumnsInsertableAt(blockId: String): Int {
        val blocks = _blocks.value
        val blockIndex = blocks.indexOfFirst { it.id == blockId && !it.isDeleted }
        if (blockIndex == -1) return 0
        return blocks.maximumColumnsOfRowPlacedAt(blockIndex, blocks[blockIndex].indentationLevel) ?: 0
    }

    fun insertColumns(columnCount: Int) {
        val focusedBlockId = currentlyFocusedBlockId ?: return
        val now = System.currentTimeMillis()
        var lineToFocusId: String? = null
        modifyBlocks { list ->
            spliceAtBlock(list, focusedBlockId) { mutable, focusedIndex ->
                val focusedBlock = mutable[focusedIndex]
                val row = newColumnRow(columnCount, focusedBlock.indentationLevel, focusedBlock.isPinned, now) { UUID.randomUUID().toString() }
                lineToFocusId = row.firstEmptyLineId
                var insertIndex = focusedIndex + 1
                while (insertIndex < mutable.size && mutable[insertIndex].indentationLevel > focusedBlock.indentationLevel) insertIndex++
                mutable.addAll(insertIndex, row.blocks)
                if (focusedBlock is TextBlock && focusedBlock.text.isEmpty()) {
                    mutable[focusedIndex] = focusedBlock.withDeleted(deleted = true, now = now)
                }
            }
        }
        lineToFocusId?.let { _focusRequest.value = FocusRequest(id = it) }
        scheduleAutosave()
    }

    /** Adds a new block of the given type at the cursor, first creating the hidden note or table it needs. */
    fun insertNewMediaBlock(
        type: String,
        linkedNoteId: String? = null,
        canvasNoteId: String? = null,
        databaseId: String? = null,
        watchlistNoteId: String? = null,
        readingListNoteId: String? = null
    ) {
        if (type == "watchlist" && watchlistNoteId == null) {
            createSubNoteThenInsertBlock(NoteKind.NOTE) { subNoteId -> insertNewMediaBlock("watchlist", watchlistNoteId = subNoteId) }
            return
        }
        if (type == "reading_list" && readingListNoteId == null) {
            createSubNoteThenInsertBlock(NoteKind.NOTE) { subNoteId -> insertNewMediaBlock("reading_list", readingListNoteId = subNoteId) }
            return
        }
        if (type == "canvas" && canvasNoteId == null) {
            createSubNoteThenInsertBlock(NoteKind.CANVAS) { subNoteId -> insertNewMediaBlock("canvas", canvasNoteId = subNoteId) }
            return
        }
        if (type == "database" && databaseId == null) {
            createDatabaseThenInsertBlock()
            return
        }
        val activeBlockId = currentlyFocusedBlockId ?: _focusRequest.value?.id ?: _selectedBlockIds.value.firstOrNull()
        var newIdToFocus: String? = null
        val now = System.currentTimeMillis()

        modifyBlocks { list ->
            val mutableList = list.toMutableList()
            val newId = UUID.randomUUID().toString()
            newIdToFocus = newId

            val activeIndex = if (activeBlockId != null) mutableList.indexOfFirst { it.id == activeBlockId } else mutableList.size - 1
            val indent = if (activeIndex != -1) mutableList[activeIndex].indentationLevel else 0
            val isPinnedContext = if (activeIndex != -1) mutableList[activeIndex].isPinned else false

            val newBlock = when (type) {
                "image" -> ImageBlock(id = newId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                "document" -> DocumentBlock(id = newId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                "bookmark" -> BookmarkBlock(id = newId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                "book" -> BookBlock(id = newId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                "movie" -> MovieBlock(id = newId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                "credentials" -> CredentialsBlock(
                    id = newId,
                    fields = listOf(
                        CredentialField(id = UUID.randomUUID().toString(), kind = CredentialFieldKind.USERNAME, label = CredentialFieldKind.USERNAME.defaultLabel()),
                        CredentialField(id = UUID.randomUUID().toString(), kind = CredentialFieldKind.PASSWORD, label = CredentialFieldKind.PASSWORD.defaultLabel())
                    ),
                    indentationLevel = indent,
                    isPinned = isPinnedContext,
                    updatedAt = now
                ).also { GlobalEditorState.newCredentialsBlocksAwaitingForm += newId }
                "watchlist" -> {
                    if (watchlistNoteId == null) return@modifyBlocks list
                    WatchlistBlock(id = newId, watchlistNoteId = watchlistNoteId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                }
                "reading_list" -> {
                    if (readingListNoteId == null) return@modifyBlocks list
                    ReadingListBlock(id = newId, readingListNoteId = readingListNoteId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                }
                "linked_note" -> {
                    if (linkedNoteId == null) return@modifyBlocks list
                    LinkedNoteBlock(id = newId, linkedNoteId = linkedNoteId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                }
                "voice" -> VoiceBlock(id = newId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                "table" -> TableBlock(id = newId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                "database" -> {
                    if (databaseId == null) return@modifyBlocks list
                    DatabaseBlock(id = newId, databaseId = databaseId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                }
                "linked_database" -> {
                    if (databaseId == null) return@modifyBlocks list
                    DatabaseBlock(
                        id = newId,
                        databaseId = databaseId,
                        isLinkedDatabase = true,
                        indentationLevel = indent,
                        isPinned = isPinnedContext,
                        updatedAt = now
                    )
                }
                "canvas" -> {
                    if (canvasNoteId == null) return@modifyBlocks list
                    CanvasBlock(id = newId, canvasNoteId = canvasNoteId, indentationLevel = indent, isPinned = isPinnedContext, updatedAt = now)
                }
                else -> {
                    val builtInType = PropertyType.entries.firstOrNull { propertyInsertKey(it) == type }
                    val customProperty = customProperties.value.firstOrNull { customPropertyInsertKey(it.propertyId) == type }
                    when {
                        builtInType != null -> PropertyBlock(
                            id = newId,
                            propertyType = builtInType,
                            indentationLevel = indent,
                            isPinned = isPinnedContext,
                            updatedAt = now
                        )
                        customProperty != null -> PropertyBlock(
                            id = newId,
                            customPropertyId = customProperty.propertyId,
                            customLabel = customProperty.name,
                            customValueType = customProperty.valueType,
                            indentationLevel = indent,
                            isPinned = isPinnedContext,
                            updatedAt = now
                        )
                        else -> return@modifyBlocks list
                    }
                }
            }

            if (activeIndex != -1) {
                val activeBlock = mutableList[activeIndex]
                if (activeBlock is TextBlock) {
                    val text = activeBlock.text
                    val slashIndex = text.lastIndexOf('/')
                    val isActivelySearching = slashIndex != -1 && !text.substring(slashIndex).contains(" ")

                    val cleanedText = if (isActivelySearching) text.substring(0, slashIndex) else text

                    if (cleanedText.isEmpty()) {
                        mutableList[activeIndex] = newBlock
                    } else {
                        mutableList[activeIndex] = activeBlock.copy(text = cleanedText, updatedAt = now)
                        mutableList.add(activeIndex + 1, newBlock)
                    }
                } else {
                    mutableList.add(activeIndex + 1, newBlock)
                }
            } else mutableList.add(newBlock)

            mutableList
        }
        newIdToFocus?.let { _focusRequest.value = FocusRequest(id = it) }
        scheduleAutosave()
    }

    private fun createSubNoteThenInsertBlock(kind: NoteKind, insertBlockFor: (subNoteId: String) -> Unit) {
        val subNoteId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val parentSpaceId = spaceIdOfThisNote() ?: return@launch
                val subNoteMetadata = NoteMetadataEntity(
                    noteId = subNoteId,
                    title = "",
                    folderId = null,
                    isDaily = false,
                    dateString = null,
                    createdAt = now,
                    updatedAt = now,
                    filePath = "note_$subNoteId.json",
                    isSubNote = true,
                    kind = kind
                )
                SyncCoordinator.mutex.withLock {
                    repository.saveNoteInSpace(parentSpaceId, subNoteMetadata, NoteContent(blocks = emptyList()))
                }
                withContext(Dispatchers.Main) {
                    insertBlockFor(subNoteId)
                    flushPendingSave()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun createDatabaseThenInsertBlock() {
        val databaseId = UUID.randomUUID().toString()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val parentSpaceId = spaceIdOfThisNote() ?: return@launch
                repository.createDatabase(databaseId, parentSpaceId)
                withContext(Dispatchers.Main) {
                    insertNewMediaBlock("database", databaseId = databaseId)
                    flushPendingSave()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun updateTable(blockId: String, rows: List<List<String>>) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is TableBlock) {
                    it.copy(rows = rows, cellSpans = shiftTableCellSpans(it, rows), updatedAt = now)
                } else it
            }
        }
        scheduleAutosave()
    }

    fun changeTableShape(blockId: String, rows: List<List<String>>, rowIds: List<String>, columnIds: List<String>) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is TableBlock) it.withShape(rows, rowIds, columnIds).copy(updatedAt = now) else it
            }
        }
        scheduleAutosave()
    }

    fun updateCredentials(blockId: String, edit: CredentialsEdit) {
        val now = System.currentTimeMillis()
        var savedBlock: CredentialsBlock? = null
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is CredentialsBlock) {
                    applyCredentialsEdit(it, edit).copy(updatedAt = now).also { updated -> savedBlock = updated }
                } else it
            }
        }
        scheduleAutosave()
        savedBlock?.takeIf { block -> block.iconUrl == null }?.let { block -> fetchCredentialsIcon(blockId, block.loginUrl) }
    }

    private fun fetchCredentialsIcon(blockId: String, loginUrl: String) {
        val pageUrl = openableLoginUrl(loginUrl) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val iconUrl = HtmlMetadataFetcher.fetchMetadata(pageUrl).iconUrl ?: return@launch
            val fetchedAt = System.currentTimeMillis()
            modifyBlocks { list ->
                mapBlockById(list, blockId) {
                    if (it is CredentialsBlock && it.loginUrl == loginUrl) it.copy(iconUrl = iconUrl, updatedAt = fetchedAt) else it
                }
            }
            scheduleAutosave()
        }
    }

    fun updateTableStyle(
        blockId: String,
        cellStyles: Map<String, TableCellStyle>,
        rowStyles: Map<String, TableCellStyle>,
        columnStyles: Map<String, TableCellStyle>
    ) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is TableBlock) it.copy(
                    cellStyles = cellStyles,
                    rowStyles = rowStyles,
                    columnStyles = columnStyles,
                    updatedAt = now
                ) else it
            }
        }
        scheduleAutosave()
    }

    fun handleUrlSubmit(blockId: String, url: String) {
        val now = System.currentTimeMillis()
        modifyBlocks { list -> mapBlockById(list, blockId) { if (it is BookmarkBlock) it.copy(url = url, title = "Loading...", updatedAt = now) else it } }
        viewModelScope.launch(Dispatchers.IO) {
            val metadata = HtmlMetadataFetcher.fetchMetadata(url)
            val fetchedAt = System.currentTimeMillis()
            modifyBlocks { list ->
                mapBlockById(list, blockId) {
                    if (it is BookmarkBlock)
                        it.copy(title = metadata.title, description = metadata.description, previewImageUrl = metadata.imageUrl, updatedAt = fetchedAt)
                    else it
                }
            }
            scheduleAutosave()
        }
    }

    fun handleImagePicked(blockId: String, uriString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val mediaInfo = mediaStorageHelper.copyUriToInternalStorage(uriString)
            if (mediaInfo != null) {
                withContext(Dispatchers.Main) {
                    val now = System.currentTimeMillis()
                    modifyBlocks { list -> mapBlockById(list, blockId) { if (it is ImageBlock) it.copy(localFilePath = mediaInfo.localFileName, updatedAt = now) else it } }
                    scheduleAutosave()
                }
            }
        }
    }

    fun pasteImageFromClipboard(blockId: String) = insertPastedImageAtBlock(blockId) { saveClipboardImageToMedia() }

    fun pasteImageFromKeyboard(blockId: String, uriString: String, onImageSaved: () -> Unit) = insertPastedImageAtBlock(blockId) {
        try {
            mediaStorageHelper.copyUriToInternalStorage(uriString)?.localFileName
        } finally {
            onImageSaved()
        }
    }

    private fun insertPastedImageAtBlock(blockId: String, saveImageToMedia: suspend () -> String?) {
        viewModelScope.launch {
            val localFileName = saveImageToMedia()
            showNativeToast(getString(if (localFileName != null) Res.string.editor_image_pasted else Res.string.editor_failed_to_paste_image))
            if (localFileName == null) return@launch
            val now = System.currentTimeMillis()
            var pastedBlockId: String? = null
            modifyBlocks { list ->
                spliceAtBlock(list, blockId) { mutable, index ->
                    val currentBlock = mutable[index]
                    val replacesEmptyLine = currentBlock is TextBlock && currentBlock.text.isEmpty()
                    val placeBelow = placeForNewBlockBelow(mutable, index)
                    val imageBlock = ImageBlock(
                        id = if (replacesEmptyLine) currentBlock.id else UUID.randomUUID().toString(),
                        localFilePath = localFileName,
                        indentationLevel = if (replacesEmptyLine) currentBlock.indentationLevel else placeBelow.indentationLevel,
                        isPinned = currentBlock.isPinned,
                        updatedAt = now
                    )
                    pastedBlockId = imageBlock.id
                    if (replacesEmptyLine) mutable[index] = imageBlock else mutable.add(placeBelow.index, imageBlock)
                }
            }
            pastedBlockId?.let { _focusRequest.value = FocusRequest(id = it) }
            scheduleAutosave()
        }
    }

    fun fillImageBlockFromClipboard(blockId: String) {
        viewModelScope.launch {
            val localFileName = saveClipboardImageToMedia()
            showNativeToast(getString(if (localFileName != null) Res.string.editor_image_pasted else Res.string.editor_failed_to_paste_image))
            if (localFileName == null) return@launch
            val now = System.currentTimeMillis()
            modifyBlocks { list -> mapBlockById(list, blockId) { if (it is ImageBlock) it.copy(localFilePath = localFileName, updatedAt = now) else it } }
            scheduleAutosave()
        }
    }

    private suspend fun saveClipboardImageToMedia(): String? {
        val image = ImageClipboard.readImages().firstOrNull() ?: return null
        return withContext(Dispatchers.IO) {
            val mediaInfo = when (image) {
                is ClipboardImage.FromFile -> mediaStorageHelper.copyUriToInternalStorage(image.uriOrPath)
                is ClipboardImage.FromPngBytes -> mediaStorageHelper.saveBytesToInternalStorage(image.bytes, extension = "png", mimeType = "image/png")
            }
            mediaInfo?.localFileName
        }
    }

    private val _imageLinkFetches = MutableStateFlow<Map<String, ImageLinkFetch>>(emptyMap())
    val imageLinkFetches: StateFlow<Map<String, ImageLinkFetch>> = _imageLinkFetches.asStateFlow()

    fun handleImageLinkSubmitted(blockId: String, address: String) {
        if (_imageLinkFetches.value[blockId]?.hasFailed == false) return
        _imageLinkFetches.update { fetches -> fetches + (blockId to ImageLinkFetch(address, hasFailed = false)) }
        viewModelScope.launch {
            val mediaInfo = webImageFetcher.fetchIntoMedia(address)
            if (mediaInfo != null) handleImageFetched(blockId, mediaInfo.localFileName, sourceUrl = address)
            _imageLinkFetches.update { fetches ->
                if (mediaInfo != null) fetches - blockId else fetches + (blockId to ImageLinkFetch(address, hasFailed = true))
            }
        }
    }

    private fun handleImageFetched(blockId: String, localFileName: String, sourceUrl: String) {
        val now = System.currentTimeMillis()
        modifyBlocks { list -> mapBlockById(list, blockId) { if (it is ImageBlock) it.copy(localFilePath = localFileName, sourceUrl = sourceUrl, updatedAt = now) else it } }
        scheduleAutosave()
    }

    fun handleDocumentPicked(blockId: String, uriString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val mediaInfo = mediaStorageHelper.copyUriToInternalStorage(uriString)
            if (mediaInfo != null) {
                withContext(Dispatchers.Main) {
                    val now = System.currentTimeMillis()
                    modifyBlocks { list ->
                        mapBlockById(list, blockId) {
                            if (it is DocumentBlock) {
                                it.copy(localFilePath = mediaInfo.localFileName, fileName = mediaInfo.originalName, mimeType = mediaInfo.mimeType, fileSizeString = mediaInfo.formattedSize, updatedAt = now)
                            } else it
                        }
                    }
                    scheduleAutosave()
                }
            }
        }
    }

    fun deleteBlock(blockId: String) {
        modifyBlocks { list -> mapBlockById(list, blockId) { it.markDeleted() } }
        announceDeletedBlocks(listOf(blockId))
        scheduleAutosave()
    }

    fun handleVoiceRecorded(blockId: String, filePath: String, duration: Int) {
        val now = System.currentTimeMillis()
        modifyBlocks { list -> mapBlockById(list, blockId) { if (it is VoiceBlock) it.copy(localFilePath = filePath, durationSeconds = duration, updatedAt = now) else it } }
        scheduleAutosave()
    }

    fun handleRemoveVoice(blockId: String) {
        val now = System.currentTimeMillis()
        modifyBlocks { list -> mapBlockById(list, blockId) { if (it is VoiceBlock) it.copy(localFilePath = null, durationSeconds = 0, updatedAt = now) else it } }
        scheduleAutosave()
    }

    suspend fun getNoteMetadata(noteId: String): NoteMetadataEntity? {
        return repository.getNoteById(noteId)
    }

    suspend fun getLinkableCanvases(): List<NoteMetadataEntity> = repository.getLinkableCanvases()

    fun updatePropertyText(blockId: String, text: String) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) { if (it is PropertyBlock) it.copy(text = text, updatedAt = now) else it }
        }
        scheduleAutosave()
    }

    fun updatePropertyDate(blockId: String, range: PropertyDateRange) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) { if (it is PropertyBlock) it.withDateRange(range).copy(updatedAt = now) else it }
        }
        scheduleAutosave()
    }

    fun updatePropertyTags(blockId: String, tags: List<String>) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) { if (it is PropertyBlock) it.copy(tags = tags, updatedAt = now) else it }
        }
        scheduleAutosave()
    }

    fun updatePropertyPeople(blockId: String, personNoteIds: List<String>) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) { if (it is PropertyBlock) it.copy(personNoteIds = personNoteIds, updatedAt = now) else it }
        }
        scheduleAutosave()
    }

    fun updatePropertyChecked(blockId: String, isChecked: Boolean) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) { if (it is PropertyBlock) it.copy(isChecked = isChecked, updatedAt = now) else it }
        }
        scheduleAutosave()
    }

    fun rewriteBlocks(rewrite: (NoteBlock, Long) -> NoteBlock) {
        val now = System.currentTimeMillis()
        if (_blocks.value.all { rewrite(it, now) == it }) return
        modifyBlocks { list -> list.map { rewrite(it, now) } }
        scheduleAutosave()
    }

    fun updateLinkedNoteOptions(blockId: String, showIcon: Boolean, showCoverImage: Boolean) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is LinkedNoteBlock) it.copy(showIcon = showIcon, showCoverImage = showCoverImage, updatedAt = now) else it
            }
        }
        scheduleAutosave()
    }

    fun updateCalloutStyle(blockId: String, calloutType: CalloutType, isFoldable: Boolean) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is CalloutBlock) {
                    it.copy(calloutTypeName = calloutType.name, isFoldable = isFoldable, isExpanded = it.isExpanded || !isFoldable, updatedAt = now)
                } else {
                    it
                }
            }
        }
        scheduleAutosave()
    }

    fun updateCodeBlockOptions(blockId: String, language: String, wrapsLines: Boolean, showsLineNumbers: Boolean) {
        val now = System.currentTimeMillis()
        modifyBlocks { list ->
            mapBlockById(list, blockId) {
                if (it is CodeBlock) {
                    it.copy(language = language, wrapsLines = wrapsLines, showsLineNumbers = showsLineNumbers, updatedAt = now)
                } else {
                    it
                }
            }
        }
        scheduleAutosave()
    }

    override fun onCleared() {
        super.onCleared()
        ActiveEditorRegistry.unregister(this)
        autosaveJob?.cancel()
        databaseBlockEditor.finishWhenEditorCloses()
        if (isDiscarded) return
        val needsIndexing = computeBlocksHash() != lastIndexedContentHash
        appScope.launch(Dispatchers.IO) {
            withContext(NonCancellable) {
                performSave()
                if (needsIndexing) {
                    try {
                        performIndexing()
                    } catch (_: Exception) {
                        // Handle error
                    }
                }
            }
        }
    }

    fun addBlockAbove(id: String) {
        val now = System.currentTimeMillis()
        val newId = UUID.randomUUID().toString()
        modifyBlocks { list ->
            spliceAtBlock(list, id) { mutable, idx ->
                val indent = mutable[idx].indentationLevel
                val alignment = mutable[idx].textAlignmentOrNull() ?: TextAlignment.LEFT
                mutable.add(idx, TextBlock(id = newId, text = "", indentationLevel = indent, textAlignment = alignment, updatedAt = now))
            }
        }
        _focusRequest.value = FocusRequest(id = newId)
        scheduleAutosave()
    }

    fun addBlockBelow(id: String) {
        val now = System.currentTimeMillis()
        val newId = UUID.randomUUID().toString()
        modifyBlocks { list ->
            spliceAtBlock(list, id) { mutable, idx ->
                val place = placeForNewBlockBelow(mutable, idx)
                val alignment = mutable[idx].textAlignmentOrNull() ?: TextAlignment.LEFT
                mutable.add(place.index, TextBlock(id = newId, text = "", indentationLevel = place.indentationLevel, textAlignment = alignment, updatedAt = now))
            }
        }
        _focusRequest.value = FocusRequest(id = newId)
        scheduleAutosave()
    }

    private class PlaceForNewBlock(val index: Int, val indentationLevel: Int)

    private fun placeForNewBlockBelow(blocks: List<NoteBlock>, blockIndex: Int): PlaceForNewBlock {
        val block = blocks[blockIndex]
        val childIndices = blocks.descendantIndexRangeOf(blockIndex)
        if (block.hidesItsChildren()) return PlaceForNewBlock(childIndices.last + 1, block.indentationLevel)
        val firstShownChild = childIndices.firstOrNull { !blocks[it].isDeleted }?.let { blocks[it] }
        return PlaceForNewBlock(blockIndex + 1, firstShownChild?.indentationLevel ?: block.indentationLevel)
    }

    /** Creates the note a mention or link block points at: a sub-note in the account space on daily pages, otherwise a note in the Others folder. */
    fun createLinkedNote(title: String): String {
        val newNoteId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()

        // Saves the new note in the background while the mention or link block already shows it.
        viewModelScope.launch(Dispatchers.IO) {
            if (spaceIdOfThisNote() == ACCOUNT_SPACE_ID) {
                repository.createLinkedSubNote(newNoteId, title, ACCOUNT_SPACE_ID)
                return@launch
            }
            val newMeta = NoteMetadataEntity(
                noteId = newNoteId,
                title = title,
                folderId = getOrCreateOthersFolder(),
                isDaily = false,
                dateString = null,
                createdAt = now,
                updatedAt = now,
                filePath = "note_$newNoteId.json",
                isSubNote = false
            )
            repository.saveNote(newMeta, NoteContent(blocks = emptyList()))
        }
        return newNoteId
    }

    private suspend fun getOrCreateOthersFolder(): String = othersFolderMutex.withLock {
        val existing = repository.getAllFolders().first()
            .find { it.parentFolderId == null && it.name.equals(OTHERS_FOLDER_NAME, ignoreCase = true) }
        if (existing != null) return@withLock existing.folderId

        val folderId = UUID.randomUUID().toString()
        repository.insertFolder(
            FolderEntity(
                folderId = folderId,
                name = OTHERS_FOLDER_NAME,
                parentFolderId = null,
                createdAt = System.currentTimeMillis()
            )
        )
        folderId
    }

    companion object {
        private val othersFolderMutex = Mutex()
    }
}