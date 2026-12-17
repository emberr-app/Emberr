// Room migrations that upgrade the app database from one version to the next.
package com.emberr.data.local.room

import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.emberr.domain.blockposition.positionsForBlocksInOrder
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.parentTaskIdsBySubtaskId
import com.emberr.domain.repository.decodeStoredBlockOrNull

/**
 * =====================================================================
 * EMBER DATABASE MIGRATION CHEAT SHEET
 * =====================================================================
 * This project uses Room AutoMigrations to safely update the local SQLite
 * database without losing user data. Whenever you change an @Entity,
 * you MUST follow one of the scenarios below.
 * * CRITICAL RULE: NEVER delete old Specs from this file! Room needs the
 * entire history to upgrade users who are several versions behind.
 * =====================================================================
 *
 * SCENARIO 1: ADDING A NEW COLUMN (Safe)
 * Room considers adding data "safe". No Spec class is needed.
 * 1. Add the column to your Entity class.
 * (Use @ColumnInfo(defaultValue = "...") if it is non-nullable).
 * 2. Open AppDatabase.kt.
 * 3. Bump the `version` up by 1.
 * 4. Add the migration to the array: AutoMigration(from = X, to = Y)
 *
 * ---------------------------------------------------------------------
 * * SCENARIO 2: REMOVING A COLUMN (Dangerous)
 * Room panics if a column disappears to prevent accidental data loss.
 * You must provide an explicit permission slip (Spec).
 * 1. Delete the column from your Entity class.
 * 2. Add a new Spec class to THIS file:

 * @DeleteColumn(tableName = "table_name", columnName = "deleted_column")
 * class DropSomethingSpec : AutoMigrationSpec

 * 3. Open AppDatabase.kt.
 * 4. Bump the `version` up by 1.
 * 5. Add the migration: AutoMigration(from = X, to = Y, spec = DropSomethingSpec::class)
 *
 * ---------------------------------------------------------------------
 * * SCENARIO 3: RENAMING A COLUMN OR TABLE
 * Room thinks a rename is a "Delete + Add". You must tell it they are
 * the same column so it carries the user's data over.
 * 1. Rename the column in your Entity class.
 * 2. Add a new Spec class to THIS file:

 * @RenameColumn(tableName = "table_name", fromColumnName = "old", toColumnName = "new")
 * class RenameSomethingSpec : AutoMigrationSpec

 * 3. Open AppDatabase.kt.
 * 4. Bump the `version` up by 1.
 * 5. Add the migration: AutoMigration(from = X, to = Y, spec = RenameSomethingSpec::class)
 * =====================================================================
 */

