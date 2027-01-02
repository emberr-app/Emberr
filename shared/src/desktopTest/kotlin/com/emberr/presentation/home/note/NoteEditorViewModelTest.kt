// Checks the note editor view model: saving around changes made elsewhere, and how keys like Enter and Tab change blocks.
package com.emberr.presentation.home.note

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.dao.CalendarEventChangeDao
import com.emberr.data.local.room.dao.CalendarEventDao
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.data.local.room.dao.CanvasDao
import com.emberr.data.local.room.dao.NewItemDefaultDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.dao.SpaceDao
import com.emberr.data.local.room.dao.TaskOccurrenceChangeDao
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.data.local.room.entity.NewItemDefaultEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.canvas.CanvasRepository
import com.emberr.domain.ai.chat.ChatSessionRepository
import com.emberr.domain.calendar.NewItemDefaultsRepository
import com.emberr.domain.duplicate.NoteDuplicator
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.move.NoteDestinationLister
import com.emberr.domain.book.BookTitleSource
import com.emberr.domain.dataside.DataSide
import com.emberr.domain.movie.MovieTitleSource
import com.emberr.domain.people.PeopleRepository
import com.emberr.domain.reminders.EventReminderScheduler
import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.domain.space.ActiveSpaceStore
import com.emberr.domain.space.SpaceRepository
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.PropertyRepository
import com.emberr.domain.table.DeviceTableLayoutStore
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.media.WebImageFetcher
import com.emberr.domain.util.sync.SyncEventBus
import com.emberr.domain.util.voice.AudioRecorder
import com.emberr.presentation.shared.editor.move.BlockDropTarget
import com.emberr.presentation.shared.editor.selection.BlockTextPosition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Runs the note editor view model on a fake note repository that keeps one note in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
class NoteEditorViewModelTest {

    private val storedMetadata = MutableStateFlow(
        NoteMetadataEntity(
            noteId = "note-1",
            title = "Original title",
            folderId = null,
            isDaily = false,
            dateString = null,
            createdAt = 1_000L,
            updatedAt = 1_000L,
            filePath = ""
        )
    )
    private val metadataSavedByEditor = MutableStateFlow<NoteMetadataEntity?>(null)
    private var noteWasDeleted = false
    private var storedBlocks: List<NoteBlock> = emptyList()
    private var blocksSavedByEditor: List<NoteBlock>? = null

    @BeforeTest
    fun useTestMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun restoreMainDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun aNoteDeletedWhileItIsOpenIsNotSavedBackIntoTheActiveSpace() = runBlocking<Unit> {
        val viewModel = openedNote()
        noteWasDeleted = true

        viewModel.toggleWordCount()

        withTimeout(5_000) { viewModel.showWordCount.first { isShown -> !isShown } }
        assertNull(metadataSavedByEditor.value)
    }

    @Test
    fun renamingTheOpenNoteElsewhereShowsTheNewTitle() = runBlocking<Unit> {
        val viewModel = openedNote()

        renameNoteOutsideEditor("Renamed from home")

        withTimeout(5_000) { viewModel.noteTitle.first { it == "Renamed from home" } }
    }

    /** A sync that finishes between two key presses must not put the saved title back over the one being typed. */
    @Test
    fun aSyncWhileTheTitleIsBeingTypedKeepsTheTypedTitle() = runBlocking {
        val viewModel = openedNote()
        viewModel.updateTitle("7 - Th")

        SyncEventBus.emitSyncCompleted("note-1")
        viewModel.updateTitle("7 - The")

        val replacedTitle = withTimeoutOrNull(500) { viewModel.noteTitle.first { it != "7 - The" } }
        assertNull(replacedTitle)
    }

    @Test
    fun theEditorsNextSaveKeepsTheTitleRenamedElsewhere() = runBlocking {
        val viewModel = openedNote()
        renameNoteOutsideEditor("Renamed from home")
        withTimeout(5_000) { viewModel.noteTitle.first { it == "Renamed from home" } }

        viewModel.toggleWordCount()

        val savedMetadata = withTimeout(5_000) { metadataSavedByEditor.first { it != null } }
        assertEquals("Renamed from home", savedMetadata?.title)
    }

