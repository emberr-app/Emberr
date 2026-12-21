// Checks database tables and their rows: cells, copies, repeated rows, search, cleanup, turning a row into a page, keeping a locked table's rows, moving a row or note into a table, copying a row to another space, and duplicating or copying a note with a table to another space.
package com.emberr.domain.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.PropertyTagEntity
import com.emberr.database.EmberrDatabase
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.HistoryDirection
import com.emberr.domain.database.LinkableDatabase
import com.emberr.domain.database.databaseNoteId
import com.emberr.domain.database.databaseSettingsBlockId
import com.emberr.domain.database.RepeatedRowToCreate
import com.emberr.domain.database.databaseCellBlockId
import com.emberr.domain.database.repeatedRowNoteId
import com.emberr.domain.database.sharedSettingsMovedOut
import com.emberr.domain.database.withoutSharedSettings
import com.emberr.domain.model.CanvasBlock
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.TextBlock
import com.emberr.domain.space.ActiveSpaceStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.move.moveNotesTo

class NoteRepositoryDatabaseRowsTest {

    private val appDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
    private val aiIndexDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { EmberrDatabase.Schema.create(it) }

    private val settings: SettingsManager = stubOf { methodName ->
        when (methodName) {
            "getActiveSpaceId" -> DEFAULT_SPACE_ID
            "getActiveSpaceIdFlow" -> flowOf(DEFAULT_SPACE_ID)
            "isAiFeaturesDisabled" -> true
            else -> error("These tests do not expect SettingsManager.$methodName to be called")
        }
    }
    private val aiSettingsThatAreNeverRead: AiSettingsRepository = stubOf { methodName ->
        error("These tests do not expect AiSettingsRepository.$methodName to be called")
    }

    private val repository = NoteRepositoryImpl(
        activeSpaceStore = ActiveSpaceStore(settings),
        noteDao = appDatabase.noteDao(),
        folderDao = appDatabase.folderDao(),
        blockDao = appDatabase.blockDao(),
        noteIndexer = NoteIndexer(lazyOf(EmberrDatabase(aiIndexDriver)), LocalAiEngine(aiSettingsThatAreNeverRead), settings),
        calendarTaskDao = appDatabase.calendarTaskDao(),
        taskOccurrenceChangeDao = appDatabase.taskOccurrenceChangeDao(),
        calendarEventRepository = calendarEventRepositoryWithoutReminders(appDatabase),
        imageBlockDao = appDatabase.imageBlockDao(),
        documentBlockDao = appDatabase.documentBlockDao(),
        bookmarkBlockDao = appDatabase.bookmarkBlockDao(),
        categoryDao = appDatabase.categoryDao(),
        selfHostDeletedNoteDao = appDatabase.selfHostDeletedNoteDao(),
        mediaReferenceDao = appDatabase.mediaReferenceDao(),
        canvasDao = appDatabase.canvasDao(),
        movieBlockDao = appDatabase.movieBlockDao()
    )

    private val propertyRepository = PropertyRepositoryImpl(
        noteRepository = repository,
        activeSpaceStore = ActiveSpaceStore(settings),
        noteDao = appDatabase.noteDao(),
        blockDao = appDatabase.blockDao(),
        propertyTagDao = appDatabase.propertyTagDao(),
        customPropertyDao = appDatabase.customPropertyDao()
    )

    private val noteSearchRepository = NoteSearchRepositoryImpl(
        activeSpaceStore = ActiveSpaceStore(settings),
        noteDao = appDatabase.noteDao(),
        blockDao = appDatabase.blockDao(),
        canvasDao = appDatabase.canvasDao()
    )

    private val nameColumn = DatabaseColumnTarget.Property(PropertyType.NAME)
    private val statusColumn = DatabaseColumnTarget.Property(PropertyType.STATUS)
    private val days = DatabaseBlock(id = "days-block", databaseId = "days", title = "Days", columns = listOf(nameColumn), updatedAt = 1L)
    private val daysWithStatus = days.copy(columns = listOf(nameColumn, statusColumn))
    private val linkedDays = DatabaseBlock(id = "linked-days-block", databaseId = "days", isLinkedDatabase = true, updatedAt = 1L)

    @AfterTest
    fun closeDatabases() {
        appDatabase.close()
        aiIndexDriver.close()
    }

