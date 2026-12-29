// The note editor's view model: loads, shows and saves one note with its title, icon, cover and favorite state, and duplicates it, moves it to a folder or table, or copies it to another space.
package com.emberr.presentation.home.note

import androidx.lifecycle.viewModelScope
import com.emberr.domain.book.BookTitleSource
import com.emberr.domain.calendar.NewItemDefaultsRepository
import com.emberr.domain.icons.NoteIconValue
import com.emberr.domain.people.PeopleRepository
import com.emberr.domain.people.personNamesLinkedIn
import com.emberr.domain.canvas.CanvasRepository
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.database.withDatabasesAsTables
import com.emberr.domain.model.*
import com.emberr.domain.movie.MovieTitleSource
import com.emberr.domain.movie.withWatchlistsAndReadingListsExpanded
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.PropertyRepository
import com.emberr.domain.duplicate.NoteDuplicator
import com.emberr.domain.duplicate.canBeDuplicated
import com.emberr.domain.duplicate.canBeMoved
import com.emberr.domain.duplicate.isLiveTableRow
import com.emberr.domain.favorites.canBeFavorited
import com.emberr.domain.move.NO_NOTE_DESTINATION_CHOICES
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.move.NotePlaces
import com.emberr.domain.move.NoteDestinationChoices
import com.emberr.domain.move.NoteDestinationLister
import com.emberr.domain.move.TableDestination
import com.emberr.domain.move.moveNotesTo
import com.emberr.domain.move.moveNotesToTable
import com.emberr.domain.move.tablesToMoveNotesTo
import com.emberr.domain.table.DeviceTableLayoutStore
import com.emberr.domain.util.export.MarkdownAttachment
import com.emberr.domain.util.export.ExportedCanvas
import com.emberr.domain.util.export.MarkdownAttachments
import com.emberr.domain.util.export.MarkdownCanvasFile
import com.emberr.domain.util.export.MarkdownExport
import com.emberr.domain.util.export.linkedNoteTitlesIn
import com.emberr.domain.util.voice.AudioRecorder
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.media.WebImageFetcher
import com.emberr.domain.util.sync.SyncCoordinator
import com.emberr.presentation.shared.components.text.couldNotMoveToTrashMessage
import com.emberr.presentation.shared.components.text.movedToTrashMessage
import com.emberr.domain.util.system.showNativeToast
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.presentation.shared.editor.BaseEditorViewModel
import com.emberr.presentation.shared.editor.ImageLinkFetch
import com.emberr.presentation.shared.move.copiedToSpaceMessage
import com.emberr.presentation.shared.move.movedToMessage
import com.emberr.presentation.shared.move.movedToTableMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import emberr.shared.generated.resources.Res

