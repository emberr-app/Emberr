package com.emberr.data.local.room

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

internal fun SQLiteConnection.insertNote(noteId: String, spaceId: String, updatedAt: Long = 1, selfHostSyncedAt: Long = 0) {
    execSQL(
        "INSERT INTO notes_metadata (noteId, title, isDaily, createdAt, updatedAt, filePath, snippet, isFavorite, " +
            "isSubNote, showWordCount, sortOrder, isTemplate, selfHostSyncedAt, spaceId, kind, titleUpdatedAt, " +
            "folderUpdatedAt, iconUpdatedAt, favoriteUpdatedAt, coverImageUpdatedAt, wordCountUpdatedAt) " +
            "VALUES ('$noteId', 'Maya', 0, 1, $updatedAt, '', '', 0, 0, 0, 0, 0, $selfHostSyncedAt, '$spaceId', 'NOTE', 0, 0, 0, 0, 0, 0)"
    )
}

internal fun SQLiteConnection.insertBlock(
    blockId: String,
    noteId: String,
    blockDataJson: String,
    isDeleted: Boolean,
    displayOrder: Int = 0
) {
    execSQL(
        "INSERT INTO note_blocks (blockId, noteId, displayOrder, blockDataJson, updatedAt, isDeleted) " +
            "VALUES ('$blockId', '$noteId', $displayOrder, '$blockDataJson', 1, ${if (isDeleted) 1 else 0})"
    )
}