    private inline fun <reified T : Any> stubOf(crossinline answer: (methodName: String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { stub, method, arguments ->
            when (method.name) {
                "toString" -> "stub of ${T::class.simpleName}"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                else -> answer(method.name)
            }
        } as T

    private fun waitForTheClockToTick() {
        val startMillis = System.currentTimeMillis()
        while (System.currentTimeMillis() == startMillis) Thread.onSpinWait()
    }

    private suspend fun rowsOf(databaseId: String): List<DatabaseRow> =
        repository.observeDatabaseRows(databaseId).first().sortedBy { it.createdAt }

    private fun note(
        noteId: String,
        title: String,
        databaseId: String? = null,
        createdAt: Long = 1L,
        trashedAt: Long? = null,
        isTemplate: Boolean = false
    ) = NoteMetadataEntity(
        noteId = noteId,
        title = title,
        folderId = null,
        isDaily = false,
        dateString = null,
        createdAt = createdAt,
        updatedAt = createdAt,
        filePath = "",
        trashedAt = trashedAt,
        isSubNote = databaseId != null,
        isTemplate = isTemplate,
        databaseId = databaseId
    )

    private suspend fun saveNote(metadata: NoteMetadataEntity, vararg blocks: NoteBlock) {
        repository.saveNote(metadata, NoteContent(blocks = blocks.toList()))
    }

    private suspend fun saveRow(
        rowNoteId: String,
        databaseId: String,
        title: String,
        name: String,
        createdAt: Long = 1L,
        trashedAt: Long? = null
    ) {
        val nameCell = PropertyBlock(
            id = databaseCellBlockId(nameColumn, rowNoteId),
            propertyType = PropertyType.NAME,
            text = name,
            updatedAt = 1L
        )
        saveNote(note(rowNoteId, title, databaseId, createdAt, trashedAt), nameCell)
    }

    @Test
    fun writingTheSameCellValueAgainIsNotAChange() = runTest {
        val rowNoteId = repository.createDatabaseRow(days).rowNoteId
        waitForTheClockToTick()
        repository.updateDatabaseCell(days, rowNoteId, nameColumn) { it.copy(text = "Gym") }

        val secondChange = repository.updateDatabaseCell(days, rowNoteId, nameColumn) { it.copy(text = "Gym") }

        assertNull(secondChange)
    }

    @Test
    fun undoingARemovedColumnBringsBackItsValuesAndRedoRemovesThemAgain() = runTest {
        val rowNoteId = repository.createDatabaseRow(daysWithStatus).rowNoteId
        waitForTheClockToTick()
        repository.updateDatabaseCell(daysWithStatus, rowNoteId, statusColumn) { it.copy(tags = listOf("Done")) }
        val removal = repository.removeDatabaseColumnFromRows("days", statusColumn)

        repository.applyDatabaseRowChanges(removal, HistoryDirection.UNDO)
        val statusAfterUndo = rowsOf("days").single().cell(statusColumn)?.tags
        repository.applyDatabaseRowChanges(removal, HistoryDirection.REDO)
        val statusAfterRedo = rowsOf("days").single().cell(statusColumn)

        assertEquals(listOf("Done"), statusAfterUndo)
        assertNull(statusAfterRedo)
    }

    @Test
    fun aNoteMadeFromATemplateGetsItsOwnCopyOfTheLiveRowsInTheSameOrder() = runTest {
        saveRow("tuesday", "days", title = "Tuesday", name = "Rest", createdAt = 20L)
        saveRow("monday", "days", title = "Monday", name = "Gym", createdAt = 10L)
        saveRow("old", "days", title = "Old", name = "Gone", createdAt = 5L, trashedAt = 30L)

        val copiedContent = repository.copyDatabasesIn(NoteContent(blocks = listOf(days)))
        val copiedDatabaseId = (copiedContent.blocks.single() as DatabaseBlock).databaseId
        val copiedRows = rowsOf(copiedDatabaseId)

        assertNotEquals("days", copiedDatabaseId)
        assertEquals(listOf("Monday", "Tuesday"), copiedRows.map { it.title })
        assertEquals(listOf("Gym", "Rest"), copiedRows.map { it.cell(nameColumn)?.text })
        assertTrue(copiedRows.none { it.noteId in setOf("monday", "tuesday", "old") })
    }

    @Test
    fun editingACopiedRowLeavesTheTemplateRowAndOtherCopiesAlone() = runTest {
        saveRow("monday", "days", title = "Monday", name = "Gym")
        val firstCopyId = (repository.copyDatabasesIn(NoteContent(blocks = listOf(days))).blocks.single() as DatabaseBlock).databaseId
        val secondCopyId = (repository.copyDatabasesIn(NoteContent(blocks = listOf(days))).blocks.single() as DatabaseBlock).databaseId
        val firstCopyRowId = rowsOf(firstCopyId).single().noteId

        repository.updateDatabaseCell(days.copy(databaseId = firstCopyId), firstCopyRowId, nameColumn) { it.copy(text = "Swim") }

        assertNotEquals(firstCopyId, secondCopyId)
        assertEquals("Swim", rowsOf(firstCopyId).single().cell(nameColumn)?.text)
        assertEquals("Gym", rowsOf(secondCopyId).single().cell(nameColumn)?.text)
        assertEquals("Gym", rowsOf("days").single().cell(nameColumn)?.text)
    }

    @Test
    fun aRepeatedRowIsMadeOnceFromItsTemplateWithTheSameIdsOnEveryDevice() = runTest {
        val templateBody = TextBlock(id = "template-body", text = "How did today go?", updatedAt = 1L)
        saveNote(note("daily-log", "Daily Log", isTemplate = true), templateBody)
        val rowToCreate = RepeatedRowToCreate(
            rowNoteId = repeatedRowNoteId("days", "daily-log", LocalDate(2026, 10, 4)),
            templateNoteId = "daily-log",
            date = LocalDate(2026, 10, 4)
        )

        val createdFirstTime = repository.createRepeatedDatabaseRow(days, rowToCreate)
        val createdSecondTime = repository.createRepeatedDatabaseRow(days, rowToCreate)

        val row = rowsOf("days").single()
        val rowBody = repository.getNoteContent(row.noteId)?.blocks.orEmpty().filterIsInstance<TextBlock>().single()
        assertEquals(true, createdFirstTime)
        assertEquals(false, createdSecondTime)
        assertEquals("repeat-days-daily-log-2026-10-04", row.noteId)
        assertEquals("Daily Log Oct 4, 2026", row.title)
        assertEquals("repeat-days-daily-log-2026-10-04-template-body", rowBody.id)
        assertEquals("How did today go?", rowBody.text)
    }

    @Test
    fun aRepeatedRowIsNotMadeAgainAfterItWasDeletedOrWhenTheTemplateIsGone() = runTest {
        saveNote(note("daily-log", "Daily Log", isTemplate = true))
        val today = LocalDate(2026, 10, 4)
        val rowToCreate = RepeatedRowToCreate(repeatedRowNoteId("days", "daily-log", today), "daily-log", today)
        repository.createRepeatedDatabaseRow(days, rowToCreate)
        repository.trashDatabaseRow(rowToCreate.rowNoteId)

        val madeAgain = repository.createRepeatedDatabaseRow(days, rowToCreate)
        val madeFromMissingTemplate = repository.createRepeatedDatabaseRow(
            days,
            RepeatedRowToCreate(repeatedRowNoteId("days", "gone", today), "gone", today)
        )

        assertEquals(false, madeAgain)
        assertEquals(false, madeFromMissingTemplate)
        assertEquals(emptyList(), rowsOf("days"))
    }

    @Test
    fun searchFindsARowByItsTitleOrCellsAndNamesTheNoteThatShowsItsTable() = runTest {
        saveNote(note("week-plan", "Week plan"), days)
        saveRow("monday", "days", title = "Monday", name = "Gym at seven")

        val titleResults = noteSearchRepository.searchNoteTitlesAndSnippets("Monday")
        val contentResults = noteSearchRepository.searchNotes("Gym at seven")

        assertEquals(listOf("monday" to "Week plan"), titleResults.map { it.note.noteId to it.parentTitle })
        assertEquals(listOf("monday" to "Week plan"), contentResults.map { it.note.noteId to it.parentTitle })
    }

    @Test
    fun trashedRowsAreLabelledWithTheirNoteEvenWhenThatNoteIsTrashedOrATemplate() = runTest {
        val templateTable = days.copy(id = "template-block", databaseId = "template-days")
        saveNote(note("week-plan", "Week plan", trashedAt = 50L), days)
        saveNote(note("template", "Week template", isTemplate = true), templateTable)
        saveRow("monday", "days", title = "Monday", name = "Gym", trashedAt = 60L)
        saveRow("template-monday", "template-days", title = "Monday", name = "Gym", trashedAt = 60L)
        saveNote(note("plain", "Shopping", trashedAt = 70L))
        val trashedNotes = listOf("monday", "template-monday", "plain").mapNotNull { repository.getNoteById(it) }

        val parentTitles = noteSearchRepository.parentTitlesOfSubNotes(trashedNotes)

        assertEquals(mapOf("monday" to "Week plan", "template-monday" to "Week template"), parentTitles)
    }

    @Test
    fun searchLeavesOutRowsWhoseTableIsOnlyInATemplateOrNowhere() = runTest {
        val templateTable = days.copy(id = "template-block", databaseId = "template-days")
        saveNote(note("template", "Week template", isTemplate = true), templateTable)
        saveRow("template-monday", "template-days", title = "Monday", name = "Gym")
        saveRow("orphan-monday", "nowhere", title = "Monday", name = "Gym")

        val results = noteSearchRepository.searchNotes("Monday")

        assertEquals(emptyList(), results.map { it.note.noteId })
    }

    private suspend fun statusOptionNames(): List<String> = propertyRepository.getPropertyTags("STATUS").first().map { it.name }

    private suspend fun settingsOf(databaseId: String): DatabaseBlock? = repository.observeDatabaseSettings(databaseId).first()

    @Test
    fun aDatabaseFromBeforeTheHiddenNoteGetsOneWithTheSettingsItHad() = runTest {
        saveNote(note("week-plan", "Week plan"), days)

        val settings = settingsOf("days")

        assertEquals("Days", settings?.title)
        assertEquals(listOf(nameColumn), settings?.columns)
        assertEquals(databaseSettingsBlockId("days"), settings?.id)
    }

    @Test
    fun movingTheSettingsOutOfOldDatabasesHappensOnceForEveryDatabase() = runTest {
        saveNote(note("week-plan", "Week plan"), days)
        saveNote(note("dashboard", "Dashboard"), linkedDays)

        repository.createMissingDatabaseNotes()
        repository.createMissingDatabaseNotes()

        assertEquals("Days", settingsOf("days")?.title)
        assertEquals(listOf(databaseSettingsBlockId("days")), repository.getNoteContent(databaseNoteId("days"))?.blocks?.map { it.id })
    }

    @Test
    fun theHiddenDatabaseNoteNeverShowsUpInSearchOrTheLinkToNoteList() = runTest {
        repository.createDatabase("films")
        repository.changeDatabaseSettings("films") { it.copy(title = "Films", updatedAt = 5L) }

        val titleResults = noteSearchRepository.searchNoteTitlesAndSnippets("Films")
        val contentResults = noteSearchRepository.searchNotes("Films")
        val linkableNotes = repository.getAllLinkableNotes().first()

        assertEquals(emptyList(), titleResults)
        assertEquals(emptyList(), contentResults)
        assertTrue(linkableNotes.none { it.noteId == databaseNoteId("films") })
    }

    @Test
    fun searchingADatabasesTitleFindsEveryLiveNoteThatShowsIt() = runTest {
        saveNote(note("week-plan", "Week plan"), days)
        saveNote(note("dashboard", "Dashboard"), linkedDays)
        saveNote(note("old", "Old", trashedAt = 5L), linkedDays.copy(id = "trashed-view"))
        repository.createMissingDatabaseNotes()

        val results = noteSearchRepository.searchNotes("Days")

        assertEquals(setOf("week-plan", "dashboard"), results.map { it.note.noteId }.toSet())
        assertTrue(results.all { it.matchedText == "Days" })
    }

    @Test
    fun onlyDatabasesShownInLiveNotesCanBeLinked() = runTest {
        saveNote(note("week-plan", "Week plan"), days)
        repository.createMissingDatabaseNotes()
        saveNote(note("old", "Old", trashedAt = 5L), days.copy(id = "trashed-block", databaseId = "trashed-days"))
        saveNote(note("template", "Week template", isTemplate = true), days.copy(id = "template-block", databaseId = "template-days"))

        val linkable = repository.getLinkableDatabases()

        assertEquals(listOf(LinkableDatabase(databaseId = "days", title = "Days", noteTitle = "Week plan")), linkable)
    }

    @Test
    fun copyingALinkedDatabaseKeepsItShowingTheSameRows() = runTest {
        saveRow("monday", "days", title = "Monday", name = "Gym")

        val copiedLink = repository.copyDatabasesIn(NoteContent(blocks = listOf(linkedDays))).blocks.single() as DatabaseBlock

        assertEquals(linkedDays, copiedLink)
        assertEquals(listOf("monday"), rowsOf("days").map { it.noteId })
    }

    @Test
    fun copyingADatabaseCopiesItsRowsAndItsSharedSettings() = runTest {
        saveNote(note("template", "Week template", isTemplate = true), days)
        saveRow("monday", "days", title = "Monday", name = "Gym")

        val copiedBlocks = repository.copyDatabasesIn(NoteContent(blocks = listOf(linkedDays, days))).blocks.map { it as DatabaseBlock }
        val (copiedLink, copiedView) = copiedBlocks

        assertNotEquals("days", copiedView.databaseId)
        assertEquals(copiedView.databaseId, copiedLink.databaseId)
        assertEquals(listOf("Monday"), rowsOf(copiedView.databaseId).map { it.title })
        assertEquals("Days", settingsOf(copiedView.databaseId)?.title)
    }

    /** A duplicated note gets a numbered title and its own table, so editing the copy's rows leaves the original's alone. */
    @Test
    fun aDuplicatedNoteGetsItsOwnTableSoEditingTheCopyLeavesTheOriginalAlone() = runTest {
        saveNote(note("week", "Week"), days)
        saveRow("monday", "days", title = "Monday", name = "Gym")

        val copyNoteId = repository.duplicateNote("week")!!
        val copiedTable = repository.getNoteContent(copyNoteId)!!.blocks.filterIsInstance<DatabaseBlock>().single()
        val copiedRowId = rowsOf(copiedTable.databaseId).single().noteId
        repository.updateDatabaseCell(days.copy(databaseId = copiedTable.databaseId), copiedRowId, nameColumn) { it.copy(text = "Swim") }

        assertEquals("Week (1)", repository.getNoteById(copyNoteId)?.title)
        assertNotEquals("days", copiedTable.databaseId)
        assertEquals("Gym", rowsOf("days").single().cell(nameColumn)?.text)
    }

    @Test
    fun aNoteCopiedToAnotherSpaceBringsItsTableRowsThereAndLeavesTheOriginalAlone() = runTest {
        saveNote(note("week", "Week"), days)
        saveRow("monday", "days", title = "Monday", name = "Gym")

        val copyNoteId = repository.copyNoteToSpace("week", "work", folderId = null)!!
        val copiedTable = repository.getNoteContent(copyNoteId)!!.blocks.filterIsInstance<DatabaseBlock>().single()
        val copiedRowId = rowsOf(copiedTable.databaseId).single().noteId

        assertEquals("Week", repository.getNoteById(copyNoteId)?.title)
        assertEquals("work", repository.getNoteById(copyNoteId)?.spaceId)
        assertEquals("work", repository.getNoteById(copiedRowId)?.spaceId)
        assertEquals(DEFAULT_SPACE_ID, repository.getNoteById("monday")?.spaceId)
    }

    @Test
    fun aRowCopiedToAnotherSpaceArrivesAsAPageInTheChosenFolderWithItsCellsAndStaysInItsTable() = runTest {
        saveNote(note("week", "Week"), days)
        saveRow("monday", "days", title = "Monday", name = "Gym")

        val copyNoteId = repository.copyNoteToSpace("monday", "work", folderId = "errands")!!
        val copy = repository.getNoteById(copyNoteId)
        val copiedCells = repository.getNoteContent(copyNoteId)!!.blocks.filterIsInstance<PropertyBlock>()

        assertEquals("work", copy?.spaceId)
        assertEquals("errands", copy?.folderId)
        assertNull(copy?.databaseId)
        assertEquals(false, copy?.isSubNote)
        assertEquals(listOf("Gym"), copiedCells.map { cell -> cell.text })
        assertEquals(listOf("monday"), rowsOf("days").map { row -> row.noteId })
    }

    @Test
    fun copyingToAnotherSpaceAddsTheTagsItLacksWithTheirColorsAndKeepsItsOwnColors() = runTest {
        saveNote(note("week", "Week"), daysWithStatus.withoutSharedSettings())
        saveNote(tableSettingsNote("days"), daysWithStatus.sharedSettingsMovedOut())
        appDatabase.propertyTagDao().insertOrUpdateTag(statusTag("done-here", "Done", DEFAULT_SPACE_ID, colorName = "green"))
        appDatabase.propertyTagDao().insertOrUpdateTag(statusTag("doing-here", "Doing", DEFAULT_SPACE_ID, colorName = "blue"))
        appDatabase.propertyTagDao().insertOrUpdateTag(statusTag("done-there", "Done", "work", colorName = "red"))

        propertyRepository.copyMissingTagsToSpace("week", "work")

        val colorsInWork = appDatabase.propertyTagDao().getAllTagsOnce("work").associate { tag -> tag.name to tag.colorName }
        assertEquals(mapOf("Done" to "red", "Doing" to "blue"), colorsInWork)
    }

    /** A row moved to a folder becomes a page there, leaving its table and keeping its cells as the page's properties. */
    @Test
    fun aRowTurnedIntoAPageLeavesItsTableAndKeepsItsCellsInTheChosenFolder() = runTest {
        saveNote(note("week", "Week"), days)
        saveRow("monday", "days", title = "Monday", name = "Gym")

        val errands = NoteDestination(DEFAULT_SPACE_ID, spaceName = "Personal", folderId = "errands", folderName = "Errands")
        val isTurned = repository.moveNotesTo(listOf("monday"), errands)
        val page = repository.getNoteById("monday")
        val pageCells = repository.getNoteContent("monday")!!.blocks.filterIsInstance<PropertyBlock>()

        assertTrue(isTurned)
        assertTrue(rowsOf("days").isEmpty())
        assertEquals("errands", page?.folderId)
        assertNull(page?.databaseId)
        assertEquals(false, page?.isSubNote)
        assertEquals(listOf("Gym"), pageCells.map { cell -> cell.text })
    }

    @Test
    fun aRowOfALockedTableStaysInItsTable() = runTest {
        saveNote(note("week", "Week"), days)
        saveRow("monday", "days", title = "Monday", name = "Gym")
        repository.createMissingDatabaseNotes()
        repository.changeDatabaseSettings("days") { it.copy(isLocked = true, updatedAt = 5L) }

        val errands = NoteDestination(DEFAULT_SPACE_ID, spaceName = "Personal", folderId = "errands", folderName = "Errands")
        val isMoved = repository.moveNotesTo(listOf("monday"), errands)

        assertFalse(isMoved)
        assertEquals("days", repository.getNoteById("monday")?.databaseId)
    }

    @Test
    fun aRowMovedToAnotherTableLeavesItsTableAndKeepsItsValueInAColumnAddedToTheTarget() = runTest {
        val tasks = DatabaseBlock(id = "tasks-block", databaseId = "tasks", title = "Tasks", columns = listOf(statusColumn), updatedAt = 1L)
        saveNote(note("week", "Week"), days)
        saveNote(note("work", "Work"), tasks)
        saveRow("monday", "days", title = "Monday", name = "Gym")
        repository.createMissingDatabaseNotes()

        val tagPoolCopies = repository.moveNoteToTable("monday", "tasks")

        assertEquals(emptyList(), tagPoolCopies)
        assertTrue(rowsOf("days").isEmpty())
        assertEquals("Gym", rowsOf("tasks").single().cellsByColumn[nameColumn]?.text)
        assertTrue(settingsOf("tasks")?.columns.orEmpty().contains(nameColumn))
    }

    @Test
    fun aNoteMovedIntoATableBecomesARowThatKeepsItsPropertyValue() = runTest {
        val phone = PropertyBlock(id = "phone-property", propertyType = PropertyType.PHONE, text = "555", updatedAt = 1L)
        saveNote(note("week", "Week"), days)
        saveNote(note("plumber", "Plumber").copy(folderId = "errands"), phone)
        repository.createMissingDatabaseNotes()

        repository.moveNoteToTable("plumber", "days")
        val row = repository.getNoteById("plumber")
        val phoneColumn = DatabaseColumnTarget.Property(PropertyType.PHONE)

        assertEquals("days", row?.databaseId)
        assertEquals(true, row?.isSubNote)
        assertNull(row?.folderId)
        assertEquals("555", rowsOf("days").single().cellsByColumn[phoneColumn]?.text)
        assertTrue(settingsOf("days")?.columns.orEmpty().contains(phoneColumn))
    }

    @Test
    fun deletingTheNoteOfTheFirstViewKeepsTheDatabaseWhileALinkStillShowsIt() = runTest {
        saveNote(note("week-plan", "Week plan"), days)
        saveNote(note("dashboard", "Dashboard"), linkedDays)
        saveRow("monday", "days", title = "Monday", name = "Gym")
        repository.createMissingDatabaseNotes()

        repository.deleteNote("week-plan", "")

        assertEquals(listOf("monday"), rowsOf("days").map { it.noteId })
        assertEquals("Days", settingsOf("days")?.title)
        assertEquals(listOf(databaseSettingsBlockId("days")), repository.getNoteContent(databaseNoteId("days"))?.blocks?.map { it.id })
    }

    @Test
    fun deletingTheLastNoteThatShowsADatabaseKeepsItsDataForNowAndParksTheViewAsDeleted() = runTest {
        saveNote(note("week-plan", "Week plan"), days)
        saveRow("monday", "days", title = "Monday", name = "Gym")
        repository.createMissingDatabaseNotes()

        repository.deleteNote("week-plan", "")
        val parkedView = repository.getNoteContent(databaseNoteId("days"))?.blocks?.firstOrNull { it.id == days.id }

        assertEquals(listOf("monday"), rowsOf("days").map { it.noteId })
        assertEquals("Days", settingsOf("days")?.title)
        assertEquals(true, parkedView?.isDeleted)
        assertTrue((parkedView?.updatedAt ?: 0L) > days.updatedAt)
    }

    @Test
    fun aParkedViewDoesNotCountAsShowingTheDatabase() = runTest {
        saveNote(note("week-plan", "Week plan"), days)
        repository.createMissingDatabaseNotes()
        repository.deleteNote("week-plan", "")

        assertEquals(emptyList(), repository.getLinkableDatabases())
    }

    /** Builds the hidden note that holds a table's shared settings, such as its columns. */
    private fun tableSettingsNote(databaseId: String) =
        note(databaseNoteId(databaseId), "").copy(isSubNote = true, kind = NoteKind.DATABASE)

    /** Builds a saved Status tag with a color in one space. */
    private fun statusTag(tagId: String, name: String, spaceId: String, colorName: String) = PropertyTagEntity(
        tagId = tagId,
        propertyKey = PropertyType.STATUS.name,
        name = name,
        createdAt = 1L,
        updatedAt = 1L,
        spaceId = spaceId,
        colorName = colorName
    )

    private fun embeddedCanvasNote(canvasNoteId: String) = note(canvasNoteId, "").copy(isSubNote = true, kind = NoteKind.CANVAS)

    private fun canvasBlock(id: String, canvasNoteId: String) = CanvasBlock(id = id, canvasNoteId = canvasNoteId, updatedAt = 1L)

    @Test
    fun deletingTheLastNoteThatShowsAnEmbeddedCanvasKeepsItForNowAndParksTheBlockAsDeleted() = runTest {
        saveNote(embeddedCanvasNote("canvas-1"))
        saveNote(note("sketches", "Sketches"), canvasBlock("canvas-block", "canvas-1"))

        repository.deleteNote("sketches", "")
        val parkedBlock = repository.getNoteContent("canvas-1")?.blocks?.singleOrNull()

        assertTrue(repository.getNoteById("canvas-1") != null)
        assertEquals("canvas-block", parkedBlock?.id)
        assertEquals(true, parkedBlock?.isDeleted)
    }

    @Test
    fun deletingANoteWhileAnotherNoteStillShowsTheCanvasLeavesTheCanvasAlone() = runTest {
        saveNote(embeddedCanvasNote("canvas-1"))
        saveNote(note("sketches", "Sketches"), canvasBlock("canvas-block", "canvas-1"))
        saveNote(note("board", "Board"), canvasBlock("other-canvas-block", "canvas-1"))

        repository.deleteNote("sketches", "")

        assertTrue(repository.getNoteById("canvas-1") != null)
        assertEquals(emptyList(), repository.getNoteContent("canvas-1")?.blocks.orEmpty())
    }
}