/** Holds the open note's blocks and details for NoteScreen and saves them. */
@OptIn(ExperimentalCoroutinesApi::class)
class NoteEditorViewModel(
    repository: NoteRepository,
    calendarTaskRepository: CalendarTaskRepository,
    private val propertyRepository: PropertyRepository,
    mediaStorageHelper: MediaStorageHelper,
    webImageFetcher: WebImageFetcher,
    reminderScheduler: ReminderScheduler,
    audioRecorder: AudioRecorder,
    appScope: CoroutineScope,
    deviceTableLayoutStore: DeviceTableLayoutStore,
    movieTitleSource: MovieTitleSource,
    bookTitleSource: BookTitleSource,
    peopleRepository: PeopleRepository,
    newItemDefaultsRepository: NewItemDefaultsRepository,
    private val canvasRepository: CanvasRepository,
    private val noteDuplicator: NoteDuplicator,
    private val noteDestinationLister: NoteDestinationLister,
    preloadedNote: PreloadedNote? = null
) : BaseEditorViewModel(repository, calendarTaskRepository, propertyRepository, mediaStorageHelper, webImageFetcher, reminderScheduler, audioRecorder, appScope, deviceTableLayoutStore, movieTitleSource, bookTitleSource, peopleRepository, newItemDefaultsRepository) {

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val wordCount: StateFlow<Int> = _blocks.map { blocks ->
        blocks.sumOf { block ->
            val text = extractTextFromBlock(block) ?: ""
            if (text.isBlank()) 0 else text.trim().split("\\s+".toRegex()).size
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, 0)

    private val _noteTitle = MutableStateFlow("")
    val noteTitle: StateFlow<String> = _noteTitle.asStateFlow()

    private val _noteIcon = MutableStateFlow<String?>(null)
    val noteIcon: StateFlow<String?> = _noteIcon.asStateFlow()

    private val _isFavorite = MutableStateFlow(false)
    val isFavorite: StateFlow<Boolean> = _isFavorite.asStateFlow()

    private val _canBeFavorited = MutableStateFlow(true)
    val canBeFavorited: StateFlow<Boolean> = _canBeFavorited.asStateFlow()

    private val _canBeDuplicated = MutableStateFlow(false)
    val canBeDuplicated: StateFlow<Boolean> = _canBeDuplicated.asStateFlow()

    private val _coverImagePath = MutableStateFlow<String?>(null)
    val coverImagePath: StateFlow<String?> = _coverImagePath.asStateFlow()

    private val _coverLinkFetch = MutableStateFlow<ImageLinkFetch?>(null)
    val coverLinkFetch: StateFlow<ImageLinkFetch?> = _coverLinkFetch.asStateFlow()

    // True when the currently loaded note is a template - drives the "Editing Template" pill
    // in NoteScreen's top bar so it's obvious this note won't show up in the regular notes list.
    private val _isTemplate = MutableStateFlow(false)
    val isTemplate: StateFlow<Boolean> = _isTemplate.asStateFlow()

    private val _noteUpdatedAt = MutableStateFlow(0L)

    private var currentMetadata: NoteMetadataEntity? = null
    private val _currentlyLoadedNoteId = MutableStateFlow<String?>(null)
    private var currentlyLoadedNoteId: String?
        get() = _currentlyLoadedNoteId.value
        set(value) { _currentlyLoadedNoteId.value = value }

    private val _showWordCount = MutableStateFlow(false)
    val showWordCount: StateFlow<Boolean> = _showWordCount.asStateFlow()

    private val loadedMetadata = _currentlyLoadedNoteId
        .flatMapLatest { noteId -> if (noteId == null) flowOf(null) else repository.observeNoteMetadata(noteId) }

    /** Whether the open note offers Move to: notes Move to accepts, and rows whose table isn't locked. */
    val canBeMoved: StateFlow<Boolean> = loadedMetadata
        .flatMapLatest { metadata -> observeCanBeMoved(metadata) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Where the open note can be moved to in its space, and copied to in the other spaces. */
    override val destinationChoices: StateFlow<NoteDestinationChoices> = noteDestinationLister
        .observeChoicesFor(loadedMetadata)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NO_NOTE_DESTINATION_CHOICES)

    init {
        viewModelScope.launch {
            com.emberr.domain.util.sync.SyncEventBus.events.collect { event ->
                if (event !is com.emberr.domain.util.sync.NoteSyncEvent.NoteChanged) return@collect
                val syncedEntityId = event.entityId
                val currentId = currentMetadata?.noteId
                if (currentId != null && syncedEntityId == currentId) {
                    if (autosaveJob?.isActive == true || isWithinLocalMutationCooldown()) {
                        refreshFromDiskOncePaused { reloadNoteFromDisk(currentId) }
                        return@collect
                    }
                    reloadNoteFromDisk(currentId)
                }
            }
        }
        viewModelScope.launch {
            _currentlyLoadedNoteId
                .filterNotNull()
                .flatMapLatest { noteId -> repository.observeNoteContent(noteId) }
                .filterNotNull()
                .collect { freshContent ->
                    if (_isLoading.value) return@collect
                    if (autosaveJob?.isActive == true || isWithinLocalMutationCooldown()) {
                        currentlyLoadedNoteId?.let { noteId -> refreshFromDiskOncePaused { reloadNoteFromDisk(noteId) } }
                        return@collect
                    }

                    val final = blocksReadyToShow(preserveNewerLocalBlocks(freshContent.blocks)).withSomewhereToType()
                    if (final != _blocks.value) {
                        _blocks.value = final
                    }
                }
        }
        viewModelScope.launch {
            _currentlyLoadedNoteId
                .filterNotNull()
                .flatMapLatest { noteId -> repository.observeNoteMetadata(noteId) }
                .filterNotNull()
                .collect { storedMetadata ->
                    if (_isLoading.value) return@collect
                    adoptMetadataChangedOutsideEditor(storedMetadata)
                }
        }
        if (preloadedNote != null) showPreloadedNote(preloadedNote)
    }

    private fun showPreloadedNote(note: PreloadedNote) {
        currentlyLoadedNoteId = note.metadata.noteId
        com.emberr.domain.util.eventbus.AiEventBus.activeNoteId = note.metadata.noteId
        showLoadedNote(note.metadata, note.content)
        _isLoading.value = false
    }

    /** Watches whether the note offers Move to: a table row only while its table is unlocked, any other note by the Move to rule. */
    private fun observeCanBeMoved(metadata: NoteMetadataEntity?): Flow<Boolean> {
        if (metadata == null) return flowOf(false)
        if (!metadata.isLiveTableRow()) return flowOf(metadata.canBeMoved())
        val databaseId = metadata.databaseId ?: return flowOf(false)
        return repository.observeDatabaseSettings(databaseId).map { settings -> isUnlocked(settings) }
    }

    /** True unless the table's saved settings say it is locked; a table with no saved settings counts as unlocked. */
    private fun isUnlocked(settings: DatabaseBlock?): Boolean {
        if (settings == null) return true
        return !settings.isLocked
    }

    /** Puts a freshly loaded note's details and blocks on screen. */
    private fun showLoadedNote(metadata: NoteMetadataEntity, content: NoteContent?) {
        currentMetadata = metadata
        _noteTitle.value = metadata.title
        _noteIcon.value = metadata.icon
        _isFavorite.value = metadata.isFavorite
        _canBeFavorited.value = metadata.canBeFavorited()
        _canBeDuplicated.value = metadata.canBeDuplicated()
        _coverImagePath.value = metadata.coverImagePath
        _showWordCount.value = metadata.showWordCount
        _noteUpdatedAt.value = metadata.updatedAt
        _isTemplate.value = metadata.isTemplate
        _blocks.value = blocksReadyToShow(content?.blocks.orEmpty()).withSomewhereToType()
    }

    private fun List<NoteBlock>.withSomewhereToType(): List<NoteBlock> =
        if (any { block -> block !is PersonDetailBlock }) this
        else this + (
            _blocks.value.firstOrNull { block -> block is TextBlock && block.text.isEmpty() }
                ?: TextBlock(id = java.util.UUID.randomUUID().toString(), text = "")
        )

    /** Takes details another screen or sync saved, keeping any the user changed here and hasn't saved yet. */
    private fun adoptMetadataChangedOutsideEditor(storedMetadata: NoteMetadataEntity) {
        val knownMetadata = currentMetadata ?: return
        if (storedMetadata.noteId != knownMetadata.noteId) return
        if (storedMetadata.updatedAt <= knownMetadata.updatedAt) return

        if (_noteTitle.value == knownMetadata.title) _noteTitle.value = storedMetadata.title
        if (_noteIcon.value == knownMetadata.icon) _noteIcon.value = storedMetadata.icon
        if (_isFavorite.value == knownMetadata.isFavorite) _isFavorite.value = storedMetadata.isFavorite
        _canBeFavorited.value = storedMetadata.canBeFavorited()
        _canBeDuplicated.value = storedMetadata.canBeDuplicated()
        if (_coverImagePath.value == knownMetadata.coverImagePath) _coverImagePath.value = storedMetadata.coverImagePath
        if (_showWordCount.value == knownMetadata.showWordCount) _showWordCount.value = storedMetadata.showWordCount
        _isTemplate.value = storedMetadata.isTemplate
        _noteUpdatedAt.value = storedMetadata.updatedAt
        currentMetadata = storedMetadata
    }

    /** Reads the open note again from the database after it changed elsewhere. */
    private suspend fun reloadNoteFromDisk(noteId: String) {
        if (currentMetadata?.noteId != noteId) return
        val updatedMeta = withContext(Dispatchers.IO) { repository.getNoteById(noteId) }
        if (updatedMeta != null) {
            currentMetadata = updatedMeta
            _noteTitle.value = updatedMeta.title
            _noteIcon.value = updatedMeta.icon
            _isFavorite.value = updatedMeta.isFavorite
            _canBeFavorited.value = updatedMeta.canBeFavorited()
            _canBeDuplicated.value = updatedMeta.canBeDuplicated()
            _coverImagePath.value = updatedMeta.coverImagePath
            _showWordCount.value = updatedMeta.showWordCount
            _noteUpdatedAt.value = updatedMeta.updatedAt
            _isTemplate.value = updatedMeta.isTemplate
        }

        val content = withContext(Dispatchers.IO) { repository.getNoteContent(noteId) }
        val newBlocks = preserveNewerLocalBlocks(content?.blocks ?: emptyList())
        val resolved = blocksReadyToShow(newBlocks).withSomewhereToType()
        if (resolved != _blocks.value) {
            _blocks.value = resolved
        }
    }

    private suspend fun reconcileWithDisk(noteId: String, snapshot: List<NoteBlock>): List<NoteBlock> =
        editorDiskReconciler.reconcile(snapshot, diskBlocksOf(noteId))

    private suspend fun diskBlocksOf(noteId: String): List<NoteBlock> =
        repository.getNoteContent(noteId)?.blocks ?: emptyList()

    private suspend fun theNoteAlreadyHoldsThis(
        storedMetadata: NoteMetadataEntity,
        metadataToSave: NoteMetadataEntity,
        blocksToSave: List<NoteBlock>
    ): Boolean {
        if (blocksToSave != repository.getNoteContent(storedMetadata.noteId)?.blocks.orEmpty()) return false

        return metadataToSave.copy(
            updatedAt = storedMetadata.updatedAt,
            selfHostSyncedAt = storedMetadata.selfHostSyncedAt,
            cloudSyncedAt = storedMetadata.cloudSyncedAt
        ) == storedMetadata
    }

    override suspend fun performSave(): Boolean {
        if (_isLoading.value) return false
        val meta = currentMetadata ?: return false

        return try {
            withContext(Dispatchers.IO) {
                SyncCoordinator.mutex.withLock {
                    // Re-validate now that the lock is actually held - acquiring it can be delayed for
                    // as long as a self-host sync pass holds the same mutex, and _blocks always tracks
                    // whichever note is CURRENTLY loaded, not meta.noteId. Without this check, a save
                    // queued behind a long lock wait would write whatever note the user has since
                    // switched to into meta's note instead of its own - cross-note contamination.
                    if (currentMetadata?.noteId != meta.noteId) return@withLock false
                    val storedMetadata = repository.getNoteById(meta.noteId) ?: return@withLock false

                    val diskBlocks = diskBlocksOf(meta.noteId)
                    val reconciled = _blocks.updateAndGet { editorBlocks -> editorDiskReconciler.reconcile(editorBlocks, diskBlocks) }

                    val updatedMeta = meta.withDetailsFromEditor().copy(
                        snippet = generateSnippet(reconciled),
                        updatedAt = System.currentTimeMillis()
                    )

                    if (theNoteAlreadyHoldsThis(storedMetadata, updatedMeta, reconciled)) return@withLock true

                    currentMetadata = updatedMeta
                    _noteUpdatedAt.value = updatedMeta.updatedAt

                    repository.saveNote(updatedMeta, NoteContent(blocks = reconciled))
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

    override suspend fun performIndexing() {
        if (_isLoading.value) return
        val meta = currentMetadata ?: return
        val snapshot = _blocks.value.toList()

        withContext(Dispatchers.IO) {
            repository.indexNote(
                meta,
                NoteContent(blocks = snapshot)
            )
        }
    }

    override suspend fun spaceIdOfThisNote(): String? {
        val noteId = currentMetadata?.noteId ?: return null
        return repository.getNoteById(noteId)?.spaceId
    }

    fun toggleWordCount() {
        val previous = _showWordCount.value
        _showWordCount.value = !previous
        viewModelScope.launch { if (!performSave()) _showWordCount.value = previous }
    }

    fun loadNote(noteId: String) {
        if (currentlyLoadedNoteId == noteId) return
        currentlyLoadedNoteId = noteId
        clearUndoHistory()

        com.emberr.domain.util.eventbus.AiEventBus.activeNoteId = noteId

        autosaveJob?.cancel()
        indexingJob?.cancel()

        val previousMeta = currentMetadata
        val snapshot = _blocks.value.toList()

        val flushedMeta = previousMeta?.withDetailsFromEditor()?.copy(
            snippet = generateSnippet(snapshot),
            updatedAt = System.currentTimeMillis()
        )

        clearSelection()

        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            // Any exception below (a repository/network call throwing) must never leave _isLoading
            // stuck true - the reactive observeNoteContent collector above drops every emission while
            // it's true, so a stuck flag silently stops this note from ever picking up a background
            // sync update again until the ViewModel itself is recreated (a full app restart).
            try {
                if (flushedMeta != null) {
                    SyncCoordinator.mutex.withLock {
                        val storedMetadata = repository.getNoteById(previousMeta.noteId)
                        val reconciled = reconcileWithDisk(previousMeta.noteId, snapshot)
                        if (storedMetadata != null && !theNoteAlreadyHoldsThis(storedMetadata, flushedMeta, reconciled)) {
                            val contentToSave = NoteContent(blocks = reconciled)
                            repository.saveNote(flushedMeta, contentToSave)
                            repository.indexNote(flushedMeta, contentToSave)
                        }
                    }
                }
                editorDiskReconciler.forgetBlocksShown()

                val metadata = repository.getNoteById(noteId)
                currentMetadata = metadata
                if (metadata != null) showLoadedNote(metadata, repository.getNoteContent(noteId))
                isAiIndexDirty = false
                lastIndexedContentHash = 0
            } finally {
                _isLoading.value = false
            }

            // The reactive observeNoteContent collector drops every cache emission while _isLoading
            // was true above - if a background sync refreshed this exact note during that window, that
            // update is gone for good (StateFlow doesn't redeliver a value a collector already saw).
            // Re-read once now that the guard is open, so a sync landing mid-load isn't silently lost.
            val latestContent = repository.getNoteContent(noteId)
            if (latestContent != null) {
                val resolved = blocksReadyToShow(latestContent.blocks).withSomewhereToType()
                if (resolved != _blocks.value) {
                    _blocks.value = resolved
                }
            }
        }
    }

    private fun NoteMetadataEntity.withDetailsFromEditor(): NoteMetadataEntity {
        val now = System.currentTimeMillis()
        val withTitle = if (_noteTitle.value == title) this else copy(title = _noteTitle.value, titleUpdatedAt = now)
        val withIcon = if (_noteIcon.value == icon) withTitle else withTitle.copy(icon = _noteIcon.value, iconUpdatedAt = now)
        val withFavorite = if (_isFavorite.value == isFavorite) withIcon else withIcon.copy(isFavorite = _isFavorite.value, favoriteUpdatedAt = now)
        val withCoverImage = if (_coverImagePath.value == coverImagePath) withFavorite else {
            withFavorite.copy(coverImagePath = _coverImagePath.value, coverImageUpdatedAt = now)
        }
        return if (_showWordCount.value == showWordCount) withCoverImage else {
            withCoverImage.copy(showWordCount = _showWordCount.value, wordCountUpdatedAt = now)
        }
    }

    fun updateTitle(newTitle: String) {
        _noteTitle.value = newTitle
        scheduleAutosave()
    }

    fun updateIcon(newIcon: String?) {
        val previous = _noteIcon.value
        _noteIcon.value = newIcon
        viewModelScope.launch { if (!performSave()) _noteIcon.value = previous }
    }

    fun toggleFavorite() {
        val previous = _isFavorite.value
        _isFavorite.value = !previous
        viewModelScope.launch { if (!performSave()) _isFavorite.value = previous }
    }

    fun handleCoverImagePicked(uriString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val mediaInfo = mediaStorageHelper.copyUriToInternalStorage(uriString)
            if (mediaInfo != null) {
                val previous = _coverImagePath.value
                _coverImagePath.value = mediaInfo.localFileName
                if (!performSave()) _coverImagePath.value = previous
            }
        }
    }

    fun handleIconImagePicked(uriString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val mediaInfo = mediaStorageHelper.copyUriToInternalStorage(uriString)
            if (mediaInfo != null) {
                val previous = _noteIcon.value
                _noteIcon.value = NoteIconValue.ImageIcon(mediaInfo.localFileName).savedText
                if (!performSave()) _noteIcon.value = previous
            }
        }
    }

    fun applyPrebuiltCover(resourcePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val mediaInfo = mediaStorageHelper.saveBytesToInternalStorage(Res.readBytes(resourcePath), "png", "image/png")
            if (mediaInfo != null) {
                val previous = _coverImagePath.value
                _coverImagePath.value = mediaInfo.localFileName
                if (!performSave()) _coverImagePath.value = previous
            }
        }
    }

    fun handleCoverLinkSubmitted(address: String) {
        if (_coverLinkFetch.value?.hasFailed == false) return
        _coverLinkFetch.value = ImageLinkFetch(address, hasFailed = false)
        viewModelScope.launch {
            val mediaInfo = webImageFetcher.fetchIntoMedia(address)
            if (mediaInfo == null) {
                _coverLinkFetch.value = ImageLinkFetch(address, hasFailed = true)
                return@launch
            }
            val previous = _coverImagePath.value
            _coverImagePath.value = mediaInfo.localFileName
            if (!performSave()) _coverImagePath.value = previous
            _coverLinkFetch.value = null
        }
    }

    fun removeCoverImage() {
        val previous = _coverImagePath.value
        _coverImagePath.value = null
        viewModelScope.launch { if (!performSave()) _coverImagePath.value = previous }
    }

    /** Saves the editor's unsaved changes, then a numbered copy of the note with its reminders scheduled, and reports whether the copy was made. */
    fun duplicateNote(onDone: (isDuplicated: Boolean) -> Unit) {
        val noteId = currentMetadata?.noteId ?: return
        // Copies on the app scope so closing the note can't stop the copy halfway
        appScope.launch(Dispatchers.Main) {
            flushPendingSave()
            val isDuplicated = noteDuplicator.duplicateOne(noteId)
            onDone(isDuplicated)
        }
    }

    /** Saves the editor's unsaved changes, then moves the note into the destination folder of its space, its top level, or a note as a page, and says where it went. */
    fun moveNote(destination: NoteDestination) {
        val noteId = currentMetadata?.noteId ?: return
        // Moves on the app scope so closing the note can't stop the move halfway
        appScope.launch(Dispatchers.Main) {
            flushPendingSave()
            if (repository.moveNotesTo(listOf(noteId), destination)) showNativeToast(movedToMessage(destination))
        }
    }

    /** Lists the places in every space, the note's own first, with the notes it can go into and a few recent places to suggest, leaving out the note itself. */
    suspend fun movePlaces(): NotePlaces = loadMovePlaces(listOfNotNull(currentMetadata?.noteId))

    /** Lists the places in every space and a few recent ones to suggest, for this note or its table rows. */
    override suspend fun loadMovePlaces(noteIds: List<String>): NotePlaces =
        noteDestinationLister.loadMovePlaces(noteIds)

    /** Lists the tables of the note's space it can move into, leaving out tables shown inside it. */
    suspend fun tablesToMoveNoteTo(): List<TableDestination> {
        val noteId = currentMetadata?.noteId ?: return emptyList()
        return repository.tablesToMoveNotesTo(listOf(noteId))
    }

    /** Saves the editor's unsaved changes, then moves the note into the table as a row and says where it went. */
    fun moveNoteToTable(table: TableDestination) {
        val noteId = currentMetadata?.noteId ?: return
        // Moves on the app scope so closing the note can't stop the move halfway
        appScope.launch(Dispatchers.Main) {
            flushPendingSave()
            if (repository.moveNotesToTable(listOf(noteId), table, propertyRepository) > 0) showNativeToast(movedToTableMessage(table))
        }
    }

    /** Saves the editor's unsaved changes, then copies the note into another space and says whether it worked. */
    fun copyNoteToSpace(destination: NoteDestination) {
        val noteId = currentMetadata?.noteId ?: return
        // Copies on the app scope so closing the note can't stop the copy halfway
        appScope.launch(Dispatchers.Main) {
            flushPendingSave()
            val copyCount = copyNotesToSpace(listOf(noteId), destination)
            showNativeToast(copiedToSpaceMessage(copyCount, destination.spaceName))
        }
    }

    /** Copies the notes, or this note's table rows as pages, into another space's folder with the tags they use, and returns how many copies were made. */
    override suspend fun copyNotesToSpace(noteIds: List<String>, destination: NoteDestination): Int =
        noteDuplicator.copyToSpace(noteIds, destination)

    fun moveToTrash(onMoved: () -> Unit) {
        val editedMeta = (currentMetadata ?: return).withDetailsFromEditor()
        val trashedMeta = editedMeta.copy(trashedAt = System.currentTimeMillis())
        val snapshot = _blocks.value.toList()
        currentMetadata = trashedMeta
        discardPendingWrites()
        onMoved()

        appScope.launch(Dispatchers.IO) {
            try {
                saveNoteOfClosedEditor(trashedMeta, snapshot)
                withContext(Dispatchers.Main) { showNativeToast(movedToTrashMessage(trashedMeta.title)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                keepEditsOfNoteThatCouldNotBeTrashed(editedMeta.copy(updatedAt = System.currentTimeMillis()), snapshot)
                withContext(Dispatchers.Main) { showNativeToast(couldNotMoveToTrashMessage()) }
            }
        }
    }

    private suspend fun saveNoteOfClosedEditor(metadata: NoteMetadataEntity, blocks: List<NoteBlock>) {
        SyncCoordinator.mutex.withLock {
            val reconciled = reconcileWithDisk(metadata.noteId, blocks)
            repository.saveNote(
                metadata.copy(snippet = generateSnippet(reconciled)),
                NoteContent(blocks = reconciled)
            )
        }
    }

    private suspend fun keepEditsOfNoteThatCouldNotBeTrashed(metadata: NoteMetadataEntity, blocks: List<NoteBlock>) {
        try {
            saveNoteOfClosedEditor(metadata, blocks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun generatePlainTextExport(): String {
        val title = _noteTitle.value.ifBlank { "Untitled Note" }
        val blocks = blocksForExport()
        val body = com.emberr.domain.util.export.ExportEngine.generatePlainText(
            blocks = blocks,
            personNamesById = personNamesLinkedIn(blocks, repository::getNoteById)
        )
        return "$title\n\n$body"
    }

    /** Returns the open note with its tables, watchlists and reading lists written out as plain blocks. */
    suspend fun blocksForExport(): List<NoteBlock> =
        _blocks.value.withDatabasesAsTables(repository).withWatchlistsAndReadingListsExpanded(repository)

    suspend fun generateMarkdownExport(): String = markdownOf(blocksForExport(), attachments = emptyList(), canvasFiles = emptyList())

    suspend fun generateMarkdownFileExport(baseFileName: String): MarkdownExport {
        val blocks = blocksForExport()
        val canvases = canvasesIn(blocks)
        val attachments = MarkdownAttachments.collect(blocks, canvases)
        val canvasFiles = MarkdownAttachments.canvasFilesFor(canvases, attachments)
        return MarkdownExport(baseFileName, markdownOf(blocks, attachments, canvasFiles), attachments, canvasFiles)
    }

    private suspend fun canvasesIn(blocks: List<NoteBlock>): List<ExportedCanvas> =
        blocks.filterIsInstance<CanvasBlock>()
            .filter { !it.isDeleted }
            .map { it.canvasNoteId }
            .distinct()
            .mapNotNull { canvasNoteId ->
                val canvasNote = repository.getNoteById(canvasNoteId) ?: return@mapNotNull null
                ExportedCanvas(canvasNoteId, canvasNote.title, canvasRepository.loadCanvasIncludingDeleted(canvasNoteId))
            }

    private suspend fun markdownOf(
        blocks: List<NoteBlock>,
        attachments: List<MarkdownAttachment>,
        canvasFiles: List<MarkdownCanvasFile>
    ): String {
        val title = _noteTitle.value.ifBlank { "Untitled Note" }
        val categoryNamesById = repository.getAllCategories().first()
            .filter { !it.isDeleted }
            .associate { it.categoryId to it.name }
        val body = com.emberr.domain.util.export.ExportEngine.generateMarkdown(
            blocks = blocks,
            noteTitlesById = linkedNoteTitlesIn(blocks, repository::getNoteById),
            categoryNamesById = categoryNamesById,
            attachmentPathsByStoredName = attachments.associate { it.storedFileName to it.pathInExport },
            personNamesById = personNamesLinkedIn(blocks, repository::getNoteById),
            canvasPathsByNoteId = canvasFiles.associate { it.canvasNoteId to it.pathInExport }
        )
        return "# $title\n\n$body"
    }
}