    @Test
    fun shiftTabCannotMoveABlockOutOfItsColumnButBringsADeeperBlockBackToTheColumn() = runBlocking {
        val viewModel = noteOpenedWith(
            ColumnsBlock(id = "row"),
            ColumnBlock(id = "left column", indentationLevel = 1),
            TextBlock(id = "base", text = "Base", indentationLevel = 2),
            TextBlock(id = "deeper", text = "Deeper", indentationLevel = 3),
            ColumnBlock(id = "right column", indentationLevel = 1),
            TextBlock(id = "right", text = "Right", indentationLevel = 2)
        )

        viewModel.setFocusedBlock("base")
        viewModel.adjustIndentation(increment = false)
        viewModel.setFocusedBlock("deeper")
        viewModel.adjustIndentation(increment = false)

        val saved = savedBlocksOf(viewModel)
        assertEquals(2, saved.single { it.id == "base" }.indentationLevel)
        assertEquals(2, saved.single { it.id == "deeper" }.indentationLevel)
    }

    @Test
    fun enterOnAnEmptyBulletAtAColumnsBaseIndentTurnsItIntoTextInsteadOfLeavingTheColumn() = runBlocking {
        val viewModel = noteOpenedWith(
            ColumnsBlock(id = "row"),
            ColumnBlock(id = "left column", indentationLevel = 1),
            TextBlock(id = "left", text = "Left", indentationLevel = 2),
            ColumnBlock(id = "right column", indentationLevel = 1),
            BulletedListBlock(id = "empty bullet", text = "", indentationLevel = 2)
        )

        viewModel.handleEnter("empty bullet", textBefore = "", textAfter = "")

        val emptyLine = savedBlocksOf(viewModel).single { it.id == "empty bullet" }
        assertEquals(TextBlock::class, emptyLine::class)
        assertEquals(2, emptyLine.indentationLevel)
    }

    /** Enter at the end of a line with lines indented under it starts a new first child, so those lines stay with their parent. */
    @Test
    fun enterOnALineWithChildrenStartsANewFirstChildInsteadOfTakingTheChildren() = runBlocking {
        val viewModel = noteOpenedWith(
            BulletedListBlock(id = "parent", text = "Plan trip"),
            BulletedListBlock(id = "child", text = "Book flight", indentationLevel = 1)
        )

        viewModel.handleEnter("parent", textBefore = "Plan trip", textAfter = "")

        val saved = savedBlocksOf(viewModel).filterNot { it.isDeleted }
        assertEquals("parent", saved[0].id)
        assertEquals(0, saved[0].indentationLevel)
        assertEquals(1, saved[1].indentationLevel)
        assertEquals("child", saved[2].id)
        assertEquals(1, saved[2].indentationLevel)
    }

    @Test
    fun columnsFromTheSlashMenuReplaceAnEmptyLineInsideAToggle() = runBlocking {
        val viewModel = noteOpenedWith(
            ToggleBlock(id = "toggle", text = "Trip"),
            TextBlock(id = "empty line", text = "", indentationLevel = 1)
        )

        viewModel.setFocusedBlock("empty line")
        viewModel.insertColumns(columnCount = 2)

        val saved = savedBlocksOf(viewModel)
        assertEquals(true, saved.single { it.id == "empty line" }.isDeleted)
        assertEquals(
            listOf("toggle:0", "columns:1", "column:2", "text:3", "column:2", "text:3", "text:0"),
            saved.filter { !it.isDeleted }.kindsWithIndent()
        )
        val firstColumnLine = saved.filter { !it.isDeleted }[3]
        assertEquals(firstColumnLine.id, viewModel.focusRequest.value?.id)
    }

    @Test
    fun backspaceAtTheStartOfTheSecondColumnsOnlyLineMergesItIntoTheFirstColumnAndUndoesTheRow() = runBlocking {
        val viewModel = noteOpenedWith(
            ColumnsBlock(id = "row"),
            ColumnBlock(id = "left column", indentationLevel = 1),
            TextBlock(id = "left", text = "Left", indentationLevel = 2),
            ColumnBlock(id = "right column", indentationLevel = 1),
            TextBlock(id = "right", text = "Right", indentationLevel = 2)
        )
        withTimeout(5_000) { viewModel.visibleBlocks.first { shown -> shown.any { it.id == "right" } } }

        val caret = viewModel.handleBackspaceAtStartOfText("right")

        val saved = savedBlocksOf(viewModel)
        assertEquals(listOf("row", "left column", "right column"), saved.filter { it.isDeleted && it !is TextBlock }.map { it.id })
        val liveBlocks = saved.filter { !it.isDeleted }
        assertEquals(listOf("text:0", "text:0"), liveBlocks.kindsWithIndent())
        assertEquals("right", liveBlocks.first().id)
        assertEquals("LeftRight", (liveBlocks.first() as TextBlock).text)
        assertEquals(BlockTextPosition("right", 4), caret?.position)
    }