class RecognizePersonNotesSpec : AutoMigrationSpec {
    override fun onPostMigrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            UPDATE notes_metadata SET kind = 'PERSON'
            WHERE kind = 'NOTE' AND spaceId = 'account' AND EXISTS (
                SELECT 1 FROM note_blocks
                WHERE note_blocks.noteId = notes_metadata.noteId
                AND note_blocks.isDeleted = 0
                AND note_blocks.blockDataJson LIKE '%"type":"person_detail"%'
            )
            """.trimIndent()
        )
    }
}

class SeedBlockMergeBasesSpec : AutoMigrationSpec {
    override fun onPostMigrate(connection: SQLiteConnection) {
        val textBlockTypes = listOf("text", "heading", "quote", "checkbox", "bullet", "number", "toggle", "callout", "code")
        val holdsText = textBlockTypes.joinToString(" OR ") { type -> """note_blocks.blockDataJson LIKE '{"type":"$type",%'""" }
        connection.execSQL(
            """
            INSERT OR REPLACE INTO block_merge_bases (noteId, blockId, blockDataJson, updatedAt)
            SELECT note_blocks.noteId, note_blocks.blockId, note_blocks.blockDataJson, note_blocks.updatedAt
            FROM note_blocks
            JOIN notes_metadata ON notes_metadata.noteId = note_blocks.noteId
            WHERE note_blocks.isDeleted = 0
            AND (
                (notes_metadata.selfHostSyncedAt > 0 AND notes_metadata.updatedAt <= notes_metadata.selfHostSyncedAt)
                OR (notes_metadata.cloudSyncedAt > 0 AND notes_metadata.updatedAt <= notes_metadata.cloudSyncedAt)
            )
            AND ($holdsText)
            """.trimIndent()
        )
    }
}

object GiveBlocksPositionsMigration : Migration(9, 10) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE `note_blocks_with_positions` (`blockId` TEXT NOT NULL, `noteId` TEXT NOT NULL, `position` TEXT NOT NULL,
            `movedAt` INTEGER NOT NULL, `blockDataJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL,
            PRIMARY KEY(`noteId`, `blockId`),
            FOREIGN KEY(`noteId`) REFERENCES `notes_metadata`(`noteId`) ON UPDATE NO ACTION ON DELETE CASCADE)
            """.trimIndent()
        )
        val blockIdsByGroup = LinkedHashMap<LiveOrDeletedBlocksOfNote, MutableList<String>>()
        connection.prepare("SELECT noteId, isDeleted, blockId FROM note_blocks ORDER BY noteId, displayOrder, blockId").use { statement ->
            while (statement.step()) {
                val group = LiveOrDeletedBlocksOfNote(noteId = statement.getText(0), areDeleted = statement.getLong(1) != 0L)
                blockIdsByGroup.getOrPut(group) { mutableListOf() }.add(statement.getText(2))
            }
        }
        connection.prepare(
            """
            INSERT INTO note_blocks_with_positions (blockId, noteId, position, movedAt, blockDataJson, updatedAt, isDeleted)
            SELECT blockId, noteId, ?, 0, blockDataJson, updatedAt, isDeleted FROM note_blocks WHERE noteId = ? AND blockId = ?
            """.trimIndent()
        ).use { statement ->
            for ((group, blockIds) in blockIdsByGroup) {
                positionsForBlocksInOrder(blockIds).forEach { (blockId, position) ->
                    statement.bindText(1, position)
                    statement.bindText(2, group.noteId)
                    statement.bindText(3, blockId)
                    statement.step()
                    statement.reset()
                }
            }
        }
        connection.execSQL("DROP TABLE note_blocks")
        connection.execSQL("ALTER TABLE note_blocks_with_positions RENAME TO note_blocks")
    }

    private data class LiveOrDeletedBlocksOfNote(val noteId: String, val areDeleted: Boolean)
}

