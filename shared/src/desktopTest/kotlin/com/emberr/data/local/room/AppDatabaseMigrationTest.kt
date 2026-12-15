// Checks that each database migration keeps existing data.
package com.emberr.data.local.room

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.domain.blockposition.isUsablePosition
import com.emberr.domain.selfhost.merge.NoteMergeHelper
import com.emberr.domain.selfhost.sync.serverAlreadyHasMergedNote
import com.emberr.domain.selfhost.translation.NoteJsonParser
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppDatabaseMigrationTest {

    private val schemaDirectory = Path.of("schemas")
    private val workingDirectory = Files.createTempDirectory("emberr-database-migration")

    @AfterTest
    fun deleteWorkingDirectory() {
        workingDirectory.toFile().deleteRecursively()
    }

    @Test
    fun everyExportedSchemaUpgradesToTheNewestOne() {
        val exportedVersions = exportedSchemaVersions()
        assertTrue(exportedVersions.isNotEmpty(), "No exported schemas in ${schemaDirectory.toAbsolutePath()}")
        val newestVersion = exportedVersions.max()

        exportedVersions.forEach { oldVersion ->
            val migrationTestHelper = MigrationTestHelper(
                schemaDirectoryPath = schemaDirectory,
                databasePath = workingDirectory.resolve("upgraded-from-$oldVersion.db"),
                driver = BundledSQLiteDriver(),
                databaseClass = AppDatabase::class
            )
            migrationTestHelper.createDatabase(oldVersion).close()
            migrationTestHelper.runMigrationsAndValidate(newestVersion, listOf(GiveBlocksPositionsMigration, SeparateCalendarEventsFromTasksMigration)).close()
        }
    }

    @Test
    fun upgradingToVersion7KeepsCalendarTasksAndLeavesThemWithoutPeople() {
        val migrationTestHelper = migrationTestHelperFor("calendar-tasks.db")
        migrationTestHelper.createDatabase(6).apply {
            execSQL(
                "INSERT INTO calendar_tasks (blockId, noteId, text, isChecked, targetDate, sourceType, spaceId) " +
                    "VALUES ('event-1', 'note-1', 'Lunch', 0, '2026-11-02', 'NOTE', 'default')"
            )
            close()
        }

        val upgraded = migrationTestHelper.runMigrationsAndValidate(7, emptyList())

        assertEquals("Lunch", upgraded.textInFirstRow("SELECT text FROM calendar_tasks WHERE blockId = 'event-1'"))
        assertEquals("missing", upgraded.textInFirstRow("SELECT IFNULL(personNoteIds, 'missing') FROM calendar_tasks WHERE blockId = 'event-1'"))
        upgraded.close()
    }

    @Test
    fun upgradingToVersion7TurnsOnlyAccountNotesWithALivePersonDetailIntoPeople() {
        val migrationTestHelper = migrationTestHelperFor("person-notes.db")
        val personDetailJson = """{"type":"person_detail","id":"detail","kind":"PHONE","value":"+1 617 555 0142"}"""
        migrationTestHelper.createDatabase(6).apply {
            insertNote(noteId = "person", spaceId = "account")
            insertBlock(blockId = "person-detail", noteId = "person", blockDataJson = personDetailJson, isDeleted = false)
            insertNote(noteId = "deleted-detail-only", spaceId = "account")
            insertBlock(blockId = "deleted-detail", noteId = "deleted-detail-only", blockDataJson = personDetailJson, isDeleted = true)
            insertNote(noteId = "other-space", spaceId = "default")
            insertBlock(blockId = "other-space-detail", noteId = "other-space", blockDataJson = personDetailJson, isDeleted = false)
            close()
        }

        val upgraded = migrationTestHelper.runMigrationsAndValidate(7, emptyList())

        assertEquals("PERSON", upgraded.textInFirstRow("SELECT kind FROM notes_metadata WHERE noteId = 'person'"))
        assertEquals("NOTE", upgraded.textInFirstRow("SELECT kind FROM notes_metadata WHERE noteId = 'deleted-detail-only'"))
        assertEquals("NOTE", upgraded.textInFirstRow("SELECT kind FROM notes_metadata WHERE noteId = 'other-space'"))
        upgraded.close()
    }

    @Test
    fun upgradingToVersion8KeepsNotesAndCloudRecordsAndAddsAnEmptyMediaLockTable() {
        val migrationTestHelper = migrationTestHelperFor("cloud-media-locks.db")
        migrationTestHelper.createDatabase(7).apply {
            insertNote(noteId = "note-1", spaceId = "default")
            execSQL(
                "INSERT INTO cloud_items (spaceRef, itemId, itemType, localId, parentId, encryptedKey, encryptedKeyNonce, " +
                    "revision, syncedUpdatedAt, isDeleted) VALUES (7, 'note-1', 'NOTE', 'note-1', 'default', 'a2V5', 'bm9uY2U=', 12, 1, 0)"
            )
            close()
        }

        val upgraded = migrationTestHelper.runMigrationsAndValidate(8, emptyList())

        assertEquals("Maya", upgraded.textInFirstRow("SELECT title FROM notes_metadata WHERE noteId = 'note-1'"))
        assertEquals("12", upgraded.textInFirstRow("SELECT revision FROM cloud_items WHERE itemId = 'note-1'"))
        assertEquals("0", upgraded.textInFirstRow("SELECT COUNT(*) FROM cloud_media_locks"))
        upgraded.execSQL(
            "INSERT INTO cloud_media_locks (spaceRef, mediaId, noteId, encryptedKey, encryptedKeyNonce, revision, isDeleted) " +
                "VALUES (7, 'media_00', 'note-1', NULL, NULL, 13, 1)"
        )
        assertEquals("13", upgraded.textInFirstRow("SELECT revision FROM cloud_media_locks WHERE noteId = 'note-1'"))
        upgraded.close()
    }

    @Test
    fun upgradingToVersion9CopiesTextOfFullySyncedNotesIntoBaseCopies() {
        val migrationTestHelper = migrationTestHelperFor("block-merge-bases.db")
        val textJson = """{"type":"text","id":"paragraph","text":"Buy milk"}"""
        val databaseJson = """{"type":"database","id":"table","databaseId":"days"}"""
        migrationTestHelper.createDatabase(8).apply {
            insertNote(noteId = "synced", spaceId = "default", updatedAt = 5, selfHostSyncedAt = 5)
            insertBlock(blockId = "paragraph", noteId = "synced", blockDataJson = textJson, isDeleted = false)
            insertBlock(blockId = "table", noteId = "synced", blockDataJson = databaseJson, isDeleted = false)
            insertNote(noteId = "edited-since-sync", spaceId = "default", updatedAt = 9, selfHostSyncedAt = 5)
            insertBlock(blockId = "unsent", noteId = "edited-since-sync", blockDataJson = textJson, isDeleted = false)
            close()
        }

        val upgraded = migrationTestHelper.runMigrationsAndValidate(9, emptyList())

        assertEquals("paragraph", upgraded.textInFirstRow("SELECT GROUP_CONCAT(blockId) FROM block_merge_bases"))
        upgraded.close()
    }

    @Test
    fun upgradingToVersion10GivesEveryBlockAPositionThatKeepsItsNotesOrder() {
        val migrationTestHelper = migrationTestHelperFor("block-positions.db")
        migrationTestHelper.createDatabase(9).apply {
            insertNote(noteId = "groceries", spaceId = "default")
            insertBlock(blockId = "milk", noteId = "groceries", blockDataJson = "{}", isDeleted = false, displayOrder = 1)
            insertBlock(blockId = "bread", noteId = "groceries", blockDataJson = "{}", isDeleted = false, displayOrder = 0)
            insertBlock(blockId = "eggs", noteId = "groceries", blockDataJson = "{}", isDeleted = true, displayOrder = 2)
            insertNote(noteId = "chores", spaceId = "default")
            insertBlock(blockId = "sweep", noteId = "chores", blockDataJson = "{}", isDeleted = false, displayOrder = 0)
            insertBlock(blockId = "dishes", noteId = "chores", blockDataJson = "{}", isDeleted = false, displayOrder = 0)
            close()
        }

        val upgraded = migrationTestHelper.runMigrationsAndValidate(10, listOf(GiveBlocksPositionsMigration))

        val blocks = upgraded.textRows("SELECT noteId, blockId, position, movedAt FROM note_blocks ORDER BY noteId, isDeleted, position, blockId")
        assertEquals(
            listOf("chores" to "dishes", "chores" to "sweep", "groceries" to "bread", "groceries" to "milk", "groceries" to "eggs"),
            blocks.map { (noteId, blockId) -> noteId to blockId }
        )
        assertTrue(blocks.all { (_, _, position) -> isUsablePosition(position) })
        assertEquals(setOf("0"), blocks.mapTo(HashSet()) { (_, _, _, movedAt) -> movedAt })
        upgraded.close()
    }

    @Test
    fun aNoteUpgradedHereAndTheSameNoteReadFromAnOlderServerCopyGetTheSamePositionsSoNothingIsUploaded() {
        val migrationTestHelper = migrationTestHelperFor("first-sync-after-positions.db")
        val breadJson = """{"type":"text","id":"bread","text":"Bread"}"""
        val eggsJson = """{"type":"text","id":"eggs","text":"Eggs"}"""
        val milkJson = """{"type":"text","id":"milk","text":"Milk"}"""
        migrationTestHelper.createDatabase(9).apply {
            insertNote(noteId = "groceries", spaceId = "default", updatedAt = 1, selfHostSyncedAt = 1)
            insertBlock(blockId = "bread", noteId = "groceries", blockDataJson = breadJson, isDeleted = false, displayOrder = 0)
            insertBlock(blockId = "eggs", noteId = "groceries", blockDataJson = eggsJson, isDeleted = true, displayOrder = 1)
            insertBlock(blockId = "milk", noteId = "groceries", blockDataJson = milkJson, isDeleted = false, displayOrder = 2)
            close()
        }
        val serverCopy = """
            {"schemaVersion":2,"noteId":"groceries","title":"Maya","createdAt":1,"updatedAt":1,"filePath":"",
            "blocks":[{"blockId":"milk","displayOrder":2,"updatedAt":1,"content":$milkJson},
            {"blockId":"bread","displayOrder":0,"updatedAt":1,"content":$breadJson}],
            "tombstones":[{"blockId":"eggs","deletedAt":1}]}
        """.trimIndent()

        val upgraded = migrationTestHelper.runMigrationsAndValidate(10, listOf(GiveBlocksPositionsMigration))
        val localBlocks = upgraded.blocksOfNote("groceries")
        upgraded.close()
        val server = NoteJsonParser.parseJsonToDatabaseOperations(serverCopy)
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = "groceries",
            localBlocks = localBlocks,
            remoteUpserts = server.blockUpserts,
            remoteDeletions = server.blockDeletions,
            remoteIsNewer = false
        )

        val alreadyOnServer = serverAlreadyHasMergedNote(
            localMetadata = server.metadataUpsert.copy(selfHostSyncedAt = 1),
            remoteMetadata = server.metadataUpsert,
            mergedMetadata = server.metadataUpsert,
            mergedBlocks = merged,
            remoteUpserts = server.blockUpserts,
            remoteDeletions = server.blockDeletions
        )

        assertTrue(alreadyOnServer)
    }

    @Test
    fun upgradingToVersion11RenamesTaskChangesAndPointsDailyTasksAtTheDailyNoteHoldingThem() {
        val migrationTestHelper = migrationTestHelperFor("calendar-events.db")
        migrationTestHelper.createDatabase(10).apply {
            insertNote(noteId = "team-notes", spaceId = "account")
            insertDailyNote(noteId = "older-copy-of-the-day", dateString = "2026-11-02", createdAt = 1)
            insertDailyNote(noteId = "day-holding-the-task", dateString = "2026-11-02", createdAt = 2)
            execSQL(
                "INSERT INTO note_blocks (blockId, noteId, position, movedAt, blockDataJson, updatedAt, isDeleted) " +
                    "VALUES ('buy-milk', 'day-holding-the-task', 'a0', 0, '{}', 1, 0)"
            )
            execSQL(
                "INSERT INTO calendar_tasks (blockId, noteId, text, isChecked, targetDate, sourceType, spaceId) " +
                    "VALUES ('buy-milk', '2026-11-02', 'Buy milk', 0, '2026-11-02', 'DAILY', 'account')"
            )
            execSQL(
                "INSERT INTO calendar_tasks (blockId, noteId, text, isChecked, targetDate, sourceType, spaceId) " +
                    "VALUES ('standup', 'team-notes', 'Standup', 0, '2026-11-02', 'NOTE', 'account')"
            )
            execSQL(
                "INSERT INTO calendar_tasks (blockId, noteId, text, isChecked, targetDate, sourceType, spaceId) " +
                    "VALUES ('task-of-a-missing-day', '2026-10-01', 'Gone', 0, '2026-10-01', 'DAILY', 'account')"
            )
            execSQL(
                "INSERT INTO calendar_tasks (blockId, noteId, text, isChecked, targetDate, sourceType, spaceId) " +
                    "VALUES ('task-in-no-daily-note', '2026-11-02', 'Call mum', 0, '2026-11-02', 'DAILY', 'account')"
            )
            execSQL(
                "INSERT INTO calendar_event_exceptions (blockId, occurrenceDate, isCancelled, isChecked, overrideText, updatedAt) " +
                    "VALUES ('standup', '2026-11-09', 1, 0, 'Late standup', 5)"
            )
            close()
        }

        val upgraded = migrationTestHelper.runMigrationsAndValidate(11, listOf(SeparateCalendarEventsFromTasksMigration))

        assertEquals("day-holding-the-task", upgraded.textInFirstRow("SELECT noteId FROM calendar_tasks WHERE blockId = 'buy-milk'"))
        assertEquals("2026-11-02", upgraded.textInFirstRow("SELECT targetDate FROM calendar_tasks WHERE blockId = 'buy-milk'"))
        assertEquals("team-notes", upgraded.textInFirstRow("SELECT noteId FROM calendar_tasks WHERE blockId = 'standup'"))
        assertEquals("NONE", upgraded.textInFirstRow("SELECT priority FROM calendar_tasks WHERE blockId = 'standup'"))
        assertEquals(
            "older-copy-of-the-day",
            upgraded.textInFirstRow("SELECT noteId FROM calendar_tasks WHERE blockId = 'task-in-no-daily-note'")
        )
        assertEquals("0", upgraded.textInFirstRow("SELECT COUNT(*) FROM calendar_tasks WHERE blockId = 'task-of-a-missing-day'"))
        assertEquals(
            listOf(listOf("standup", "2026-11-09", "1", "Late standup", "5", "0")),
            upgraded.textRows("SELECT blockId, occurrenceDate, isCancelled, overrideText, updatedAt, isDeleted FROM task_occurrence_changes")
        )
        assertEquals("0", upgraded.textInFirstRow("SELECT COUNT(*) FROM calendar_events"))
        assertEquals("0", upgraded.textInFirstRow("SELECT COUNT(*) FROM calendar_event_changes"))
        upgraded.close()
    }

    private fun SQLiteConnection.insertDailyNote(noteId: String, dateString: String, createdAt: Long) {
        execSQL(
            "INSERT INTO notes_metadata (noteId, title, isDaily, dateString, createdAt, updatedAt, filePath, snippet, isFavorite, " +
                "isSubNote, showWordCount, sortOrder, isTemplate, selfHostSyncedAt, spaceId, kind, titleUpdatedAt, " +
                "folderUpdatedAt, iconUpdatedAt, favoriteUpdatedAt, coverImageUpdatedAt, wordCountUpdatedAt) " +
                "VALUES ('$noteId', 'Daily: $dateString', 1, '$dateString', $createdAt, 1, '', '', 0, 0, 0, 0, 0, 0, 'account', 'NOTE', 0, 0, 0, 0, 0, 0)"
        )
    }

    private fun migrationTestHelperFor(databaseFileName: String) = MigrationTestHelper(
        schemaDirectoryPath = schemaDirectory,
        databasePath = workingDirectory.resolve(databaseFileName),
        driver = BundledSQLiteDriver(),
        databaseClass = AppDatabase::class
    )

    private fun SQLiteConnection.textInFirstRow(sql: String): String =
        prepare(sql).use { statement ->
            check(statement.step()) { "No row for: $sql" }
            statement.getText(0)
        }

    private fun SQLiteConnection.textRows(sql: String): List<List<String>> =
        prepare(sql).use { statement ->
            buildList {
                while (statement.step()) add(List(statement.getColumnCount()) { column -> statement.getText(column) })
            }
        }

    private fun SQLiteConnection.blocksOfNote(noteId: String): List<NoteBlockEntity> =
        textRows("SELECT blockId, position, movedAt, blockDataJson, updatedAt, isDeleted FROM note_blocks WHERE noteId = '$noteId'")
            .map { row ->
                NoteBlockEntity(
                    blockId = row[0],
                    noteId = noteId,
                    position = row[1],
                    movedAt = row[2].toLong(),
                    blockDataJson = row[3],
                    updatedAt = row[4].toLong(),
                    isDeleted = row[5] == "1"
                )
            }

    private fun exportedSchemaVersions(): List<Int> =
        schemaDirectory
            .resolve(checkNotNull(AppDatabase::class.qualifiedName))
            .listDirectoryEntries("*.json")
            .mapNotNull { schemaFile -> schemaFile.fileName.toString().removeSuffix(".json").toIntOrNull() }
}