    @Test
    fun aWholeRowCannotBeDroppedIntoACollapsedToggleInsideAnotherRowsColumn() = runBlocking {
        val viewModel = noteOpenedWith(
            ColumnsBlock(id = "host row"),
            ColumnBlock(id = "host left column", indentationLevel = 1),
            ToggleBlock(id = "collapsed toggle", text = "Folded", isExpanded = false, indentationLevel = 2),
            TextBlock(id = "hidden child", text = "Hidden", indentationLevel = 3),
            ColumnBlock(id = "host right column", indentationLevel = 1),
            TextBlock(id = "host right", text = "Host right", indentationLevel = 2),
            ColumnsBlock(id = "dragged row"),
            ColumnBlock(id = "dragged left column", indentationLevel = 1),
            TextBlock(id = "dragged left", text = "Dragged left", indentationLevel = 2),
            ColumnBlock(id = "dragged right column", indentationLevel = 1),
            TextBlock(id = "dragged right", text = "Dragged right", indentationLevel = 2),
            TextBlock(id = "last line", text = "")
        )

        val hasMoved = viewModel.moveBlocks(setOf("dragged left", "dragged right"), BlockDropTarget.IntoCollapsedBlock("collapsed toggle"))

        assertFalse(hasMoved)
    }

    @Test
    fun movingASelectionThatCoversAWholeRowMovesTheRowWithItsColumns() = runBlocking {
        val viewModel = noteOpenedWith(
            TextBlock(id = "above", text = "Above"),
            ColumnsBlock(id = "row"),
            ColumnBlock(id = "left column", indentationLevel = 1),
            TextBlock(id = "left", text = "Left", indentationLevel = 2),
            ColumnBlock(id = "right column", indentationLevel = 1),
            TextBlock(id = "right", text = "Right", indentationLevel = 2),
            TextBlock(id = "below", text = "Below")
        )

        viewModel.moveBlocks(setOf("left", "right"), BlockDropTarget.BetweenBlocks(afterBlockId = "below"))

        val liveBlocks = savedBlocksOf(viewModel).filter { !it.isDeleted }
        assertEquals(
            listOf("above:0", "below:0", "row:0", "left column:1", "left:2", "right column:1", "right:2"),
            liveBlocks.take(7).map { "${it.id}:${it.indentationLevel}" }
        )
    }

    @Test
    fun addingABlockBelowACollapsedToggleKeepsItsHiddenChildrenInsideTheToggle() = runBlocking {
        val viewModel = noteOpenedWith(
            ToggleBlock(id = "collapsed toggle", text = "Folded", isExpanded = false),
            TextBlock(id = "hidden child", text = "Hidden", indentationLevel = 1),
            TextBlock(id = "below", text = "Below")
        )

        viewModel.addBlockBelow("collapsed toggle")

        val knownIds = setOf("collapsed toggle", "hidden child", "below")
        val liveBlocks = savedBlocksOf(viewModel).filter { !it.isDeleted }
        assertEquals(
            listOf("collapsed toggle:0", "hidden child:1", "new:0", "below:0"),
            liveBlocks.take(4).map { "${if (it.id in knownIds) it.id else "new"}:${it.indentationLevel}" }
        )
    }

    /** A description that downloads later changes the hash, so AI chat reads the book again. */
    @Test
    fun aBookDescriptionThatArrivesLaterIsIndexedAgain() = runBlocking {
        val details = BookDetails(openLibraryId = "OL20893680W", title = "Piranesi")
        val describedDetails = details.copy(description = "A man lives alone in an endless house.")

        val hashBefore = hashOfOpenedNote(BookBlock(id = "book", details = details))
        val hashAfter = hashOfOpenedNote(BookBlock(id = "book", details = describedDetails))

        assertNotEquals(hashBefore, hashAfter)
    }