/** Version 10 to 11: splits calendar events from to-dos and adds the inbox, birthday reminder and plugin tables and the to-do priority, in-progress and parent columns. */
object SeparateCalendarEventsFromTasksMigration : Migration(10, 11) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `calendar_events` (`eventId` TEXT NOT NULL, `title` TEXT NOT NULL, `startDate` TEXT NOT NULL,
            `startTimestamp` INTEGER NOT NULL, `durationMinutes` INTEGER NOT NULL, `isAllDay` INTEGER NOT NULL,
            `allDayLengthInDays` INTEGER NOT NULL, `isAllDayReminderOn` INTEGER NOT NULL, `recurrenceFrequency` TEXT,
            `recurrenceInterval` INTEGER NOT NULL, `recurrenceDaysOfWeek` TEXT, `recurrenceUntil` TEXT, `recurrenceMonthlyKind` TEXT,
            `categoryId` TEXT, `location` TEXT, `locationLatitude` REAL, `locationLongitude` REAL, `url` TEXT, `description` TEXT,
            `personNoteIds` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL,
            PRIMARY KEY(`eventId`))
            """.trimIndent()
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `calendar_event_changes` (`eventId` TEXT NOT NULL, `occurrenceDate` TEXT NOT NULL,
            `isCancelled` INTEGER NOT NULL, `overrideTimestamp` INTEGER, `overrideDurationMinutes` INTEGER, `overrideTitle` TEXT,
            `overrideCategoryId` TEXT, `overrideUrl` TEXT, `overrideDescription` TEXT, `overrideLocation` TEXT,
            `overrideLocationLatitude` REAL, `overrideLocationLongitude` REAL, `overrideIsAllDay` INTEGER,
            `overrideAllDayLengthInDays` INTEGER, `overrideIsAllDayReminderOn` INTEGER, `overridePersonNoteIds` TEXT,
            `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, PRIMARY KEY(`eventId`, `occurrenceDate`))
            """.trimIndent()
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `inbox_item_states` (`itemKey` TEXT NOT NULL, `isRead` INTEGER NOT NULL,
            `isArchived` INTEGER NOT NULL, `itemDate` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`itemKey`))
            """.trimIndent()
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `birthday_reminder_settings` (`settingsId` TEXT NOT NULL, `isEnabled` INTEGER NOT NULL,
            `minuteOfDay` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`settingsId`))
            """.trimIndent()
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `plugin_settings` (`pluginId` TEXT NOT NULL, `isEnabled` INTEGER NOT NULL,
            `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`pluginId`))
            """.trimIndent()
        )
        connection.execSQL("ALTER TABLE calendar_event_exceptions RENAME TO task_occurrence_changes")
        connection.execSQL("ALTER TABLE task_occurrence_changes ADD COLUMN `isDeleted` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE calendar_tasks ADD COLUMN `priority` TEXT NOT NULL DEFAULT 'NONE'")
        connection.execSQL("ALTER TABLE calendar_tasks ADD COLUMN `isInProgress` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE calendar_tasks ADD COLUMN `parentBlockId` TEXT")
        connection.execSQL(
            """
            UPDATE calendar_tasks SET noteId = COALESCE(
                (SELECT notes_metadata.noteId FROM notes_metadata
                    JOIN note_blocks ON note_blocks.noteId = notes_metadata.noteId
                    WHERE notes_metadata.isDaily = 1 AND notes_metadata.dateString = calendar_tasks.noteId
                    AND notes_metadata.spaceId = calendar_tasks.spaceId
                    AND note_blocks.blockId = calendar_tasks.blockId AND note_blocks.isDeleted = 0
                    ORDER BY notes_metadata.createdAt, notes_metadata.noteId LIMIT 1),
                (SELECT notes_metadata.noteId FROM notes_metadata
                    WHERE notes_metadata.isDaily = 1 AND notes_metadata.dateString = calendar_tasks.noteId
                    AND notes_metadata.spaceId = calendar_tasks.spaceId
                    ORDER BY notes_metadata.createdAt, notes_metadata.noteId LIMIT 1),
                noteId
            )
            WHERE sourceType = 'DAILY'
            """.trimIndent()
        )
        connection.execSQL(
            "DELETE FROM calendar_tasks WHERE sourceType = 'DAILY' AND noteId NOT IN (SELECT noteId FROM notes_metadata)"
        )
        fillTaskParents(connection)
    }

    /** Saves each subtask's parent to-do into calendar_tasks, read from the indentation of its note's blocks. */
    private fun fillTaskParents(connection: SQLiteConnection) {
        val liveBlocksByNoteId = LinkedHashMap<String, MutableList<NoteBlock>>()
        connection.prepare(
            """
            SELECT noteId, blockDataJson FROM note_blocks
            WHERE isDeleted = 0 AND noteId IN (SELECT noteId FROM calendar_tasks)
            ORDER BY noteId, position, blockId
            """.trimIndent()
        ).use { statement ->
            while (statement.step()) {
                val block = decodeStoredBlockOrNull(statement.getText(1)) ?: continue
                liveBlocksByNoteId.getOrPut(statement.getText(0)) { mutableListOf() }.add(block)
            }
        }
        connection.prepare("UPDATE calendar_tasks SET parentBlockId = ? WHERE blockId = ?").use { statement ->
            for (blocks in liveBlocksByNoteId.values) {
                blocks.parentTaskIdsBySubtaskId().forEach { (subtaskId, parentId) ->
                    statement.bindText(1, parentId)
                    statement.bindText(2, subtaskId)
                    statement.step()
                    statement.reset()
                }
            }
        }
    }
}