    /** Opens a note with one block and returns the hash that decides whether AI chat reads it again. */
    private suspend fun hashOfOpenedNote(block: NoteBlock): Int {
        val viewModel = noteOpenedWith(block)
        withTimeout(5_000) { viewModel.visibleBlocks.first { shown -> shown.any { it.id == block.id } } }
        return viewModel.computeBlocksHash()
    }

    private fun List<NoteBlock>.kindsWithIndent(): List<String> = map { block ->
        val kind = when (block) {
            is ColumnsBlock -> "columns"
            is ColumnBlock -> "column"
            is ToggleBlock -> "toggle"
            is TextBlock -> "text"
            else -> block::class.simpleName
        }
        "$kind:${block.indentationLevel}"
    }

    private fun noteOpenedWith(vararg blocks: NoteBlock): NoteEditorViewModel {
        storedBlocks = blocks.toList()
        return newViewModel(preloadedNote = PreloadedNote(storedMetadata.value, NoteContent(blocks = storedBlocks)))
    }

    private suspend fun savedBlocksOf(viewModel: NoteEditorViewModel): List<NoteBlock> {
        viewModel.flushPendingSave()
        return assertNotNull(blocksSavedByEditor)
    }

    /** Builds the view model with fakes that fail the test when something unexpected is used. */
    private fun newViewModel(preloadedNote: PreloadedNote? = null) = NoteEditorViewModel(
        repository = noteRepositoryBackedByStoredMetadata(),
        calendarTaskRepository = neverCalledStub<CalendarTaskRepository>(),
        propertyRepository = propertyRepositoryWithNoProperties(),
        mediaStorageHelper = neverCalledStub<MediaStorageHelper>(),
        webImageFetcher = neverCalledStub<WebImageFetcher>(),
        reminderScheduler = neverCalledStub<ReminderScheduler>(),
        audioRecorder = neverCalledStub<AudioRecorder>(),
        appScope = CoroutineScope(Job()),
        deviceTableLayoutStore = DeviceTableLayoutStore(neverCalledStub<SettingsManager>()),
        movieTitleSource = neverCalledStub<MovieTitleSource>(),
        bookTitleSource = neverCalledStub<BookTitleSource>(),
        peopleRepository = peopleRepositoryWithNobody(),
        canvasRepository = CanvasRepository(neverCalledStub<CanvasDao>(), neverCalledStub<NoteDao>()),
        noteDuplicator = noteDuplicatorNeverUsed(),
        noteDestinationLister = noteDestinationListerNeverUsed(),
        newItemDefaultsRepository = NewItemDefaultsRepository(newItemDefaultsWithNoRows(), CoroutineScope(Job())),
        preloadedNote = preloadedNote
    )

    /** Builds a NoteDestinationLister whose parts fail the test if these tests ever list the places a note can go. */
    private fun noteDestinationListerNeverUsed() = NoteDestinationLister(
        spaceRepository = SpaceRepository(
            spaceDao = neverCalledStub<SpaceDao>(),
            activeSpaceStore = ActiveSpaceStore(settingsWithNoActiveSpace()),
            noteRepository = neverCalledStub<NoteRepository>(),
            chatSessionRepository = neverCalledStub<ChatSessionRepository>(),
            dataSide = DataSide.ON_THIS_DEVICE
        ),
        noteRepository = neverCalledStub<NoteRepository>()
    )

    /** Builds settings that answer only the active space flow, which ActiveSpaceStore reads as soon as it is made. */
    private fun settingsWithNoActiveSpace(): SettingsManager =
        Proxy.newProxyInstance(SettingsManager::class.java.classLoader, arrayOf(SettingsManager::class.java)) { stub, method, arguments ->
            when (method.name) {
                "getActiveSpaceIdFlow" -> emptyFlow<String>()
                "toString" -> "stub of SettingsManager"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                else -> error("These tests do not expect SettingsManager.${method.name} to be called")
            }
        } as SettingsManager

    /** Builds a NoteDuplicator whose parts fail the test if these tests ever duplicate a note. */
    private fun noteDuplicatorNeverUsed() = NoteDuplicator(
        noteRepository = neverCalledStub<NoteRepository>(),
        propertyRepository = neverCalledStub<PropertyRepository>(),
        reminderRescheduler = ReminderRescheduler(
            clockFormatProvider = { true },
            calendarTaskDao = neverCalledStub<CalendarTaskDao>(),
            taskOccurrenceChangeDao = neverCalledStub<TaskOccurrenceChangeDao>(),
            noteDao = neverCalledStub<NoteDao>(),
            reminderScheduler = neverCalledStub<ReminderScheduler>(),
            eventReminderScheduler = EventReminderScheduler(
                clockFormatProvider = { true },
                calendarEventDao = neverCalledStub<CalendarEventDao>(),
                calendarEventChangeDao = neverCalledStub<CalendarEventChangeDao>(),
                reminderScheduler = neverCalledStub<ReminderScheduler>()
            )
        )
    )

    private suspend fun openedNote(): NoteEditorViewModel {
        val viewModel = newViewModel()
        viewModel.loadNote("note-1")
        withTimeout(5_000) { viewModel.isLoading.first { isLoading -> !isLoading } }
        return viewModel
    }

    private fun renameNoteOutsideEditor(newTitle: String) {
        val current = storedMetadata.value
        storedMetadata.value = current.copy(title = newTitle, titleUpdatedAt = current.updatedAt + 1, updatedAt = current.updatedAt + 1)
    }

    private fun noteRepositoryBackedByStoredMetadata(): NoteRepository =
        Proxy.newProxyInstance(NoteRepository::class.java.classLoader, arrayOf(NoteRepository::class.java)) { stub, method, arguments ->
            when (method.name) {
                "toString" -> "stub of NoteRepository"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                "getNoteById" -> if (noteWasDeleted) null else storedMetadata.value
                "getNoteContent" -> NoteContent(blocks = storedBlocks)
                "observeNoteMetadata" -> storedMetadata
                "saveNote" -> {
                    val savedMetadata = arguments!![0] as NoteMetadataEntity
                    storedMetadata.value = savedMetadata
                    metadataSavedByEditor.value = savedMetadata
                    blocksSavedByEditor = (arguments[1] as NoteContent).blocks
                    Unit
                }
                else ->
                    if (Flow::class.java.isAssignableFrom(method.returnType)) emptyFlow<Any>()
                    else error("These tests do not expect NoteRepository.${method.name} to be called")
            }
        } as NoteRepository

    private fun propertyRepositoryWithNoProperties(): PropertyRepository =
        Proxy.newProxyInstance(PropertyRepository::class.java.classLoader, arrayOf(PropertyRepository::class.java)) { stub, method, arguments ->
            when (method.name) {
                "toString" -> "stub of PropertyRepository"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                "getCustomProperties" -> flowOf(emptyList<CustomPropertyEntity>())
                else -> error("These tests do not expect PropertyRepository.${method.name} to be called")
            }
        } as PropertyRepository

    private fun peopleRepositoryWithNobody(): PeopleRepository =
        Proxy.newProxyInstance(PeopleRepository::class.java.classLoader, arrayOf(PeopleRepository::class.java)) { stub, method, arguments ->
            when (method.name) {
                "toString" -> "stub of PeopleRepository"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                "observePeople" -> flowOf(emptyList<NoteMetadataEntity>())
                else -> error("These tests do not expect PeopleRepository.${method.name} to be called")
            }
        } as PeopleRepository

    /** Builds defaults for new items that nobody has changed, which the repository starts reading as soon as it is made. */
    private fun newItemDefaultsWithNoRows() = object : NewItemDefaultDao {
        /** Fails the test, because these tests never change the settings. */
        override suspend fun upsert(setting: NewItemDefaultEntity): Unit = error("These tests do not expect the defaults for new items to change")

        /** No saved rows. */
        override fun observeAllSettings(): Flow<List<NewItemDefaultEntity>> = flowOf(emptyList())

        /** No saved rows. */
        override suspend fun getAllSettings(): List<NewItemDefaultEntity> = emptyList()
    }

    private inline fun <reified T : Any> neverCalledStub(): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { stub, method, arguments ->
            when (method.name) {
                "toString" -> "stub of ${T::class.simpleName}"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                else -> error("These tests do not expect ${T::class.simpleName}.${method.name} to be called")
            }
        } as T
}
